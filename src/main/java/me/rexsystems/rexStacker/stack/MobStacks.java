package me.rexsystems.rexStacker.stack;

import me.rexsystems.rexStacker.RexStacker;
import me.rexsystems.rexStacker.api.event.StackMergeEvent;
import me.rexsystems.rexStacker.config.MobSettings;
import me.rexsystems.rexStacker.config.NameDisplay;
import me.rexsystems.rexStacker.core.Numbers;
import me.rexsystems.rexStacker.core.StackMath;
import me.rexsystems.rexStacker.util.Texts;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Animals;
import org.bukkit.entity.ChestedHorse;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntitySnapshot;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Hoglin;
import org.bukkit.entity.PiglinAbstract;
import org.bukkit.entity.Raider;
import org.bukkit.entity.Skeleton;
import org.bukkit.entity.Steerable;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Zombie;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.List;
import java.util.Locale;

/** Everything about mob stacks: rules, merging, splitting and names. */
public final class MobStacks {

    private static final ThreadLocal<Boolean> INTERNAL_SPAWN = ThreadLocal.withInitial(() -> Boolean.FALSE);
    private static volatile Attribute maxHealth;

    private final RexStacker plugin;

    public MobStacks(RexStacker plugin) {
        this.plugin = plugin;
    }

    private MobSettings settings() {
        return plugin.settings().mobs();
    }

    /** True while RexStacker itself is spawning a mob (a split or the rest of a stack). */
    public static boolean internalSpawn() {
        return INTERNAL_SPAWN.get();
    }

    public static String typeName(Entity entity) {
        return entity.getType().getKey().getKey().toUpperCase(Locale.ROOT);
    }

    public static int size(Entity entity) {
        Integer value = entity.getPersistentDataContainer().get(StackKeys.MOB_SIZE, PersistentDataType.INTEGER);
        return value == null || value < 1 ? 1 : value;
    }

    public int maxSize(Entity entity) {
        return settings().maxStack(typeName(entity));
    }

    public void setSize(LivingEntity entity, int size) {
        PersistentDataContainer data = entity.getPersistentDataContainer();
        if (size <= 1) {
            data.remove(StackKeys.MOB_SIZE);
        } else {
            data.set(StackKeys.MOB_SIZE, PersistentDataType.INTEGER, size);
        }
        if (entity.isValid()) {
            plugin.stats().mob(entity.getUniqueId(), size);
        }
        updateName(entity, size);
    }

    public void updateName(LivingEntity entity, int size) {
        NameDisplay display = settings().name();
        PersistentDataContainer data = entity.getPersistentDataContainer();
        boolean ours = data.has(StackKeys.NAMED_BY_US, PersistentDataType.BYTE);
        if (display.shows(size)) {
            if (!ours && entity.customName() != null) {
                return; // A name tag or another plugin named it; leave it.
            }
            entity.customName(Texts.amountName(display.format(),
                    Numbers.format(size, plugin.settings().compactNumbers()),
                    Component.translatable(entity.getType())));
            entity.setCustomNameVisible(display.alwaysVisible());
            data.set(StackKeys.NAMED_BY_US, PersistentDataType.BYTE, (byte) 1);
        } else if (ours) {
            entity.customName(null);
            entity.setCustomNameVisible(false);
            data.remove(StackKeys.NAMED_BY_US);
        }
    }

    /** Copies our name marker so a converted or split mob's copied stack name can be replaced. */
    public void adoptName(Entity from, LivingEntity to) {
        if (from.getPersistentDataContainer().has(StackKeys.NAMED_BY_US, PersistentDataType.BYTE)) {
            to.getPersistentDataContainer().set(StackKeys.NAMED_BY_US, PersistentDataType.BYTE, (byte) 1);
        }
    }

    public static boolean playerNamed(Entity entity) {
        return entity.customName() != null
                && !entity.getPersistentDataContainer().has(StackKeys.NAMED_BY_US, PersistentDataType.BYTE);
    }

    /** Whether this mob may be part of a stack at all, right now. */
    public boolean canStack(Mob mob) {
        MobSettings mobs = settings();
        if (!mobs.enabled() || !plugin.settings().worldEnabled(mob.getWorld().getName())) {
            return false;
        }
        if (!mobs.typeEnabled(typeName(mob)) || mob.isDead()) {
            return false;
        }
        PersistentDataContainer data = mob.getPersistentDataContainer();
        String reason = data.get(StackKeys.SPAWN_REASON, PersistentDataType.STRING);
        if (reason != null && !mobs.spawnReasons().allows(reason)) {
            return false;
        }
        if (!mobs.stackNamed() && playerNamed(mob)) {
            return false;
        }
        if (mob.isLeashed() || mob.isInsideVehicle() || !mob.getPassengers().isEmpty()) {
            return false;
        }
        if (mob instanceof Tameable tameable && tameable.isTamed()) {
            return false;
        }
        if (mob instanceof Animals animals && animals.isLoveMode()) {
            return false;
        }
        if (mob instanceof Raider raider && raider.isPatrolLeader()) {
            return false;
        }
        // A saddle, chest or armour would drop again for every mob of the stack.
        if (mob instanceof Steerable steerable && steerable.hasSaddle()) {
            return false;
        }
        if (mob instanceof ChestedHorse chested && chested.isCarryingChest()) {
            return false;
        }
        if (mob instanceof AbstractHorse horse && !isEmpty(horse.getInventory().getSaddle())) {
            return false;
        }
        for (String key : mobs.ignoreMetadata()) {
            if (mob.hasMetadata(key)) {
                return false;
            }
        }
        for (NamespacedKey key : mobs.ignorePdcKeys()) {
            if (PdcValues.has(data, key)) {
                return false;
            }
        }
        return !hasGuaranteedDrop(mob);
    }

