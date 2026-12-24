## 1. What ships do today

- [x] 1.1 Recorded on the old code: the whole round of all five ferries and of the airship to Gracia, a voyage of a clan airship with helm, map, fuel and teleport; seen by a passenger, a stowaway, both piers and somebody who comes up under way (`VoyageScenes`).
- [x] 1.2 Measured on the old code (`VoyageSpeeds`): over three runs a step takes 7, 7 and 13 to 27 us with 0, 50 and 500 passengers, the slowest 3.5 ms; 500 put ashore in one pass take 21 to 39 ms, 42 ms the first time. So each step goes on moving every passenger, and only the way ashore is divided. On the new code a step takes 9, 8 and 18 us.

## 2. A ship that is no creature

- [x] 2.1 Commands and view events; the bytes of protocol 267 stay the same (`VehicleMappersTest`, recorded from the old packets).
- [x] 2.2 The managers and the licences move into the slice `vehicle` as they are.
- [x] 2.3 A movement of its own (`Voyage`). A pass longer than a whole leg skips no point that does something.
- [x] 2.4 `Aboard` and `Passengers`: one list. Ashore in portions: 500 on board, one logs out half way, one dies.
- [x] 2.5 `Vehicle` on `WorldObject`; the AI classes, the stats, the templates and the subclasses go.
- [x] 2.6 The fuel in the licence (#638).
- [x] 2.7 The other client sees ships and steers them (`VehicleMappers` and `VehicleDecoders`). No real client confirms the packets.
- [x] 2.8 The paid summon in the licence, passengers stored ashore (#705).

## 3. Walks over the creatures of the world

A ship is no longer found by any of them.

- **Found one and no longer does:** `Confuse` (a confused monster may go for a ship and strike it in vain), `TrapTask` (a trap without a master goes off at one), `//kill`, `//heal` and `//res` with a radius and the effects of a game master.
- **An NPC that sees somebody (`ON_CREATURE_SEE`), read one by one:** none of the sixteen scripts wants a ship.
  - Ask for a player: `LegendOrcBuff`, `Rooney`, `PrimevalIsle`, `Dorian`, `Gordon`, `IceQueensCastle`, `PailakaInjuredDragon`, `PailakaSongOfIceAndFire`, `Q00021_HiddenTruth`, `Q00114_ResurrectionOfAnOldManager`, `Q00275_DarkWingedSpies`, `Q00454_CompletelyLost`.
  - `SilentValley` asks for a player or its servitor, `ShadowSummoner` for the id of one NPC, `Baium` for somebody in its lair.
  - `BlackdaggerWing` casts at whoever it sees: it could cast at a ship, without any effect.
- **Passed a ship over before, each by its own filter:** the areas of skills (`Area`, `AreaCorpseMob`, `AreaSummon`, `BehindArea`, `BehindAura`, `FrontArea`, `FrontAura`: something to hunt or a playable), `Ground` (an offensive skill has to be allowed on it), `Hide`, `HellboundCore`, `Q00727_HopeWithinTheDarkness` and `SiegeGuardAI` (a kind of NPC), `IceQueensCastle` (an id), `Baium` (attackers it remembers), `NpcBufferAI` (friend or enemy of a player), `FakeDeaths` and `SkillChoice` (who aims at somebody), `TargetChoice` and `AutoPlayTaskManager` (whom one may fight), `PrivateStores` (who keeps stores away).
- **`AreaFriendly`** gave its buff to a ship close by as to a friend; without any effect, and no longer.
