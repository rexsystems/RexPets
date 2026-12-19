---
title: RexPets
description: Pets that follow players, level up and give perks, for Paper, Purpur, and Folia.
---

RexPets gives players pets that follow them around, learn from what they do, and give perks that grow with every level. Pets can be real baby mobs, floating items, or textured heads.

Messages use MiniMessage. Legacy `&` codes, `&#RRGGBB`, and `#RRGGBB` also work.

## Files

```
plugins/RexPets/
  config.yml   settings, rarities, XP, candy, shop, menus, sounds, messages
  pets.yml     the pets
  pets.db      player pets (SQLite)
```

`config.yml` fills in new keys on start and writes `config.yml.bak.<timestamp>` first. Rarities, candy, shop items and XP lists are yours: entries you delete there stay deleted.

`pets.yml` is never touched by the plugin.

## Next

- [Installation](/rexpets/getting-started/installation/)
- [Pets](/rexpets/configuration/pets/)
- [Levels and perks](/rexpets/guides/levels-and-perks/)