    /** Items a mob picked up always drop. Stacking such a mob would copy that item. */
    static boolean hasGuaranteedDrop(Mob mob) {
        EntityEquipment equipment = mob.getEquipment();
        if (equipment == null) {
            return false;
        }
        return guaranteed(equipment.getItemInMainHand(), equipment.getItemInMainHandDropChance())
                || guaranteed(equipment.getItemInOffHand(), equipment.getItemInOffHandDropChance())
                || guaranteed(equipment.getHelmet(), equipment.getHelmetDropChance())
                || guaranteed(equipment.getChestplate(), equipment.getChestplateDropChance())
                || guaranteed(equipment.getLeggings(), equipment.getLeggingsDropChance())
                || guaranteed(equipment.getBoots(), equipment.getBootsDropChance());
    }

    private static boolean guaranteed(ItemStack item, float chance) {
        return !isEmpty(item) && chance >= 1.0f;
    }

    static boolean isEmpty(ItemStack item) {
        return item == null || item.getType().isAir() || item.getAmount() <= 0;
    }

    List<Object> signature(Mob mob) {
        MobSettings mobs = settings();
        List<Object> traits = MobTraits.of(mob, mobs.babiesWithAdults(), mobs.matchEquipment());
        if (!mobs.matchPdcKeys().isEmpty()) {
            PersistentDataContainer data = mob.getPersistentDataContainer();
            for (NamespacedKey key : mobs.matchPdcKeys()) {
                traits.add(PdcValues.read(data, key));
            }
        }
        return traits;
    }

    /** Periodic check: joins this mob's stack with a fitting stack nearby. */
    public void tryMerge(Mob mob) {
        if (!mob.isValid() || !canStack(mob)) {
            return;
        }
        String type = typeName(mob);
        int max = settings().maxStack(type);
        int size = size(mob);
        if (size >= max) {
            return;
        }
        double radius = settings().mergeRadius(type);
        List<Object> signature = null;
        for (Entity near : mob.getNearbyEntities(radius, radius, radius)) {
            if (near.getType() != mob.getType() || !(near instanceof Mob other) || !other.isValid()) {
                continue;
            }
            if (!Bukkit.isOwnedByCurrentRegion(other)) {
                continue;
            }
            int otherSize = size(other);
            if (otherSize >= max || !canStack(other)) {
                continue;
            }
            if (signature == null) {
                signature = signature(mob);
            }
            if (!MobTraits.same(signature, signature(other))) {
                continue;
            }
            if (settings().lineOfSight() && !mob.hasLineOfSight(other)) {
                continue;
            }
            boolean mobMoves = StackMath.aIntoB(size, mob.getEntityId(), otherSize, other.getEntityId());
            Mob source = mobMoves ? mob : other;
            Mob target = mobMoves ? other : mob;
            if (!merge(source, target, max)) {
                continue;
            }
            if (source == mob) {
                return;
            }
            size = size(mob);
            if (size >= max) {
                return;
            }
        }
    }

