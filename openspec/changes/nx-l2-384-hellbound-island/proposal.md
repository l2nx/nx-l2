# The island of Hellbound changes with its level, and only what the level changes

## Why

- The level of the island decides who lives there and which doors are open, and nothing says so but the code.
- A new level gave full health to everybody on the island: a monster in the middle of a fight was whole again because somebody else's kill had raised the level.

## What Changes

- Whoever lives on the island at the old level and at the new one is left as it is, wounds included.
- A mistake in the file of the inhabitants or in that of the trust stops the start and names the place; before, the island stayed without what the file gives, or without a part of it.

## Impact

- **Code:** the slice `hellbound` owns the inhabitants and the doors; the script `HellboundTrust` keeps what a kill is worth.
- **Data:** `HellboundSpawns.xml` moves to the data of the server.
- **API, database, other repositories:** none.

## Out of scope

- How the players raise the level: trust, quests and the death of Derek stay as they are.
