# Summons, two tribes, two gatekeepers and three quest NPCs on the script API

## Why

Eight small scripts under `ai/others` and `ai/areas` still extend the old `Quest` classes (l2nx/nx-l2#384):

- Three of them are no scripts of their own. Dorian, Katenar and the opponents of the summoners belong to one quest each. They ask for the
  progress of that quest from outside, and the quest keeps constants public only for them.
- Two react to summons, which the script API does not know yet.
- `VarkaKetra` says everything twice, once for each tribe.

## What Changes

- `Dorian`, `Katenar` and `Servitors` are deleted. The quests 24, 65 and 230 do their work.
- `DivineBeast`, `SinEater`, `VarkaKetra`, `CastleTeleporter` and `Sirra` are rewritten under their names as `Script`. `SinEater` and
  `VarkaKetra` move into folders of their own before that.
- The script API gets `on.summon(..)`: a script hears when a summon appears, is clicked by its owner, is struck at and dies (design §2).
- `Speech` lets a summon speak and an NPC shout to its whole region, `Spawns` sends a summon away, and `ReflectionScope` tells how far an old
  script says a run is.

Players notice nothing. Chances, numbers, places, lines and times stay as they are.

## Impact

- **Code:** `chronicles/high-five/scripts` (`ai/others`, `ai/areas/FrozenLabyrinth/Sirra`, the quests 24, 65 and 230),
  `chronicles/high-five/server` (`script`, `chat/Speech`, `world/spawn/Spawns`, `reflection/ReflectionScope`, `entity/World`).
- **Data:** the four pages of Katenar move into the folder of quest 65.
- **API, database, other repositories:** none.

## Out of scope

- The other old scripts of `ai/others` and `ai/areas`: each group has a change of its own.
- Repairing what the old scripts do oddly: this change keeps it, a repair is a change of the game with an issue of its own.
- The battle in the Ice Queen's Castle, whose status Sirra asks for: it stays an old script.
- The four lines a Sin Eater says on the order of its owner (`OrderSummonHandler`): they are no part of the script.
