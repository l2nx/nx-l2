# The Crystal Caverns and the Dark Cloud Mansion on the script API

## Why

Two more dungeon scripts still extend the old `Quest` classes (l2nx/nx-l2#384). What they are is hard to see:

- `CrystalCaverns` is one class of 2,300 lines for five things that have little to do with each other: the entrance, the Coral Garden, the
  Emerald Square, the steam corridor and the fight with Baylor. One number, the status, says where a party is in all of them.
- Nearly 400 of its lines keep the state of a run in getters and setters, some 230 more are places of monsters.
- The corridor of steam is one course played four times, written down four times.
- `DarkCloudMansion` is a row of rooms that open one after the other, spread over a chain of status numbers. The places of its monsters are
  repeated blocks of six lines each.
- Nobody can finish the Coral Garden as the data are today: its boss has to be cured of her invulnerability with an item that no monster
  drops. Baylor asks for the crystal of that boss, so nobody can come to him either.

## What Changes

- `CrystalCaverns` becomes five scripts, each with a test of its own: `CrystalCaverns` (the entrance and the choice of the way),
  `CoralGarden`, `EmeraldSquare`, `SteamCorridor` and `BaylorsLair`. Two small classes hold what they share (design §3).
- `DarkCloudMansion` is rewritten under its name as `Script`: one table of rooms and three riddles (design §9).
- The monsters with a fixed place move into the instance templates 9 and 10, as named groups (design §4).
- The common code gets a few small abilities: a group of NPCs that has to fall together, a trap that a script lays and hears of, an NPC that
  finds something on the ground, players who lose their target, a throw, the age of a run (design §2).
- The kindred of Fafurion gives the Water Dragon Scale to whoever has saved it, so the Coral Garden can be finished (l2nx/nx-l2#938, design §10).

Chances, numbers, places, lines and times stay as they are. What else a player can notice is listed in design §11.

## Impact

- **Code:** `chronicles/high-five/scripts` (`instances/CrystalCaverns`, `instances/DarkCloudMansion`, the effect `ThrowUp`),
  `chronicles/high-five/server` (`script`, `reflection`, `loot`, `movement`, `world/spawn`, `Quest.addTrap`).
- **Data:** the instance templates 9 and 10, nine pages, the drop list of the NPC 18485. No new file format.
- **API, database, other repositories:** none.

## Out of scope

- The other old dungeons: each group has a change of its own.
- The Water Dragon Claw (9700), which nobody drops (l2nx/nx-l2#938): it stays so, for the invincibility of Baylor ends by itself (design §10).
- What the old scripts never had: the traps before Darnel and behind the room of Lahm.
- Repairing what else the old scripts do oddly: this change keeps it, a repair is a change of the game with an issue of its own.
