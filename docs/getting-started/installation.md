---
title: Installation
description: Install RexPets.
---

1. Stop the server.
2. Put `RexPets-<version>.jar` in `plugins/`.
3. Start the server. RexPets writes `config.yml`, `pets.yml` and `pets.db`.
4. Change what you want, then run `/pets reload`.

Storage type changes need a restart. Everything else reloads.

## MySQL

For a network, set `settings.storage.type` to `mysql` and fill in `settings.storage.mysql`. Every server must use the same database and `table-prefix`. `load-delay-ticks` waits a moment after a join, so the server a player came from can finish saving first.

## Giving pets from other plugins

Any plugin that runs console commands can give pets:

```
pets give %player% fox rare
pets give %player% random random
pets give %player% mini_dragon legendary 1 item
pets candy %player% small 3
```

`item` gives an egg instead of putting the pet straight in the collection. RexCrates, RexQuests and RexShop rewards work this way.
