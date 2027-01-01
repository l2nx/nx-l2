# Lairs, dungeons, spawns and places of teleporters: twelve repairs

## Why

Bugs found while reading the code and the data. None of them was played:

- who loses the connection while a boss lair loads has 30 seconds to come back, not 30 minutes (l2nx/nx-l2#911);
- the empty nest of Sailren stays shut for up to 53 minutes (l2nx/nx-l2#1003);
- the film of Lindvior starts for a whole crowd in one pass of the world loop (l2nx/nx-l2#975, point 3);
- the way back to the entrance of Pailaka, Devil's Legacy leads out of the dungeon (l2nx/nx-l2#997);
- the prisoners of the Hellbound town lose their petrification after twelve minutes and cannot be freed any more
  (l2nx/nx-l2#1002);
- a guard of the Sanctum of the Lords of Dawn teleports a player who has left (l2nx/nx-l2#996);
- the Four Sepulchers ask only the leader for the weight of the bag (l2nx/nx-l2#1004), and two charms
  there name each other's device (l2nx/nx-l2#995);
- two dungeons refuse a party with a message whose parameters do not fit its text (l2nx/nx-l2#983);
- the Dimensional Rift starts with a waiting room that has no place to arrive (l2nx/nx-l2#977);
- the chamberlain of Oren teleports to a wrong place instead of the Ancient Battleground (l2nx/nx-l2#1001);
- six monsters stand far above or below the ground (l2nx/nx-l2#1000);
- a strip of 58,000 units over the sea of Gracia counts as landing ground (l2nx/nx-l2#999).

## What Changes

- Who was let into a boss lair and leaves the game on the way has the time to come back that the lair gives to those inside.
- A raid on Sailren in which nobody strikes for ten minutes ends, also when nobody is left in the nest.
- A film for many starts in portions.
- Devil's Legacy brings the player back to the entrance inside the run.
- The prisoners stay petrified until they are freed or Amaskari is dead.
- A guard of the Sanctum teleports only who is still in its run.
- Each member of a party is asked for the weight of the bag before the Four Sepulchers. The first two charms say which device is gone.
- The refusal of the Ice Queen's Castle names the player. The one of the Urban Area about another instance zone has no parameter.
- Rift data with a room to which players are sent and that has no place, or half of one, are refused at the start.
- One place of a teleport list, the heights of six spawns and one corner of a landing zone are corrected.

> 🤖 Machine decision, 2026-12-26: no delta spec, instead of one for each area. No capability holds these rules yet, and the repairs add none: they make the
> server do what its own code, pages and data say. Not validated by a human.

## Impact

- **Players:** see above. Nobody loses anything by the change.
- **Operators:** a server with its own `DimensionalRift.xml` in which such a room has no place does not start, and the log names area and room.
- **Code:** `BossZone`, `Scene`, `DimensionalRiftData`; the scripts `Sailren`, `PailakaDevilsLegacy`, `UrbanArea`, `SSQSanctumOfTheLordsOfDawn`,
  `FourSepulchers`, `IceQueensCastle`.
- **Data:** `teleporters/chamberlain/35226.xml`, `spawns/Others/17_23.xml`, `18_22.xml` and `24_21.xml`, `zones/landing.xml`.
- **Settings, database, API, other repositories:** none.

## Out of scope

- Healer monsters that heal only the dead of their clan (l2nx/nx-l2#998): its test is in the hands of another
  change.
- The other two points of l2nx/nx-l2#975, and the two dungeons of l2nx/nx-l2#953.
- The same wrong parameter in `DemonPrinceFloor` and `RankuFloor`, which another change rewrites.
- Everything else the classes named here do.
