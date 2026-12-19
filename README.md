<p align="center">
  <img src=".github/icon.png" alt="RexStacker" width="128">
</p>

# RexStacker

Mob, item and spawner stacking for Paper, Purpur and Folia. One entity stands for a whole stack, so a mob farm with ten thousand mobs runs as a few dozen entities, and dropped loot lands as one pile instead of hundreds of items.

<p>
  <img src="https://img.shields.io/badge/Minecraft-1.21%2B-62B47A?style=for-the-badge" alt="Minecraft 1.21+">
  <img src="https://img.shields.io/badge/Java-21-blue?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21">
  <img src="https://img.shields.io/badge/Folia-supported-orange?style=for-the-badge" alt="Folia supported">
</p>

## Features

**Mobs**
- Mobs of the same kind merge into one stack with a name like `57x Zombie`
- Only real look-alikes stack: colour, size, variant, profession, baby or adult, held items and levels from other plugins all have to match
- Never stacks named, tamed, leashed, ridden, saddled or chested mobs, patrol leaders, NPCs or mobs from other plugins (`CUSTOM` spawns)
- Three death modes: one at a time, the whole stack, or a set amount per kill. Fall, lava and void damage kill the whole stack by default, for mob farms
- Extra kills roll the mob's own loot table, so drop chances and Looting work like real kills. Big kills are capped and scaled, so killing 5,000 mobs costs the same as 64
- Experience for every mob that died
- Shearing, dyeing, naming, leashing, feeding, saddling, bucketing or riding a mob splits one mob off first, so the rest of the stack is untouched
- Whole stacks turn into drowned, zombified piglins and so on when one of them converts
- Optional: mobs from spawners stand still (no AI), which saves a lot of CPU on farms
- Per-mob settings for max size, merge radius and death mode

**Items**
- Drops merge into piles of any size; the ground item shows up to one normal stack and the name shows the real amount
- Players pick up as much as fits and the rest stays on the ground; hoppers pull piles in the same way
- Growing piles don't despawn early, shop display items and protected loot are left alone

**Spawners**
- Stack spawners by right-clicking a spawner with a spawner item, or by placing one nearby. Sneak to add a whole hand
- A stack of 20 spawners spawns about as much as 20 spawners, as one mob stack per cycle instead of up to 80 separate mobs
- Silk Touch pickup with a chance and an optional permission. Sneak to take the whole stack
- Menu on right-click: info, Speed, Amount and Range upgrades (Vault money or XP levels), add spawners from your inventory, take one out
- Text above stacked spawners (non-persistent, so it can never get stuck in the world)
- Explosions can protect spawners, break one, or break the whole stack, with a drop chance
- Optional cap on mobs near a spawner

**For server owners**
- No database: every stack size lives in the entity, block or item itself, so it survives restarts and can't get out of sync
- Each stack checks its neighbours on its own schedule, spread over time, on the thread that owns it (works on Folia)
- `/rexstacker stats` shows how many entities stacking saves and how much server time it uses
- PlaceholderAPI placeholders and a small API with a merge event

## Built to avoid the usual stacker bugs

| Common stacker problem | What RexStacker does |
|---|---|
| Shearing a stack, then the stack regrows wool for every sheep | The sheared sheep is split off first |
| A zombie that picked up a diamond sword drops it once per kill | Mobs holding picked-up items never stack, and copies never keep them |
| Saddles and chests drop again from every mob of a stack | Saddled and chested mobs never stack |
| Break and place a spawner over and over for XP | No XP when the spawner drops as an item |
| Spawn egg turns 100 stacked spawners into a better mob | Eggs can't change stacked spawners |
| Upgrade one spawner, break the stack, get upgraded spawners | Upgrades stay with the whole stack as one item |
| A creeper explosion deletes the rest of its stack | The rest of the stack stays |
| Slimes split into stacked small slimes | Split slimes are always single |
| Big kills lag the server rolling loot thousands of times | Loot rolls are capped and scaled |

## Requirements

- Java 21
- Paper, Purpur or Folia 1.21 or newer (Spigot is not supported)
- Vault and an economy plugin, optional, for spawner upgrades with money
- PlaceholderAPI, optional

## Install

1. Put the jar in `plugins/`
2. Restart the server
3. Change what you need in `plugins/RexStacker/config.yml`
4. Run `/rexstacker reload`

## Commands

All commands need `rexstacker.admin`. Aliases: `/rstacker`, `/stacker`.

| Command | What it does |
|---|---|
| `/rexstacker stats` | Stacks, mobs and items in them, entities saved, server time used |
| `/rexstacker inspect` | Shows the stack of the mob, item or spawner you look at |
| `/rexstacker give <player> <mob> [amount] [stack]` | Gives spawner items. `stack` puts several spawners in one item |
| `/rexstacker clear [mobs\|items\|all] [world]` | Removes stacks and piles |
| `/rexstacker stack` | Checks every stack for merging right away |
| `/rexstacker reload` | Reloads the config |

## Permissions

| Permission | Default | What it allows |
|---|---|---|
| `rexstacker.admin` | op | Every command |
| `rexstacker.spawner.place` | everyone | Place spawner items as their mob |
| `rexstacker.spawner.stack` | everyone | Add spawners to a stack |
| `rexstacker.spawner.breakstack` | everyone | Sneak-break to take a whole stack |
| `rexstacker.spawner.silktouch` | everyone | Silk Touch pickup, when `silk-touch.permission` is on |
| `rexstacker.spawner.nosilk` | op | Pick up spawners without Silk Touch |
| `rexstacker.spawner.menu` | everyone | Open the spawner menu |
| `rexstacker.spawner.upgrade` | everyone | Buy upgrades |
| `rexstacker.spawner.take` | everyone | Take spawners out of a stack in the menu |
| `rexstacker.spawner.changetype` | op | Use spawn eggs on single spawners when `allow-egg-change` is off |

## Placeholders

| Placeholder | Value |
|---|---|
| `%rexstacker_mob_stacks%` | Mob stacks with more than one mob |
| `%rexstacker_mobs%` | Mobs held by all tracked mob entities |
| `%rexstacker_item_stacks%` | Item piles with more than one item |
| `%rexstacker_items%` | Items held by all tracked piles |
| `%rexstacker_entities_saved%` | Mob entities that don't exist thanks to stacking |
| `%rexstacker_checks_per_second%` | Merge checks per second |
| `%rexstacker_task_ms%` | Milliseconds per second spent on merge checks |

## API

```java
int size = RexStackerAPI.getStackSize(entity);
RexStackerAPI.setStackSize(livingEntity, 25);
int amount = RexStackerAPI.getItemAmount(item);
int spawners = RexStackerAPI.getSpawnerStackSize(block);
ItemStack item = RexStackerAPI.createSpawnerItem(EntityType.ZOMBIE, 10);
```

Listen to `StackMergeEvent` and cancel it to keep two stacks apart.

## Notes

- After `/reload` on Folia, stacks in chunks that were already loaded are picked up again when those chunks reload. Restarting is cleaner than `/reload` on any server.
- A spawner stack multiplies spawns through mob stacks. If you turn stacking off for a mob, its spawner stacks work like one spawner.

## License

AGPL-3.0
