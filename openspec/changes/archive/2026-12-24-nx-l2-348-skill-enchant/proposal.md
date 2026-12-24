# Enchanting a skill is in the slice, for both clients

## Why

- Six packets of the High Five client held the rules of enchanting a skill, the same checks in each of them. The client of 557 could not enchant one.
- A step after the last one of a route was paid for and took every enchant away: the server answers for a level that is not there with the last plain one.

## What Changes

- `enchant/SkillEnchants` holds the rules: what is offered, what it costs and how each of the four kinds ends. Both clients have the same three commands and are told the same events.
- A step that is not there is refused before anything is paid, and its price is not shown.
- The four kinds ask the same of the player. Until now only the normal enchant was refused while buffs are for sale; an exchange and a store now stop all of them too. Every refusal is told.
- What can be enchanted is what the player has learned, not what an item or a transformation gives.

## Impact

- **Specs:** new capability `game/character/skill-enchant`.
- **Code:** the slice `enchant`; six packets of High Five are gone.
- **Players:** nobody loses a skill at the end of a route; the client of 557 can enchant skills.
- **Data:** none.
