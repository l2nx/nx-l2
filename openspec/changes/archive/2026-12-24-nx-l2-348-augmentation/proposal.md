# Augmentation is a slice, for both clients

## Why

- Six packets of the High Five client held the rules of augmenting an item, with the table of life stones and the price of a removal, the latter written twice. The client of 557 could not augment one.
- Several requests got no answer, which leaves a client waiting in its window. A removal did not ask what a roll asks: it went through while the player was fishing or enchanting.
- Which NPC may serve was remembered from the last dialog. The client of 557 may have the window open without one.

## What Changes

- `augmentation/Augmentations` holds the rules: what can be augmented, what a roll costs, taking the options off. `augmentation/LifeStone` is the table of the stones. Both clients have the same commands and are told the same events.
- The rule of High Five for both: a roll is applied at once, a second one needs a removal first.
- Every request is answered, a refusal with its reason. A removal asks the same of the player as a roll.
- A roll and a removal need a blacksmith near, one whose page offers it. A test compares the list with the pages.

## Impact

- **Specs:** new capability `game/item/augmentation`.
- **Code:** a new slice `augmentation`; six packets of High Five and two values of `NpcService` are gone.
- **Players:** the client of 557 can augment items and take the options off.
- **Data:** none.
