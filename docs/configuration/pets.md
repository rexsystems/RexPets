---
title: Pets
description: Adding and changing pets in pets.yml.
---

Each key under `pets:` is a pet id. Ids may use lower case letters, digits, `_` and `-`.

```yaml
pets:
  fox:
    name: '<#ff8a3d>Fox'
    category: FORAGING
    icon: FOX_SPAWN_EGG
    model:
      type: MOB
      entity: FOX
      baby: true
    rarities: [common, uncommon, rare, epic, legendary, mythic]
    permission: ''
    description:
      - '<gray>A quick little fox.'
    perks:
      - type: DOUBLE_DROPS
        on: foraging
        base: 3
        per-level: 0.3
        max: 60
        text: '<gray>Double log drops: <green>{value}%'
```

## model

| type | Keys | Looks like |
|---|---|---|
| `MOB` | `entity`, `baby` | A real mob that walks after the owner. It can't be hurt, pushed, leashed, bred or traded with, and never targets anything |
| `ITEM` | `material`, `scale`, `spin`, `height` | Any item floating next to the owner |
| `HEAD` | `texture`, `scale`, `spin`, `height` | A textured head. Paste the base64 "Value" from a head site |

Any model can have a `particle` trail, such as `FLAME`, `END_ROD`, `HAPPY_VILLAGER` or `SOUL_FIRE_FLAME`. Particles that need extra data are skipped.

Hostile mob pets show as their icon in peaceful worlds, because peaceful removes hostile mobs.

## icon

A material, or `texture:<base64>` for a head. It's used in menus and on eggs.

## perks

Value = `(base + per-level * (level - 1)) * rarity stat-multiplier`, capped at `max`.

| type | Extra key | Value |
|---|---|---|
| `POTION` | `effect` | Effect level. `max: 2` means at most level II |
| `DAMAGE_BONUS` | `target`: mobs, players, all | Percent more damage |
| `DAMAGE_REDUCTION` | `cause`: all, fall, fire, projectile, explosion, magic, melee or any damage cause | Percent less damage. 100 blocks it |
| `XP_BOOST` | | Percent more XP from orbs |
| `DOUBLE_DROPS` | `on`: mining, foraging, farming, mobs | Percent chance |
| `FISHING_LUCK` | | Percent chance to double a catch |
| `AUTO_SMELT` | | Percent chance that mined ores drop smelted |
| `REGENERATION` | `interval` seconds | Health healed (2 = one heart) |
| `MONEY` | `on`: kill, mine, harvest, fish, all; `chance` | Money per action |
| `HUNGER_SAVER` | | Percent chance to keep hunger |
| `MAGNET` | | Radius that pulls dropped items |
| `PET_XP_BOOST` | | Percent more XP for all the owner's pets |

`min-rarity` locks a perk below that rarity. Locked perks show as a lock line in menus.

`text` is the lore line. `{value}` is the current value, `{roman}` the value as I, II, III.
