# Four slips of the area scripts are repaired

## Why

The conversion of the scripts of `ai/areas` (change `nx-l2-384-area-scripts`) kept four slips of the old scripts on purpose, so that a
conversion changes nothing. Each is a bug of its own and is repaired here, after its script is converted:

- a party with exactly enough points gets no Morale Boost in Dragon Valley, depending on the order of its members (l2nx/nx-l2#905);
- a Solina Knight Captain cries out again at once, and a cry lets it call a second knight (l2nx/nx-l2#903);
- an Ascetic Solina tries its delayed skill once in its life (l2nx/nx-l2#904);
- Soldier Ginby shows the page of a successful entry to a player who was refused (l2nx/nx-l2#906).

## What Changes

- Dragon Valley: the points of a party are whole tenths; 1, 2 and 3 points are enough in any order.
- Monastery of Silence: a captain that has cried out is quiet for ten seconds and calls one knight in its life; an Ascetic watches again
  after every try.
- Secret Area: only a player who has gone in sees the page of the entry.

Players notice all four: that is their purpose. The owner agreed to repair them (2026-12-25).

> 🤖 Machine decision, 2026-12-25: no delta spec. No capability holds these hunting grounds, and the repairs make the scripts do what their
> own numbers and pages say. Not validated by a human.

## Impact

- **Code:** `chronicles/high-five/scripts` (`ai/areas`: `DragonValley`, `MonasteryOfSilence`, `Gracia/instances/SecretArea`, with their tests).
- **Data, API, database, other repositories:** none.

## Out of scope

- Called monsters that stay until they are killed: kept as they are.
- New numbers: chances, times and points stay.
