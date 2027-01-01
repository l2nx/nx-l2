# Six slips of the area scripts are repaired

## Why

The conversions of the scripts of `ai/areas` (changes `nx-l2-384-area-scripts` and `nx-l2-384-area-scripts-2`) kept six slips of the old
scripts on purpose, so that a conversion changes nothing. Each is a bug of its own and is repaired here, after its script is converted:

- a party with exactly enough points gets no Morale Boost in Dragon Valley, depending on the order of its members (l2nx/nx-l2#905);
- a Solina Knight Captain cries out again at once, and a cry lets it call a second knight (l2nx/nx-l2#903);
- an Ascetic Solina tries its delayed skill once in its life (l2nx/nx-l2#904);
- Soldier Ginby shows the page of a successful entry to a player who was refused (l2nx/nx-l2#906);
- the host of the talent show on Fantasy Isle never says one of his lines (l2nx/nx-l2#913);
- the staff of the talent show leaves out its second gesture (l2nx/nx-l2#914).

## What Changes

- Dragon Valley: the points of a party are whole tenths; 1, 2 and 3 points are enough in any order.
- Monastery of Silence: a captain that has cried out is quiet for ten seconds and calls one knight in its life; an Ascetic watches again
  after every try.
- Secret Area: only a player who has gone in sees the page of the entry.
- Fantasy Isle: the host says "Now we're in for a real treat." before he announces the circus, and each member of the staff makes a
  gesture 12.5 seconds after it comes.

Players notice all six: that is their purpose. The owner agreed to repair the first four (2026-12-25).

> 🤖 Machine decision, 2026-12-25: the two slips of the talent show are repaired as well, instead of kept as they are: the old class lists
> the line and writes the gesture, and only a slip keeps each from happening. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: no delta spec. No capability holds these hunting grounds, and the repairs make the scripts do what their
> own numbers and pages say. Not validated by a human.

## Impact

- **Code:** `chronicles/high-five/scripts` (`ai/areas`: `DragonValley`, `MonasteryOfSilence`, `Gracia/instances/SecretArea`, `FantasyIsle/TalentShow`, with their tests).
- **Data, API, database, other repositories:** none.

## Out of scope

- Called monsters that stay until they are killed: kept as they are.
- New numbers: chances, times and points stay.
- The issue also expects that a captain who has called its knight cries out no more. It still may, in training: a cry has no effect on the call
  (design §2).
