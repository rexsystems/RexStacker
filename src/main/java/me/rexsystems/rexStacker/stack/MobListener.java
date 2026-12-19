package me.rexsystems.rexStacker.stack;

import me.rexsystems.rexStacker.RexStacker;
import me.rexsystems.rexStacker.config.MobSettings;
import me.rexsystems.rexStacker.core.DeathMode;
import me.rexsystems.rexStacker.core.LootMath;
import me.rexsystems.rexStacker.core.NameFilter;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockShearEntityEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.LootContext;
import org.bukkit.loot.LootTable;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class MobListener implements Listener {

    /** Upper limit per item type for one death, so a broken config can't flood the world. */
    private static final long MAX_DROP_PER_ITEM = 2_000_000L;

    private final RexStacker plugin;
    private final MobStacks mobs;

    public MobListener(RexStacker plugin, MobStacks mobs) {
        this.plugin = plugin;
        this.mobs = mobs;
    }

    private MobSettings settings() {
        return plugin.settings().mobs();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || MobStacks.internalSpawn()) {
            return;
        }
        String reason = event.getSpawnReason().name();
        mob.getPersistentDataContainer().set(StackKeys.SPAWN_REASON, PersistentDataType.STRING, reason);
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.SPAWNER && settings().spawnerNoAi()) {
            mob.setAware(false);
        }
        if (mobs.mergeOnSpawn(mob, event.getLocation())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Mob mob)) {
            return;
        }
        int size = MobStacks.size(mob);
        if (size <= 1) {
            return;
        }
        String type = MobStacks.typeName(mob);
        DeathMode mode = settings().deathMode(type);
        EntityDamageEvent last = mob.getLastDamageCause();
        boolean killAll = last != null && settings().killAllCauses().contains(NameFilter.normalize(last.getCause().name()));
        int kills = mode.kills(size, settings().deathAmount(type), killAll);
        if (kills > 1) {
            addExtraLoot(event, mob, kills - 1);
            event.setDroppedExp(LootMath.experience(event.getDroppedExp(), kills, settings().multiplyExperience()));
        }
        int remaining = size - kills;
        // The dying body should not keep showing the old stack size.
        mob.getPersistentDataContainer().remove(StackKeys.MOB_SIZE);
        mobs.updateName(mob, 1);
        if (remaining > 0) {
            mobs.spawnRemainder(mob, remaining, true);
        }
    }

    private void addExtraLoot(EntityDeathEvent event, Mob mob, int extraKills) {
        int rolls = LootMath.rolls(extraKills, settings().lootRollCap());
        List<ItemStack> rolled = new ArrayList<>();
        boolean fromTable = false;
        LootTable table = mob.getLootTable();
        if (table != null) {
            try {
                Player killer = mob.getKiller();
                LootContext context = new LootContext.Builder(mob.getLocation())
                        .lootedEntity(mob)
                        .killer(killer)
                        .build();
                ThreadLocalRandom random = ThreadLocalRandom.current();
                for (int i = 0; i < rolls; i++) {
                    rolled.addAll(table.populateLoot(random, context));
                }
                fromTable = true;
            } catch (RuntimeException failure) {
                rolled.clear();
            }
        }
        if (!fromTable) {
            // No usable loot table: repeat the first kill's drops, but never the mob's equipment.
            List<ItemStack> base = withoutEquipment(event.getDrops(), mob.getEquipment());
            for (int i = 0; i < rolls; i++) {
                for (ItemStack item : base) {
                    rolled.add(item.clone());
                }
            }
        }
        double factor = LootMath.factor(extraKills, rolls);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (Pile pile : combine(rolled)) {
            long total = Math.min(MAX_DROP_PER_ITEM, LootMath.scale(pile.amount(), factor, random.nextDouble()));
            int maxStack = Math.max(1, pile.proto().getMaxStackSize());
            while (total > 0) {
                int amount = (int) Math.min(maxStack, total);
                ItemStack drop = pile.proto().clone();
                drop.setAmount(amount);
                event.getDrops().add(drop);
                total -= amount;
            }
        }
    }

    private static List<ItemStack> withoutEquipment(Collection<ItemStack> drops, EntityEquipment equipment) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack drop : drops) {
            if (drop == null || drop.getType().isAir()) {
                continue;
            }
            if (equipment != null && isEquipment(drop, equipment)) {
                continue;
            }
            out.add(drop);
        }
        return out;
    }

    private static boolean isEquipment(ItemStack drop, EntityEquipment equipment) {
        for (ItemStack worn : new ItemStack[]{equipment.getItemInMainHand(), equipment.getItemInOffHand(),
                equipment.getHelmet(), equipment.getChestplate(), equipment.getLeggings(), equipment.getBoots()}) {
            if (worn != null && !worn.getType().isAir() && worn.isSimilar(drop)) {
                return true;
            }
        }
        return false;
    }

    /** A kind of item and how many of it, without the limits of an item stack's amount. */
    record Pile(ItemStack proto, long amount) {
    }

    static List<Pile> combine(List<ItemStack> items) {
        List<ItemStack> protos = new ArrayList<>();
        List<long[]> totals = new ArrayList<>();
        outer:
        for (ItemStack item : items) {
            if (item == null || item.getType().isAir() || item.getAmount() <= 0) {
                continue;
            }
            for (int i = 0; i < protos.size(); i++) {
                if (protos.get(i).isSimilar(item)) {
                    totals.get(i)[0] += item.getAmount();
                    continue outer;
                }
            }
            ItemStack proto = item.clone();
            proto.setAmount(1);
            protos.add(proto);
            totals.add(new long[]{item.getAmount()});
        }
        List<Pile> out = new ArrayList<>(protos.size());
        for (int i = 0; i < protos.size(); i++) {
            out.add(new Pile(protos.get(i), totals.get(i)[0]));
        }
        return out;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTransform(EntityTransformEvent event) {
        Entity original = event.getEntity();
        if (!(original instanceof Mob from)) {
            return;
        }
        int size = MobStacks.size(from);
        if (event.getTransformReason() == EntityTransformEvent.TransformReason.SPLIT) {
            // Small slimes from one dying slime are singles, even if the parent was a stack.
            for (Entity child : event.getTransformedEntities()) {
                if (child instanceof LivingEntity living) {
                    mobs.adoptName(from, living);
                    mobs.makeSingle(living);
                }
            }
            return;
        }
        if (size <= 1) {
            return;
        }
        List<Entity> results = event.getTransformedEntities();
        Entity result = results.isEmpty() ? null : results.get(0);
        boolean whole = settings().transformWholeStack()
                && result instanceof Mob
                && settings().typeEnabled(MobStacks.typeName(result));
        for (Entity transformed : results) {
            if (transformed instanceof LivingEntity living) {
                mobs.adoptName(from, living);
                mobs.makeSingle(living);
            }
        }
        if (whole) {
            Mob into = (Mob) result;
            int max = settings().maxStack(MobStacks.typeName(into));
            int moved = Math.min(size, max);
            mobs.setSize(into, moved);
            if (size > moved) {
                mobs.spawnUnconverted(from, size - moved);
            }
        } else {
            mobs.spawnUnconverted(from, size - 1);
        }
    }

    /** A creeper explodes without dying, so the rest of its stack would vanish with it. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreeperExplode(EntityExplodeEvent event) {
        if (event.getEntity() instanceof Creeper creeper) {
            int size = MobStacks.size(creeper);
            if (size > 1) {
                creeper.getPersistentDataContainer().remove(StackKeys.MOB_SIZE);
                mobs.spawnRemainder(creeper, size - 1, false);
            }
        }
    }

    /**
     * Anything that changes one mob (shears, dye, name tag, lead, food, saddle, bucket, riding)
     * happens to one mob only: it is split off first, so the rest of the stack is untouched.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Mob mob) || MobStacks.size(mob) <= 1) {
            return;
        }
        ItemStack hand = event.getPlayer().getInventory().getItem(event.getHand());
        boolean emptyHand = hand == null || hand.getType().isAir();
        if (emptyHand && !(mob instanceof AbstractHorse)) {
            return;
        }
        mobs.detachOne(mob);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDispenserShear(BlockShearEntityEvent event) {
        if (event.getEntity() instanceof Mob mob && MobStacks.size(mob) > 1) {
            mobs.detachOne(mob);
        }
    }

}
