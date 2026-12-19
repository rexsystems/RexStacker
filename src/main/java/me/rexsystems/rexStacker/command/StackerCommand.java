package me.rexsystems.rexStacker.command;

import me.rexsystems.rexStacker.RexStacker;
import me.rexsystems.rexStacker.config.Settings;
import me.rexsystems.rexStacker.core.Numbers;
import me.rexsystems.rexStacker.spawner.SpawnerData;
import me.rexsystems.rexStacker.spawner.SpawnerService;
import me.rexsystems.rexStacker.stack.ItemStacks;
import me.rexsystems.rexStacker.stack.MobStacks;
import me.rexsystems.rexStacker.stack.StackStats;
import me.rexsystems.rexStacker.util.Messages;
import me.rexsystems.rexStacker.util.SchedulerUtils;
import me.rexsystems.rexStacker.util.TextParser;
import org.bukkit.Bukkit;
import org.bukkit.Registry;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Item;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public final class StackerCommand implements TabExecutor {

    private static final List<String> SUBCOMMANDS = List.of("stats", "inspect", "give", "clear", "stack", "reload");

    private final RexStacker plugin;

    public StackerCommand(RexStacker plugin) {
        this.plugin = plugin;
    }

    private Settings settings() {
        return plugin.settings();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("rexstacker.admin")) {
            Messages.send(sender, settings(), "no-permission");
            return true;
        }
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reload" -> {
                plugin.reload();
                Messages.send(sender, settings(), "reloaded");
            }
            case "stats" -> stats(sender);
            case "inspect" -> inspect(sender);
            case "give" -> give(sender, args);
            case "clear" -> clear(sender, args);
            case "stack" -> {
                plugin.tracker().checkAll();
                Messages.send(sender, settings(), "stacked-now");
            }
            default -> settings().help().forEach(line -> sender.sendMessage(TextParser.parse(line)));
        }
        return true;
    }

    private void stats(CommandSender sender) {
        StackStats stats = plugin.stats();
        boolean compact = settings().compactNumbers();
        Map<String, String> values = new HashMap<>();
        values.put("mob_stacks", Numbers.format(stats.mobStacks(), compact));
        values.put("mobs", Numbers.format(stats.mobsRepresented(), compact));
        values.put("item_stacks", Numbers.format(stats.itemStacks(), compact));
        values.put("items", Numbers.format(stats.itemsRepresented(), compact));
        values.put("saved", Numbers.format(stats.entitiesSaved(), compact));
        values.put("checks", Numbers.format(stats.checksPerSecond(), compact));
        values.put("task_ms", String.format(Locale.ROOT, "%.2f", stats.msPerSecond()));
        for (String line : settings().stats()) {
            sender.sendMessage(Messages.parse(line, values));
        }
    }

    private void inspect(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            Messages.send(sender, settings(), "inspect-nothing");
            return;
        }
        SchedulerUtils.runForEntity(plugin, player, () -> {
            Entity target = player.getTargetEntity(6);
            if (target instanceof Mob mob) {
                Messages.send(player, settings(), "inspect-entity", null, Map.of(
                        "type", MobStacks.typeName(mob),
                        "amount", String.valueOf(MobStacks.size(mob)),
                        "max", String.valueOf(plugin.mobs().maxSize(mob))));
                return;
            }
            if (target instanceof Item item) {
                Messages.send(player, settings(), "inspect-entity", null, Map.of(
                        "type", item.getItemStack().getType().name(),
                        "amount", String.valueOf(ItemStacks.amount(item)),
                        "max", String.valueOf(settings().items().maxStack())));
                return;
            }
            Block block = player.getTargetBlockExact(6);
            if (SpawnerService.isSpawner(block)) {
                SpawnerData data = plugin.spawners().read(block);
                if (data != null) {
                    Messages.send(player, settings(), "inspect-spawner", null, Map.of(
                            "type", data.type() == null ? "EMPTY" : data.type().getKey().getKey().toUpperCase(Locale.ROOT),
                            "amount", String.valueOf(data.size()),
                            "speed", String.valueOf(data.speed()),
                            "spawn_amount", String.valueOf(data.amount()),
                            "range", String.valueOf(data.range())));
                    return;
                }
            }
            Messages.send(player, settings(), "inspect-nothing");
        });
    }

    private void give(CommandSender sender, String[] args) {
        if (args.length < 3) {
            settings().help().forEach(line -> sender.sendMessage(TextParser.parse(line)));
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            Messages.send(sender, settings(), "player-not-found");
            return;
        }
        EntityType type = SpawnerData.parseType(args[2]);
        if (type == null) {
            Messages.send(sender, settings(), "unknown-mob", null, Map.of("type", args[2]));
            return;
        }
        Integer amount = args.length > 3 ? Numbers.parseInt(args[3]) : Integer.valueOf(1);
        Integer stack = args.length > 4 ? Numbers.parseInt(args[4]) : Integer.valueOf(1);
        if (amount == null || amount < 1 || amount > 2304) {
            Messages.send(sender, settings(), "invalid-number", null, Map.of("value", args[3]));
            return;
        }
        if (stack == null || stack < 1) {
            Messages.send(sender, settings(), "invalid-number", null, Map.of("value", args[4]));
            return;
        }
        int items = amount;
        int perItem = stack;
        SchedulerUtils.runForEntity(plugin, target, () -> {
            ItemStack item = plugin.spawners().createItem(type, perItem, 0, 0, 0);
            int left = items;
            while (left > 0) {
                ItemStack part = item.clone();
                part.setAmount(Math.min(left, part.getMaxStackSize()));
                left -= part.getAmount();
                for (ItemStack overflow : target.getInventory().addItem(part).values()) {
                    target.getWorld().dropItemNaturally(target.getLocation(), overflow);
                }
            }
        });
        Messages.send(sender, settings(), "given", null, Map.of(
                "player", target.getName(),
                "amount", String.valueOf(items),
                "name", (perItem > 1 ? perItem + "x " : "") + type.getKey().getKey()));
    }

    private void clear(CommandSender sender, String[] args) {
        String what = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "all";
        boolean mobs = what.equals("all") || what.equals("mobs");
        boolean items = what.equals("all") || what.equals("items");
        String world = args.length > 2 ? args[2] : null;
        AtomicInteger entities = new AtomicInteger();
        AtomicLong amount = new AtomicLong();
        for (Entity entity : plugin.tracker().entities()) {
            SchedulerUtils.runForEntity(plugin, entity, () -> {
                if (!entity.isValid() || world != null && !entity.getWorld().getName().equalsIgnoreCase(world)) {
                    return;
                }
                if (mobs && entity instanceof Mob mob && MobStacks.size(mob) > 1) {
                    amount.addAndGet(MobStacks.size(mob));
                    entities.incrementAndGet();
                    mob.remove();
                } else if (items && entity instanceof Item item && ItemStacks.amount(item) > 1) {
                    amount.addAndGet(ItemStacks.amount(item));
                    entities.incrementAndGet();
                    item.remove();
                }
            });
        }
        Bukkit.getGlobalRegionScheduler().runDelayed(plugin, task -> Messages.send(sender, settings(), "cleared", null,
                Map.of("entities", String.valueOf(entities.get()), "amount", String.valueOf(amount.get()))), 5L);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("rexstacker.admin")) {
            return List.of();
        }
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(SUBCOMMANDS);
        } else if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            Bukkit.getOnlinePlayers().forEach(player -> options.add(player.getName()));
        } else if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            for (EntityType type : Registry.ENTITY_TYPE) {
                if (type.isSpawnable() && type.isAlive()) {
                    options.add(type.getKey().getKey());
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("clear")) {
            options.addAll(List.of("mobs", "items", "all"));
        } else if (args.length == 3 && args[0].equalsIgnoreCase("clear")) {
            Bukkit.getWorlds().forEach(world -> options.add(world.getName()));
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        options.removeIf(option -> !option.toLowerCase(Locale.ROOT).startsWith(prefix));
        return options;
    }
}
