<p align="center">
  <img src=".github/icon.png" alt="RexPets" width="128">
</p>

# RexPets

Pets that follow your players, learn from what they do, and give perks that matter. Built for Paper, Purpur, and Folia, with no NMS, so it doesn't break on every Minecraft update.

<p>
  <img src="https://img.shields.io/badge/Minecraft-1.21%2B-62B47A?style=for-the-badge" alt="Minecraft 1.21+">
  <img src="https://img.shields.io/badge/Java-21-blue?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 21">
  <img src="https://img.shields.io/badge/Folia-supported-8A5CF5?style=for-the-badge" alt="Folia supported">
</p>

## Features

- **16 pets out of the box:** fox, bee, silverfish, axolotl, wolf, cat, parrot, panda, rabbit, allay, turtle, strider, snifflet, mini dragon, wither skull and emerald spirit
- **Three looks:** real baby mobs that walk after you, floating items (like a mini dragon head), or any textured head
- **Rarities:** Common to Mythic, each with its own stat and XP multiplier, max level and drop weight. Add or rename as many as you want
- **Levels 1 to 100**, with XP from mining, foraging, farming, fishing and combat. Pets learn fastest from their own category
- **12 perk types** that scale with level and rarity: potion effects, damage bonus, damage reduction by cause, double drops, auto-smelt, fishing luck, XP boost, regeneration, money, hunger saver, item magnet and pet XP boost. Perks can unlock at a rarity
- **Collection menu** with pages, sorting, progress bars, perk values, summon, rename and "turn into egg"
- **Tradeable eggs:** pets become items that keep level, XP and name, so they work with auctions, crates and trades
- **Candy:** XP treats and a rarity stone, all configurable
- **Shop** with fixed pets, random rarities, mystery pets and candy (Vault)
- **Rename in chat** with length and blocked-word checks. Colors and gradients only with a permission, and click or hover tags can never get in
- **Hide other players' pets** per player, for busy spawns
- **Limits by rank:** owned pets with `rexpets.limit.<n>`, pets out at once with `rexpets.active.<n>`, XP boost with `rexpets.xp-multiplier.<percent>`
- **World rules:** turn pets off per world, or lower how many can be out
- **Every command has its own permission**
- **Anti-abuse:** placed blocks give no XP or double drops, crops only count ripe, spawner mobs give less, silk touch skips double drops, creative mode is ignored
- **Lag-safe:** pets are never saved with the world, floating pets move with client-side smoothing, mob pets have no AI goals, leftovers are cleaned when chunks load, and pets hide while their owner is invisible or vanished
- **Storage:** SQLite by default, MySQL for networks, always off the main thread
- PlaceholderAPI placeholders and a config that fills in new keys by itself

## Why RexPets

| | RexPets | Typical free pet plugin | Typical paid pet plugin |
|---|---|---|---|
| Works on new versions without a new build | Yes, no NMS | Often needs an exact-version build | Varies |
| Folia | Yes | Rarely | Rarely |
| Levels, rarities and real perks | Yes | Cosmetic only | Yes |
| Permission per command | Yes | Varies | Not always |
| Tradeable eggs that keep progress | Yes | No | Varies |
| Extra plugins needed | None | Some need addons | Some need ModelEngine or a library |

## Requirements

- Java 21
- Paper, Purpur, or Folia 1.21 or newer
- Optional: Vault with an economy plugin (shop and money perks), PlaceholderAPI

## Install

1. Put the jar in `plugins/`
2. Restart the server
3. Edit `plugins/RexPets/config.yml` and `plugins/RexPets/pets.yml`
4. Run `/pets reload`

## Commands

| Command | Permission |
|---|---|
| `/pets` | `rexpets.use` |
| `/pets list` | `rexpets.use` |
| `/pets summon <number\|name>` | `rexpets.summon` |
| `/pets despawn` | `rexpets.use` |
| `/pets rename <name\|reset>` | `rexpets.rename` |
| `/pets hide` | `rexpets.hide` |
| `/pets shop` | `rexpets.shop` |
| `/pets give <player> <pet\|random> [rarity\|random] [level] [item]` | `rexpets.admin` |
| `/pets candy <player> <candy> [amount]` | `rexpets.admin` |
| `/pets xp <player> <amount>` | `rexpets.admin` |
| `/pets setlevel <player> <level>` | `rexpets.admin` |
| `/pets reload` | `rexpets.admin` |

Aliases: `/rexpets`, `/pet`, `/rpets`

Crates, quests and votes can hand out pets with `/pets give %player% random random` or eggs with `... 1 item`.

## Permissions

| Permission | Default | What it does |
|---|---|---|
| `rexpets.use` | everyone | Open `/pets`, list and put away pets |
| `rexpets.summon` | everyone | Summon pets |
| `rexpets.rename` | everyone | Rename pets |
| `rexpets.rename.colors` | op | Colors and gradients in names |
| `rexpets.hide` | everyone | Hide other players' pets |
| `rexpets.shop` | everyone | Open the shop |
| `rexpets.withdraw` | everyone | Turn pets into eggs |
| `rexpets.limit.<n>` | | Own up to n pets (`unlimited` works too) |
| `rexpets.active.<n>` | | Have n pets out at once |
| `rexpets.xp-multiplier.<percent>` | | Pet XP boost, for example `150` for 1.5x |
| `rexpets.pet.<id>` | | Needed per pet when `require-pet-permission` is on |
| `rexpets.bypass.worlds` | op | Pets in disabled worlds |
| `rexpets.admin` | op | Admin commands |

## Placeholders

| Placeholder | Value |
|---|---|
| `%rexpets_owned%` | Pets owned |
| `%rexpets_limit%` | Pet limit |
| `%rexpets_active_count%` | Pets out now |
| `%rexpets_active_limit%` | Pets allowed out |
| `%rexpets_hidden%` | Whether other pets are hidden |
| `%rexpets_active_name%` | Name of the first pet out |
| `%rexpets_active_name_colored%` | Same, as MiniMessage |
| `%rexpets_active_type%` / `_type_id` | Pet type |
| `%rexpets_active_rarity%` | Rarity |
| `%rexpets_active_level%` / `_max_level` | Level |
| `%rexpets_active_xp%` / `_xp_needed` / `_progress` | XP toward the next level |
| `%rexpets_active_category%` | Category |

## Documentation

The pages in [docs/](docs/index.md) drop into a Starlight site at `src/content/docs/rexpets/`. Paste `docs/sidebar.mjs` into the site sidebar.

## Build

```
mvn clean package
```

## License

[AGPL-3.0](LICENSE)
