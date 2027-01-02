# The small dungeons, the Maguens and the guards of the air harbour on the script API

## Why

Thirteen classes still extend the old `Quest` classes (l2nx/nx-l2#384). They belong to six small features, and what each of them is is hard to see:

- The Chambers of Delusion are one script in seven classes. Six of them hold nothing but numbers.
- What a run remembers stands in a text map: the party, the room, two timers, whether Amaskari is dead, the guards of four corners in four lists.
- The fight against Lematan is a chain of named timers and a number from 0 to 2 on the boss.
- A Maguen lives in two scripts: `Nemo` calls one and starts a timer of the other by its name.
- The four dungeons bring 29 to 180 NPCs in one pass of the world loop, which may take 50 ms at most. About fifty take longer than that before the eyes of a large group.

## What Changes

- One script `ChambersOfDelusion` with a row for each chamber replaces the seven classes. The pages of the six guardians and the 38 managers name it.
- `PailakaDevilsLegacy`, `SSQSanctumOfTheLordsOfDawn`, `UrbanArea` and `ZealotOfShilen` are rewritten under their names as `Script`.
- `Maguen` gets a folder of its own and takes in Nemo, who gives the collector and calls a Maguen for practice.
- What the scripts of the Devil's Isle and of the town spawn from constants moves into the instance templates.
- The monsters, guards and chests of all four dungeons come one by one behind the players (`ReflectionScope.spawnGroupInTurn`). A party goes through the rooms of a chamber and out one by one.
- The common code gets four small methods (design §2).
- `GraciaLoader` has nothing to start any more and goes. `HellboundLoader` loses the line of the town.

Only the leader of the party that has entered a chamber gives orders, and the way out takes everybody inside. The Devil's Isle opens only to who is on quest 129. The plasma of a catch is added to those gathered, and a Maguen for practice
gives none.

Chances, numbers, places, lines and times stay as they are. What a player can notice is listed in design §9.

## Impact

- **Code:** `chronicles/high-five/scripts` (`instances`, `ai/areas/Gracia`, `ai/areas/Hellbound/Instances`), `chronicles/high-five/server` (`reflection/ReflectionScope`, `script/Scenes`,
  `world/Neighbours`).
- **Data:** the instance templates 2, 44 and 127 to 132, 44 pages of `data/html/default`, the seven pages of Nemo. No new file format.
- **API, database, settings, other repositories:** none. The stored way back of who enters a chamber keeps its name.

## Out of scope

- The workshop of Tully, the last script `HellboundLoader` starts: it has a change of its own.
- The quests 129 and 195, `DelusionTeleport`, `Kanaf` and `Amaskari`: they are on the script API already and are used as they are.
- Any other change of the rules of these places: that is a change of the game, with an issue of its own.
