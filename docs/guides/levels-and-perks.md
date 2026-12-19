---
title: Levels and perks
description: How pets level up and what their perks do.
---

## Getting XP

Pets learn while they are out. Each XP gain goes to every pet the player has out:

- a pet of the same category gets all of it
- a pet of another category gets `other-category-rate` (25% by default)
- a pet with category `ALL` gets `all-category-rate` (75% by default)

`rexpets.xp-multiplier.<percent>` and `PET_XP_BOOST` perks raise all of it.

When a pet levels up, the owner gets a message, a sound, a title and a few particles, and the pet's nameplate updates.

## Perks

Perks only work while the pet is out. With `stack-perks: true`, two pets with the same perk add up; with `false`, only the strongest counts.

Potion effects from pets are infinite and have no particles. RexPets only removes effects it gave, so beacons and potions keep working.

Double drops and auto-smelt skip blocks a player placed, unripe crops, silk touch and creative mode. Mob double drops skip spawner mobs and players.

## Rarities

Higher rarities multiply every perk and need more XP per level. A rarity stone moves the pet one rarity up and keeps its level and XP.
