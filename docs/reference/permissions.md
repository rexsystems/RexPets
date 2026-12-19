---
title: Permissions
description: RexPets permissions.
---

| Permission | Default | What it does |
|---|---|---|
| `rexpets.use` | everyone | Open `/pets`, list and put away pets |
| `rexpets.summon` | everyone | Summon pets |
| `rexpets.rename` | everyone | Rename pets |
| `rexpets.rename.colors` | op | Colors and gradients in pet names |
| `rexpets.hide` | everyone | Hide other players' pets |
| `rexpets.shop` | everyone | Open the shop |
| `rexpets.withdraw` | everyone | Turn pets into eggs |
| `rexpets.player` | | All of the player permissions above |
| `rexpets.limit.<n>` | | Own up to n pets. `rexpets.limit.unlimited` removes the limit |
| `rexpets.active.<n>` | | Have n pets out at once |
| `rexpets.xp-multiplier.<percent>` | | Pet XP boost, such as `rexpets.xp-multiplier.150` |
| `rexpets.pet.<id>` | | Summon this pet, when `require-pet-permission` is on |
| `rexpets.bypass.worlds` | op | Summon pets in disabled worlds |
| `rexpets.admin` | op | Admin commands |

The highest `limit`, `active` and `xp-multiplier` number a player has wins. RexPets checks them every few seconds, so rank changes apply without a relog.