    private boolean merge(Mob source, Mob target, int max) {
        int sourceSize = size(source);
        int targetSize = size(target);
        StackMath.Merge result = StackMath.merge(targetSize, sourceSize, max);
        if (result.target() == targetSize) {
            return false;
        }
        StackMergeEvent event = new StackMergeEvent(target, source, targetSize, sourceSize, result.target());
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return false;
        }
        setSize(target, result.target());
        if (result.sourceEmpty()) {
            source.remove();
        } else {
            setSize(source, result.source());
        }
        return true;
    }

    /**
     * Called while a mob spawns. Joins a nearby stack before the new mob ever exists.
     *
     * @return true when the spawn should be cancelled because the mob went into a stack
     */
    public boolean mergeOnSpawn(Mob mob, Location location) {
        if (!canStack(mob)) {
            return false;
        }
        String type = typeName(mob);
        int max = settings().maxStack(type);
        int size = size(mob);
        double radius = settings().mergeRadius(type);
        List<Object> signature = signature(mob);
        Mob best = null;
        int bestSize = 0;
        for (Entity near : location.getWorld().getNearbyEntities(location, radius, radius, radius,
                entity -> entity.getType() == mob.getType())) {
            if (!(near instanceof Mob other) || other == mob || !other.isValid()
                    || !Bukkit.isOwnedByCurrentRegion(other)) {
                continue;
            }
            int otherSize = size(other);
            if (otherSize >= max || otherSize <= bestSize || !canStack(other)) {
                continue;
            }
            if (!MobTraits.same(signature, signature(other))) {
                continue;
            }
            if (settings().lineOfSight() && !other.hasLineOfSight(location)) {
                continue;
            }
            best = other;
            bestSize = otherSize;
        }
        if (best == null) {
            if (size > 1) {
                updateName(mob, size);
            }
            return false;
        }
        StackMath.Merge result = StackMath.merge(bestSize, size, max);
        StackMergeEvent event = new StackMergeEvent(best, mob, bestSize, size, result.target());
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return false;
        }
        setSize(best, result.target());
        if (result.sourceEmpty()) {
            return true;
        }
        setSize(mob, result.source());
        return false;
    }

    /**
     * Splits one mob off a stack so it can be sheared, named, tamed or ridden on its own.
     * The rest of the stack is copied next to it and keeps going.
     */
    public void detachOne(Mob mob) {
        int size = size(mob);
        if (size <= 1) {
            return;
        }
        Mob rest = copy(mob, size - 1, false);
        if (rest != null) {
            setSize(mob, 1);
        }
    }

    /** Spawns the rest of a stack after one or more of its mobs died or changed. */
    public Mob spawnRemainder(Mob from, int amount, boolean afterDeath) {
        if (amount <= 0) {
            return null;
        }
        return copy(from, amount, afterDeath);
    }

    /**
     * The rest of a stack whose mob is turning into another (a cured zombie villager, a
     * drowning zombie). The copy stops converting, or one golden apple would cure them all.
     */
    public Mob spawnUnconverted(Mob from, int amount) {
        Mob copy = spawnRemainder(from, amount, false);
        if (copy instanceof Zombie zombie) {
            zombie.setConversionTime(-1);
        } else if (copy instanceof Skeleton skeleton) {
            skeleton.setConversionTime(-1);
        } else if (copy instanceof PiglinAbstract piglin) {
            piglin.setConversionTime(-1);
        } else if (copy instanceof Hoglin hoglin) {
            hoglin.setConversionTime(-1);
        }
        return copy;
    }

    private Mob copy(Mob from, int amount, boolean afterDeath) {
        Location location = from.getLocation();
        Entity created;
        INTERNAL_SPAWN.set(Boolean.TRUE);
        try {
            EntitySnapshot snapshot = from.createSnapshot();
            created = snapshot != null ? snapshot.createEntity(location) : location.getWorld().spawnEntity(location, from.getType());
        } catch (RuntimeException failure) {
            plugin.getLogger().warning("Could not copy a " + typeName(from) + " stack: " + failure.getMessage());
            return null;
        } finally {
            INTERNAL_SPAWN.set(Boolean.FALSE);
        }
        if (!(created instanceof Mob copy)) {
            if (created != null) {
                created.remove();
            }
            return null;
        }
        if (afterDeath) {
            double health = maxHealthOf(copy);
            if (health > 0) {
                copy.setHealth(health);
            }
            copy.setFireTicks(0);
            copy.setFallDistance(0);
            copy.setVelocity(new Vector());
            copy.setArrowsInBody(0);
        }
        if (copy instanceof Creeper creeper) {
            creeper.setIgnited(false);
            creeper.setFuseTicks(0);
        }
        clearGuaranteedDrops(copy);
        adoptName(from, copy);
        setSize(copy, amount);
        return copy;
    }

    /** A copy never repeats an item the original was sure to drop. */
    private static void clearGuaranteedDrops(Mob mob) {
        EntityEquipment equipment = mob.getEquipment();
        if (equipment == null) {
            return;
        }
        if (equipment.getItemInMainHandDropChance() >= 1.0f) {
            equipment.setItemInMainHand(null);
        }
        if (equipment.getItemInOffHandDropChance() >= 1.0f) {
            equipment.setItemInOffHand(null);
        }
        if (equipment.getHelmetDropChance() >= 1.0f) {
            equipment.setHelmet(null);
        }
        if (equipment.getChestplateDropChance() >= 1.0f) {
            equipment.setChestplate(null);
        }
        if (equipment.getLeggingsDropChance() >= 1.0f) {
            equipment.setLeggings(null);
        }
        if (equipment.getBootsDropChance() >= 1.0f) {
            equipment.setBoots(null);
        }
    }

    /** The attribute is called generic.max_health before 1.21.3 and max_health after. */
    private static double maxHealthOf(LivingEntity entity) {
        Attribute attribute = maxHealth;
        if (attribute == null) {
            attribute = Registry.ATTRIBUTE.get(NamespacedKey.minecraft("max_health"));
            if (attribute == null) {
                attribute = Registry.ATTRIBUTE.get(NamespacedKey.minecraft("generic.max_health"));
            }
            maxHealth = attribute;
        }
        if (attribute == null) {
            return -1;
        }
        AttributeInstance instance = entity.getAttribute(attribute);
        return instance == null ? -1 : instance.getValue();
    }

    /** Removes our stack data from a mob, for slimes split off a dying stack. */
    public void makeSingle(LivingEntity entity) {
        entity.getPersistentDataContainer().remove(StackKeys.MOB_SIZE);
        updateName(entity, 1);
    }
}
