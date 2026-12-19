package me.rexsystems.rexStacker.spawner;

import me.rexsystems.rexStacker.RexStacker;
import me.rexsystems.rexStacker.config.SpawnerSettings;
import me.rexsystems.rexStacker.core.CycleGate;
import me.rexsystems.rexStacker.core.Numbers;
import me.rexsystems.rexStacker.core.SpawnerMath;
import me.rexsystems.rexStacker.core.StackMath;
import me.rexsystems.rexStacker.stack.MobStacks;
import me.rexsystems.rexStacker.util.Messages;
import me.rexsystems.rexStacker.util.SchedulerUtils;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.SpawnerSpawnEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class SpawnerListener implements Listener {

    /** While a spawner is at max-nearby-mobs, skip the nearby count for this many ticks. */
    private static final long CAP_COOLDOWN_TICKS = 40;
    private static final ThreadLocal<Map<Long, Long>> CAPPED = ThreadLocal.withInitial(HashMap::new);

    private final RexStacker plugin;
    private final SpawnerService service;

    public SpawnerListener(RexStacker plugin, SpawnerService service) {
        this.plugin = plugin;
        this.service = service;
    }

    private SpawnerSettings settings() {
        return plugin.settings().spawners();
    }

    private int maxStack() {
        return StackMath.clampMax(settings().maxStack());
    }

    // ------------------------------------------------------------------ placing

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Block placed = event.getBlockPlaced();
        if (!SpawnerService.isSpawner(placed) || !settings().enabled()) {
            return;
        }
        Player player = event.getPlayer();
        SpawnerService.ItemData item = service.readItem(event.getItemInHand());
        if (item == null || item.type() == null) {
            return; // Empty spawners behave like vanilla.
        }
        if (!player.hasPermission("rexstacker.spawner.place")) {
            event.setCancelled(true);
            Messages.send(player, plugin.settings(), "no-permission");
            return;
        }
        if (player.hasPermission("rexstacker.spawner.stack")) {
            Block target = findTarget(event.getBlockAgainst(), placed, item.type());
            if (target != null) {
                event.setCancelled(true);
                addFromHand(player, event.getHand(), item, target);
                return;
            }
        }
        service.write(placed, new SpawnerData(item.type(), item.perItem(), item.speed(), item.amount(), item.range()));
    }

    private Block findTarget(Block against, Block placed, EntityType type) {
        if (SpawnerService.isSpawner(against)) {
            SpawnerData data = service.read(against);
            if (data != null && data.type() == type) {
                return against;
            }
        }
        int radius = settings().mergeRadius();
        if (radius <= 0) {
            return null;
        }
        Block best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    if (x == 0 && y == 0 && z == 0) {
                        continue;
                    }
                    Block block = placed.getRelative(x, y, z);
                    if (!SpawnerService.isSpawner(block)) {
                        continue;
                    }
                    SpawnerData data = service.read(block);
                    if (data == null || data.type() != type || data.size() >= maxStack()) {
                        continue;
                    }
                    double distance = x * x + y * y + z * z;
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = block;
                    }
                }
            }
        }
        return best;
    }

    /**
     * Moves spawners from the player's hand into a stack. Sneaking adds the whole hand.
     * The stack keeps its own upgrades.
     */
    private void addFromHand(Player player, EquipmentSlot hand, SpawnerService.ItemData item, Block target) {
        SpawnerData data = service.read(target);
        if (data == null) {
            return;
        }
        ItemStack inHand = player.getInventory().getItem(hand);
        if (inHand == null || inHand.getType().isAir()) {
            return;
        }
        int room = maxStack() - data.size();
        int available = player.isSneaking() ? inHand.getAmount() : 1;
        int use = Math.min(available, room / item.perItem());
        if (use <= 0) {
            Messages.send(player, plugin.settings(), "spawner-full", Map.of("max", Numbers.format(maxStack(), false)), null);
            return;
        }
        int added = use * item.perItem();
        SpawnerData updated = data.withSize(data.size() + added);
        service.write(target, updated);
        if (player.getGameMode() != GameMode.CREATIVE) {
            int left = inHand.getAmount() - use;
            if (left <= 0) {
                player.getInventory().setItem(hand, null);
            } else {
                inHand.setAmount(left);
                player.getInventory().setItem(hand, inHand);
            }
        }
        Messages.send(player, plugin.settings(), "spawner-stacked", Map.of(
                "added", String.valueOf(added),
                "amount", Numbers.format(updated.size(), plugin.settings().compactNumbers())), null);
    }

    // ------------------------------------------------------------------ breaking

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (!SpawnerService.isSpawner(block) || !settings().enabled()) {
            return;
        }
        SpawnerData data = service.read(block);
        if (data == null) {
            return;
        }
        Player player = event.getPlayer();
        boolean creative = player.getGameMode() == GameMode.CREATIVE;
        ItemStack tool = player.getInventory().getItemInMainHand();
        boolean drops = !creative && data.type() != null && service.dropsFor(player, tool);
        boolean whole = data.size() <= 1;
        if (!whole && (drops || creative) && settings().sneakBreaksWholeStack() && player.isSneaking()
                && player.hasPermission("rexstacker.spawner.breakstack")) {
            whole = true;
        }
        int taking = whole ? data.size() : 1;
        if (whole) {
            plugin.holograms().remove(block);
            if (drops) {
                event.setExpToDrop(0); // otherwise break and place again is an XP farm
            } else if (!creative && taking > 1) {
                event.setExpToDrop((int) Math.min(100_000L, (long) event.getExpToDrop() * taking));
            }
        } else {
            event.setCancelled(true);
            service.write(block, data.withSize(data.size() - 1));
            if (!creative) {
                player.damageItemStack(EquipmentSlot.HAND, 1);
                if (!drops) {
                    int xp = SpawnerMath.breakExperience(ThreadLocalRandom.current());
                    Location center = block.getLocation().add(0.5, 0.5, 0.5);
                    block.getWorld().spawn(center, ExperienceOrb.class, orb -> orb.setExperience(xp));
                }
            }
        }
        if (drops) {
            boolean keepUpgrades = whole && data.hasUpgrades();
            List<ItemStack> items = service.items(data, taking, keepUpgrades);
            service.deliver(player, block.getLocation(), items, settings().dropToInventory());
            if (taking > 1) {
                Messages.send(player, plugin.settings(), "spawner-picked-up", Map.of("amount", String.valueOf(taking)), null);
            }
        } else if (!creative && data.type() != null && settings().silkRequired()) {
            Messages.send(player, plugin.settings(), "spawner-not-dropped");
        }
    }

    // ------------------------------------------------------------------ explosions

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        explode(event.blockList());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        explode(event.blockList());
    }

    private void explode(List<Block> blocks) {
        if (!settings().enabled()) {
            return;
        }
        Iterator<Block> iterator = blocks.iterator();
        while (iterator.hasNext()) {
            Block block = iterator.next();
            if (!SpawnerService.isSpawner(block)) {
                continue;
            }
            SpawnerData data = service.read(block);
            if (data == null) {
                continue;
            }
            switch (settings().explosionMode()) {
                case PROTECT -> iterator.remove();
                case BREAK_ONE -> {
                    if (data.size() > 1) {
                        iterator.remove();
                        service.write(block, data.withSize(data.size() - 1));
                    } else {
                        plugin.holograms().remove(block);
                    }
                    explosionDrops(block, data, 1);
                }
                case BREAK_ALL -> {
                    plugin.holograms().remove(block);
                    explosionDrops(block, data, data.size());
                }
            }
        }
    }

    private void explosionDrops(Block block, SpawnerData data, int broken) {
        if (data.type() == null) {
            return;
        }
        int dropped = SpawnerMath.rollDrops(broken, settings().explosionDropChance(), ThreadLocalRandom.current());
        if (dropped > 0) {
            service.deliver(null, block.getLocation(), service.items(data, dropped, false), false);
        }
    }

    // ------------------------------------------------------------------ clicking

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || !settings().enabled()) {
            return;
        }
        Block block = event.getClickedBlock();
        if (!SpawnerService.isSpawner(block) || event.useInteractedBlock() == Event.Result.DENY) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        if (item != null && item.getType().name().endsWith("_SPAWN_EGG")) {
            SpawnerData data = service.read(block);
            boolean stacked = data != null && data.size() > 1;
            boolean allowed = settings().allowEggChange() || player.hasPermission("rexstacker.spawner.changetype");
            if (stacked || !allowed) {
                // An egg would change every spawner of a stack at once.
                event.setCancelled(true);
                event.setUseItemInHand(Event.Result.DENY);
                Messages.send(player, plugin.settings(), "spawner-egg-blocked");
            }
            return;
        }
        if (event.getHand() != EquipmentSlot.HAND || item != null && !item.getType().isAir()) {
            return;
        }
        if (!settings().menuEnabled() || settings().menuRequireSneak() && !player.isSneaking()) {
            return;
        }
        if (!player.hasPermission("rexstacker.spawner.menu")) {
            return;
        }
        SpawnerData data = service.read(block);
        if (data == null || data.type() == null) {
            return;
        }
        event.setCancelled(true);
        plugin.menus().open(player, block);
    }

    // ------------------------------------------------------------------ spawning

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawnerSpawn(SpawnerSpawnEvent event) {
        if (!settings().enabled()) {
            return;
        }
        CreatureSpawner spawner = event.getSpawner();
        if (spawner == null || !(event.getEntity() instanceof Mob mob)) {
            return;
        }
        Location location = spawner.getLocation();
        World world = location.getWorld();
        long tick = tickOf(world);
        long key = CycleGate.blockKey(world.getUID().hashCode(),
                location.getBlockX(), location.getBlockY(), location.getBlockZ());
        if (settings().maxNearbyMobs() > 0 && capped(key, tick, location, mob.getType())) {
            event.setCancelled(true);
            return;
        }
        SpawnerData data = SpawnerData.read(spawner);
        if (!settings().preStackSpawns() && data.size() <= 1) {
            return;
        }
        if (!plugin.settings().mobs().typeEnabled(MobStacks.typeName(mob))) {
            return; // Without mob stacks, a spawner stack works like one spawner.
        }
        if (!CycleGate.current().first(key, tick)) {
            event.setCancelled(true); // Already counted in this cycle's stack.
            return;
        }
        long total = SpawnerMath.cycleTotal(data.size(), spawner.getSpawnCount(), ThreadLocalRandom.current());
        int size = (int) Math.min(total, plugin.mobs().maxSize(mob));
        if (size > 1) {
            plugin.mobs().setSize(mob, size);
        }
    }

    private boolean capped(long key, long tick, Location location, EntityType type) {
        Map<Long, Long> capped = CAPPED.get();
        Long until = capped.get(key);
        if (until != null && tick < until) {
            return true;
        }
        capped.remove(key);
        long total = 0;
        for (Entity entity : location.getWorld().getNearbyEntities(location, 16, 16, 16,
                nearby -> nearby.getType() == type)) {
            total += MobStacks.size(entity);
        }
        if (total >= settings().maxNearbyMobs()) {
            capped.put(key, tick + CAP_COOLDOWN_TICKS);
            if (capped.size() > 4096) {
                capped.clear();
            }
            return true;
        }
        return false;
    }

    private static long tickOf(World world) {
        try {
            return world.getGameTime();
        } catch (RuntimeException ignored) {
            return System.nanoTime() / 50_000_000L;
        }
    }

    // ------------------------------------------------------------------ holograms

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {
        Chunk chunk = event.getChunk();
        SchedulerUtils.runAtChunk(plugin, chunk.getWorld(), chunk.getX(), chunk.getZ(), () -> {
            if (chunk.isLoaded()) {
                plugin.holograms().loadChunk(chunk);
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkUnload(ChunkUnloadEvent event) {
        plugin.holograms().unloadChunk(event.getChunk());
    }
}
