# Valakas and the battle with Freya on the script API

## Why

The last two great bosses still extend the old `Quest` classes (l2nx/nx-l2#384). What they are is hard to see:

- `Valakas` is a class of 825 lines with 24 timers by name and a method for each picture of his two films. What he is at stands in fields of the script, which outlive him.
- `ValakasTeleporters` is the way to him. It starts his fight by the name of a timer of the other script.
- `IceQueensCastleBattle` is one class of some 1,300 lines with 44 named events. One method of more than 250 lines answers every blow. What the run is at lies in the parameters of the reflection, in the variables of an invisible NPC and in a number
  from 0 to 4. It is the last user of `InstanceScript`.
- In the last act 23 monsters appear in one pass of the world loop, and after the death of Valakas 15 cubes appear before up to 200 players.

## What Changes

- `Valakas` is rewritten under his name as `Script`, with the way to him in it, as Antharas has his. `ValakasTeleporters` goes (design §3).
- `IceQueensCastleBattle` is rewritten under its name as `Script`. The hall, Freya's skills and Glakias are classes beside it. Sirra, whose page depends on the run, belongs to it; her own script goes (design §4).
- Two methods for the service `Death` and one for `GrandBosses` (design §2).
- Monsters and cubes come one by one.
- When a single blow takes Freya from above a fifth of her health to her death, the film of Jinia and Kegor no longer begins after it (design §5).
- Glakias who falls before the clock of the hard mode runs out is a won act, and a lost act brings no Breaths (design §4).
- `InstanceScript` goes, and with it the status and the parameters of a reflection that only it used (design §9).

Chances, numbers, places, lines and times stay as they are. What a player can notice all the same stands in design §5.

## Impact

- **Code:** `chronicles/high-five/scripts` (`ai/bosses/Valakas`, `instances/IceQueensCastleBattle`; `ai/others/ValakasTeleporters` and `ai/areas/FrozenLabyrinth/Sirra` go), `chronicles/high-five/server` (`Death`,
  `GrandBosses`, `ReflectionScope`, `InstanceWorld`, `Quest`).
- **Data:** nine pages of `ValakasTeleporters` and five of Sirra move, and the links to Valakas name `Valakas`. One page that no player can reach goes. No new file format.
- **Database:** no change of a table. Valakas keeps his row in `grand_boss_states`. The right to enter his nest is kept under a new name.
- **API, other repositories:** none.

## Out of scope

- Commands of game masters for the fight with Valakas: today there are none.
- `IceQueensCastle`, Jinia in the Frozen Labyrinth and the quests of both bosses: they are on the script API already and are used as they are.
- Any other change of the game: it gets an issue of its own.
