package me.rexsystems.rexStacker.spawner;

import me.rexsystems.rexStacker.RexStacker;
import me.rexsystems.rexStacker.config.MenuItemSpec;
import me.rexsystems.rexStacker.config.Settings;
import me.rexsystems.rexStacker.config.SpawnerSettings;
import me.rexsystems.rexStacker.core.Numbers;
import me.rexsystems.rexStacker.core.SpawnerMath;
import me.rexsystems.rexStacker.core.StackMath;
import me.rexsystems.rexStacker.core.UpgradeTrack;
import me.rexsystems.rexStacker.hook.VaultHook;
import me.rexsystems.rexStacker.util.Messages;
import me.rexsystems.rexStacker.util.SchedulerUtils;
import me.rexsystems.rexStacker.util.Texts;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The spawner menu: info, the three upgrades, adding spawners and taking one out. */
public final class SpawnerMenu implements Listener {

    private static final int SIZE = 27;

    /** Identifies our inventories and remembers which spawner they belong to. */
    public static final class Holder implements InventoryHolder {
        private final Location location;
        private Inventory inventory;

        Holder(Location location) {
            this.location = location;
        }

        public Location location() {
            return location;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private enum Button { INFO, SPEED, SPAWN_AMOUNT, RANGE, ADD, TAKE }

    private final RexStacker plugin;
    private final SpawnerService service;

    public SpawnerMenu(RexStacker plugin, SpawnerService service) {
        this.plugin = plugin;
        this.service = service;
    }

    private Settings settings() {
        return plugin.settings();
    }

    public void open(Player player, Block block) {
        SpawnerData data = service.read(block);
        if (data == null || data.type() == null) {
            return;
        }
        Holder holder = new Holder(block.getLocation());
        Component title = Texts.render(settings().spawners().menuTitle(), Map.of(),
                Map.of("name", SpawnerService.mobName(data.type())));
        Inventory inventory = Bukkit.createInventory(holder, SIZE, title);
        holder.inventory = inventory;
        fill(inventory, data);
        player.openInventory(inventory);
    }

    private void fill(Inventory inventory, SpawnerData data) {
        inventory.clear();
        MenuItemSpec filler = settings().menuItem("filler");
        if (filler != null) {
            ItemStack pane = item(filler.material(), Component.space(), List.of());
            for (int slot = 0; slot < SIZE; slot++) {
                inventory.setItem(slot, pane);
            }
        }
        Map<String, Component> name = Map.of("name", SpawnerService.mobName(data.type()));
        boolean compact = settings().compactNumbers();
        SpawnerMath.Delays delays = service.delays(data);
        Map<String, String> info = new HashMap<>();
        info.put("amount", Numbers.format(data.size(), compact));
        info.put("min_delay", String.valueOf(delays.min()));
        info.put("max_delay", String.valueOf(delays.max()));
        info.put("spawn_count", String.valueOf(service.spawnCount(data)));
        info.put("player_range", String.valueOf(service.playerRange(data)));
        put(inventory, "info", info, name);

        SpawnerSettings spawners = settings().spawners();
        if (spawners.upgradesEnabled()) {
            put(inventory, "speed", upgradeValues(spawners.speed(), data.speed(), "x"), name);
            put(inventory, "spawn-amount", upgradeValues(spawners.spawnAmount(), data.amount(), "+"), name);
            put(inventory, "range", upgradeValues(spawners.range(), data.range(), " blocks"), name);
        }
        put(inventory, "add", Map.of(), name);
        put(inventory, "take", Map.of(), name);
    }

    private Map<String, String> upgradeValues(UpgradeTrack track, int level, String unit) {
        Map<String, String> values = new HashMap<>();
        int current = track.clamp(level);
        values.put("level", String.valueOf(current));
        values.put("max_level", String.valueOf(track.maxLevel()));
        UpgradeTrack.Level next = track.next(current);
        if (next == null) {
            values.put("next", "max level");
            values.put("cost", "-");
        } else {
            values.put("next", describe(track.id(), next.value(), unit));
            values.put("cost", cost(next.cost()));
        }
        return values;
    }

    private static String describe(String track, double value, String unit) {
        String number = value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
        return switch (track) {
            case "speed" -> "delay x" + number;
            case "spawn-amount" -> "+" + number + " per spawn";
            default -> number + unit;
        };
    }

    private String cost(double cost) {
        if (settings().spawners().currency() == SpawnerSettings.Currency.EXP_LEVELS) {
            return (long) cost + " levels";
        }
        return VaultHook.format(BigDecimal.valueOf(cost));
    }

    private void put(Inventory inventory, String key, Map<String, String> values, Map<String, Component> components) {
        MenuItemSpec spec = settings().menuItem(key);
        if (spec == null || spec.slot() < 0 || spec.slot() >= SIZE) {
            return;
        }
        Component name = Texts.item(Texts.render(spec.name(), values, components));
        inventory.setItem(spec.slot(), item(spec.material(), name, Texts.itemLines(spec.lore(), values, components)));
    }

    private static ItemStack item(Material material, Component name, List<Component> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(name);
            meta.lore(new ArrayList<>(lore));
            item.setItemMeta(meta);
        }
        return item;
    }

