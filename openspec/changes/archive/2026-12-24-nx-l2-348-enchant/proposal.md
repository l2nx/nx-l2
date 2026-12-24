# Enchanting an item is one slice for both clients

## Why

- A packet of the High Five client held the rules of enchanting, eight hundred lines of them, half of it copies of one log line. The client of 557 could not enchant at all.

## What Changes

- `enchant/Enchants` holds the rules: what goes into the window, how an enchant ends, what the item becomes.
- Both clients have the same commands and are told the same events: the window opens, the item and the support item are in, the enchant has ended.
- `enchant/Attributes` holds the rules of attributes: stones put them on, an NPC takes them off. An item takes only the attributes its kind allows, and one it cannot have is refused, not punished.
- The log has one line for every enchant.
- An enchant is decided first and paid for then: a refusal takes no scroll. One that comes before the bar of the High Five client is full is refused and no longer punished.

## Impact

- **Specs:** new capabilities `game/item/enchant` and `game/item/attribute`.
- **Code:** the slice `enchant`; six packets of High Five are gone.
- **Players:** a refused enchant costs no scroll. The client of 557 can enchant, and may name how many attribute stones to use.
- **Data:** none.

## Out of scope

- Enchanting a skill and augmentation.
- The windows only 557 has: a series of enchants, points, joining two items.
