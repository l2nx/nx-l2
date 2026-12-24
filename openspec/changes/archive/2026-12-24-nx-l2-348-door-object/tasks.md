## 1. What a door does today

- [x] 1.1 Recorded on the old code: blows with six kinds of weapons, a servitor, siege weapons by their buttons, casts, every effect there is, a key, a hidden door, the way through a gate, its repair and its upgrade (`DoorCases`), and an attack by clicks (`FightScenes`).

## 2. A door that is no creature

- [x] 2.1 `Damageable`; damage, blows, formulas take one. The speed of a blow and of a skill before and after, with targets of all kinds mixed: blows -0.1 % ± 3.9, casts +0.7 % ± 2.0 over 30 pairs, a blow with a sword 6,184 to 5,814 bytes, a cast 13,417 to 12,706.
- [x] 2.2 `Condition` takes a `Damageable`.
- [x] 2.3 The AI and the choice of a target hold a `Damageable`.
- [x] 2.4 The effects that can do something to a door say so.
- [x] 2.5 `Door` on `WorldObject`; `DoorAI` and `DoorStat` go. The memory of a door before and after.
- [x] 2.6 No regeneration of a door.
- [x] 2.7 A siege weapon with an area skill can be aimed at a gate (#615).

## 3. Walks over the creatures of the world

A door is no longer found by any of them. What that means for each:

- **Still has to find a door:** `Swing` (a pole strikes the gate beside its target), `Aura` (a hidden door is detected).
- **Refuses a door today, by name or because it wants an attackable or a playable:** `Area`, `AreaCorpseMob`, `AreaFriendly`, `AreaSummon`, `AuraFriendly`, `BehindArea`, `BehindAura`, `FrontArea`, `FrontAura`, `Ground`, `NpcBufferAI`, `SiegeGuardAI`, `TargetChoice` (all four), `AutoPlayTaskManager`, `Q00727_HopeWithinTheDarkness`.
- **Looks for something a door never has or is:** `HellboundCore`, `IceQueensCastle`, `SkillChoice` (its own enemy), `FakeDeaths`, `Hide` and `AdminEffects` (whoever has the player as a target), `PrivateStores` (the least distance of a store, 0 for a door).
- **`Creature` itself, what it has seen:** no script asks whether that is a door.
- **Would find a door today and no longer does:** `Confuse` (somebody confused may go for a door), `TrapTask` (a trap without a master goes off at a door beside it), and `//kill`, `//heal` and `//res` with a radius.
- **No walk, only the class:** `Baium` (variables of its script), `QuestMasterHandler` (the name of a quest).