    private Button button(int slot) {
        Map<String, Button> keys = Map.of("info", Button.INFO, "speed", Button.SPEED, "spawn-amount", Button.SPAWN_AMOUNT,
                "range", Button.RANGE, "add", Button.ADD, "take", Button.TAKE);
        for (Map.Entry<String, Button> entry : keys.entrySet()) {
            MenuItemSpec spec = settings().menuItem(entry.getKey());
            if (spec != null && spec.slot() == slot) {
                return entry.getValue();
            }
        }
        return null;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder(false) instanceof Holder holder)) {
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() != event.getInventory() || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        Button button = button(event.getRawSlot());
        if (button == null || button == Button.INFO) {
            return;
        }
        Location location = holder.location();
        // The block's region runs the change; on Paper that is this same tick.
        SchedulerUtils.runAtLocationNow(plugin, location, () -> handle(player, location, button, event.getInventory()));
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder(false) instanceof Holder) {
            event.setCancelled(true);
        }
    }

    private void handle(Player player, Location location, Button button, Inventory inventory) {
        Block block = location.getBlock();
        SpawnerData data = service.read(block);
        if (data == null || data.type() == null) {
            Messages.send(player, settings(), "spawner-gone");
            SchedulerUtils.runForEntity(plugin, player, player::closeInventory);
            return;
        }
        SpawnerData updated = switch (button) {
            case SPEED -> upgrade(player, data, settings().spawners().speed(), data.speed());
            case SPAWN_AMOUNT -> upgrade(player, data, settings().spawners().spawnAmount(), data.amount());
            case RANGE -> upgrade(player, data, settings().spawners().range(), data.range());
            case ADD -> addFromInventory(player, data);
            case TAKE -> take(player, block, data);
            default -> null;
        };
        if (updated != null) {
            service.write(block, updated);
        }
        SpawnerData shown = updated != null ? updated : data;
        SchedulerUtils.runForEntity(plugin, player, () -> {
            if (inventory.getHolder(false) instanceof Holder) {
                fill(inventory, shown);
            }
        });
    }

    private SpawnerData upgrade(Player player, SpawnerData data, UpgradeTrack track, int level) {
        SpawnerSettings spawners = settings().spawners();
        if (!spawners.upgradesEnabled()) {
            return null;
        }
        if (!player.hasPermission("rexstacker.spawner.upgrade")) {
            Messages.send(player, settings(), "no-permission");
            return null;
        }
        String name = upgradeName(track.id());
        UpgradeTrack.Level next = track.next(level);
        if (next == null) {
            Messages.send(player, settings(), "upgrade-max", Map.of("upgrade", name), null);
            return null;
        }
        if (!pay(player, next.cost())) {
            return null;
        }
        int newLevel = track.clamp(level) + 1;
        Messages.send(player, settings(), "upgrade-bought",
                Map.of("upgrade", name, "level", String.valueOf(newLevel)), null);
        return switch (track.id()) {
            case "speed" -> data.withLevels(newLevel, data.amount(), data.range());
            case "spawn-amount" -> data.withLevels(data.speed(), newLevel, data.range());
            default -> data.withLevels(data.speed(), data.amount(), newLevel);
        };
    }

    private static String upgradeName(String id) {
        return switch (id) {
            case "speed" -> "Speed";
            case "spawn-amount" -> "Amount";
            default -> "Range";
        };
    }

    private boolean pay(Player player, double cost) {
        if (cost <= 0 || player.getGameMode() == GameMode.CREATIVE) {
            return true;
        }
        if (settings().spawners().currency() == SpawnerSettings.Currency.EXP_LEVELS) {
            int levels = (int) Math.ceil(cost);
            if (player.getLevel() < levels) {
                Messages.send(player, settings(), "upgrade-no-money", Map.of("cost", levels + " levels"), null);
                return false;
            }
            player.setLevel(player.getLevel() - levels);
            return true;
        }
        if (!VaultHook.available()) {
            Messages.send(player, settings(), "upgrade-no-economy");
            return false;
        }
        BigDecimal amount = BigDecimal.valueOf(cost);
        if (!VaultHook.withdraw(player, amount)) {
            Messages.send(player, settings(), "upgrade-no-money", Map.of("cost", VaultHook.format(amount)), null);
            return false;
        }
        return true;
    }

    /** Moves every matching spawner item without upgrades from the player's inventory into the stack. */
    private SpawnerData addFromInventory(Player player, SpawnerData data) {
        if (!player.hasPermission("rexstacker.spawner.stack")) {
            Messages.send(player, settings(), "no-permission");
            return null;
        }
        int max = StackMath.clampMax(settings().spawners().maxStack());
        int room = max - data.size();
        if (room <= 0) {
            Messages.send(player, settings(), "spawner-full", Map.of("max", Numbers.format(max, false)), null);
            return null;
        }
        int added = 0;
        ItemStack[] contents = player.getInventory().getStorageContents();
        for (int slot = 0; slot < contents.length && room > 0; slot++) {
            ItemStack item = contents[slot];
            SpawnerService.ItemData itemData = service.readItem(item);
            if (itemData == null || itemData.type() != data.type()) {
                continue;
            }
            int use = Math.min(item.getAmount(), room / itemData.perItem());
            if (use <= 0) {
                continue;
            }
            int left = item.getAmount() - use;
            if (left <= 0) {
                player.getInventory().setItem(slot, null);
            } else {
                item.setAmount(left);
                player.getInventory().setItem(slot, item);
            }
            int spawners = use * itemData.perItem();
            added += spawners;
            room -= spawners;
        }
        if (added == 0) {
            Messages.send(player, settings(), "spawner-none-in-inventory",
                    Map.of("name", plainName(data)), null);
            return null;
        }
        Messages.send(player, settings(), "spawner-added-from-inventory", Map.of("added", String.valueOf(added)), null);
        return data.withSize(data.size() + added);
    }

    private SpawnerData take(Player player, Block block, SpawnerData data) {
        if (!player.hasPermission("rexstacker.spawner.take")) {
            Messages.send(player, settings(), "no-permission");
            return null;
        }
        if (data.size() <= 1) {
            Messages.send(player, settings(), "spawner-take-last");
            return null;
        }
        SpawnerData updated = data.withSize(data.size() - 1);
        service.deliver(player, block.getLocation(), service.items(data, 1, false), true);
        Messages.send(player, settings(), "spawner-taken",
                Map.of("amount", Numbers.format(updated.size(), settings().compactNumbers())), null);
        return updated;
    }

    private static String plainName(SpawnerData data) {
        String key = data.type() == null ? "empty" : data.type().getKey().getKey().replace('_', ' ');
        return key.isEmpty() ? key : Character.toUpperCase(key.charAt(0)) + key.substring(1);
    }

    /** Closes every open spawner menu, for reloads and shutdown. */
    public void closeAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            HumanEntity viewer = player;
            if (!(viewer.getOpenInventory().getTopInventory().getHolder(false) instanceof Holder)) {
                continue;
            }
            if (SchedulerUtils.isFolia()) {
                try {
                    SchedulerUtils.runForEntity(plugin, player, player::closeInventory);
                } catch (RuntimeException ignored) {
                    // Plugin is shutting down; the menu is dead weight but harmless.
                }
            } else {
                player.closeInventory();
            }
        }
    }
}
