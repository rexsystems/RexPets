---
title: Eggs, candy and the shop
description: Pet eggs, candy items and the pet shop.
---

## Eggs

Shift + right-click a pet in `/pets` to turn it into an egg. The egg keeps the pet's rarity, level, XP and name, so it can be sold, traded or stored. Right-clicking the egg adds the pet back to a collection. Eggs can't be placed, eaten or used as spawn eggs.

Admins can give eggs with `/pets give <player> <pet> <rarity> <level> item`.

## Candy

Candy lives under `candies:` in `config.yml`.

- `kind: xp` gives `amount` XP to the first pet the player has out
- `kind: rarity` raises that pet one rarity, up to `max-rarity`

Give candy with `/pets candy <player> <candy> [amount]`.

## Shop

`/pets shop` sells anything under `shop.items`:

```yaml
shop:
  items:
    fox:
      pet: fox
      rarity: common
      price: 5000
      slot: 10
    mystery:
      pet: random
      rarity: random
      price: 25000
      slot: 16
      icon: ENDER_CHEST
      name: '<light_purple>Mystery Pet'
    small_candy:
      candy: small
      amount: 1
      price: 1500
      slot: 20
```

The shop needs Vault and an economy plugin. If the collection is full, a bought pet comes as an egg.
