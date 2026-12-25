# The bag of a pet

## Why

- A player of the 557 client cannot give a pet anything, take it back or feed it: neither the packets nor the list are there.
- The client is told of the bag by hand in ten places, so each new way for an item to move has to remember it.
- Most refusals leave the client without an answer, and asking for more than is left is punished, though a pet eats by itself and an honest client can be one meal behind.

## What Changes

- New capability `game/item/pet-inventory`: the bag of a pet notes its changes as the inventory of a player does, and the owner is told once in a pass.
- Four commands for both protocols: give, take back, use an item, pick one up.
- Every refusal is told; asking for more than there is is refused and no longer punished.
- Nothing is given to a pet during an exchange with another player, as nothing is dropped then.
- A starving pet that does not go for an item is told of as such; until now the player got the message about a party room.

## Impact

- **Code:** slice `pet`; `WatchedBag` of the slice `item` for both bags; four packet classes of High Five go.
- **Protocols:** 557 gets the list (0xB3) and the update (0xB4) and sends 0x2C, 0x94, 0x95 and 0x98 as High Five does. No real 557 client confirms any of them.
- **Players:** as above. No table, no setting.

## Out of scope

- The name of a pet, its growth and its exchange.
- Which items a pet eats, and when it is hungry.
