---
title: Settings
description: The main settings in config.yml.
---

## settings

| Key | Default | What it does |
|---|---|---|
| `storage.type` | `sqlite` | `sqlite` or `mysql` |
| `save-interval-minutes` | `5` | How often changed data is saved. Players are always saved when they leave |
| `default-pet-limit` | `30` | Pets a player can own. Raise per rank with `rexpets.limit.<n>` |
| `default-active-limit` | `1` | Pets out at once. Raise per rank with `rexpets.active.<n>` |
| `stack-perks` | `true` | Perks of the same kind from several pets add up. `false` keeps the strongest |
| `require-pet-permission` | `false` | Summoning needs `rexpets.pet.<id>` |
| `disabled-worlds` | `[]` | No pets in these worlds |
| `world-active-limits` | `{}` | Fewer pets out in some worlds, like `{ spawn: 1 }` |
| `hide-when-invisible` | `true` | Pets go away while the owner is invisible, vanished or spectating |
| `allow-withdraw` | `true` | Players can turn pets into eggs |
| `click-pet-opens-menu` | `true` | Right-clicking your own mob pet opens `/pets` |
| `rename.*` | | Rename on or off, max length, timeout and blocked words |
| `xp-action-bar` | `true` | Shows XP gains in the action bar |

With one pet out allowed, summoning another pet swaps them.

## movement

| Key | Default | What it does |
|---|---|---|
| `update-ticks` | `2` | How often floating pets move. Higher sends fewer packets |
| `follow-distance` | `1.6` | How close mob pets stay |
| `teleport-distance` | `20` | Pets further than this jump back to the owner |
| `bob-height` | `0.12` | Float of head and item pets |
| `mob-speed` | `1.3` | Walking speed of mob pets |
| `nameplate` / `nameplate-format` | | Name above pets. `{name}`, `{level}`, `{rarity}`, `{rarity_color}`, `{owner}` |

## leveling and rarities

XP from level N to N+1 is `base * N^exponent * rarity xp-multiplier`. With the defaults, a common pet needs about 30,000 XP to reach level 30.

Each rarity has a `name`, `color`, `stat-multiplier`, `xp-multiplier`, `max-level` and `weight`. Rarities are listed from most common to rarest; that order is what "the next rarity" means for rarity stones and `min-rarity` perks. `weight` is used whenever a random rarity is rolled.

## xp

Pets get full XP from their own category, `other-category-rate` from the rest, and pets with category `ALL` get `all-category-rate` of everything. Each category has a list of block, mob or item names with `*` wildcards. The first match wins, so exact names go before patterns.

Placed blocks never count, crops only count when fully grown, mobs from spawners give `spawner-mob-rate` of their XP, and creative mode is ignored.

## menus, egg, sounds, messages

Every title, item and line can be changed. Lines with only `{perks}` expand to the pet's perks.
