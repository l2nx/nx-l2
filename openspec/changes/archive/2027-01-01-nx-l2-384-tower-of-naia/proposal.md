# The Tower of Naia and two floors of the Tower of Infinitum on the script API

## Why

Three more scripts of Hellbound still extend the old `Quest` classes (l2nx/nx-l2#384). What they are is hard to see:

- `TowerOfNaia` is one class of over 700 lines for three things: the lock at the entrance, twelve rooms that a machine opens, and the challenge of the
  spores in the core under the tower. The core has nothing in common with the other two, neither an NPC nor a number.
- What a room is stands in three maps, and what happens in it in two more. What a spore of the core stands for is found by its position in
  five arrays, whose order matters.
- `DemonPrinceFloor` and `RankuFloor` are nearly the same 200 lines twice, with other numbers.

## What Changes

- `TowerOfNaia` is rewritten under its name as `Script`: the lock and the rooms, one table with a row for each room (design §3, §4).
- The challenge of the spores becomes a script of its own, `CoreNaia` (design §5).
- The two floors become one script, `BossFloors`, with a row for each floor (design §6). The four pages that name the old scripts name the new one.
- `Pack` gets one method: who of it still stands (design §2).

Chances, numbers, places, lines and times stay as they are. What little a player can notice is listed in design §7.

## Impact

- **Code:** `chronicles/high-five/scripts` (`ai/areas/Hellbound`), `chronicles/high-five/server` (`script/Pack`).
- **Data:** four pages of `data/html/default` and the two refusals of the floors, which stand in the datapack twice today. No new file format.
- **API, database, other repositories:** none. The stored date of the Mutated Elpy keeps its name.

## Out of scope

- The town of the natives (`UrbanArea`) and the workshop of Tully: each has a change of its own.
- `NaiaLock`, `Epidos`, `DemonPrince`, `Ranku` and `TowerOfInfinitum`: they are on the script API already and are used as they are.
- Any change of the game: it gets an issue of its own.
