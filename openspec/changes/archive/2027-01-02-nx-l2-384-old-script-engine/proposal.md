# The old script engine goes

## Why

- With the tutorial every script is written for the script API. The engine they came from is still there: 41 classes with 6,495 lines, `Quest` alone with 3,441.
- No script is started, told or timed by it any more. It stands for the quests all the same: each quest of the script API has an empty `Quest` of the old kind behind it, and its progress lies in the old `QuestState`.
- So a reader finds two ways to write a script, two places that load scripts, two kinds of timers and two routes for a click, and has to find out that one of each is dead.

## What Changes

- The base class of the scripts, its timers, its listeners by annotation, the loading in stages and the route of a click to an old script are deleted (design §2).
- What was a quest and not an engine moves into the slice `quest` as three small classes: `Quest` (number, name, title, items), `QuestState` (how far one player is) and `QuestStage` (design §3).
- The dated events of the calendar keep their class, as `WorldEvent` in the slice `event`, no longer a script (design §5).
- The dimensional rift tells that a player has come in or gone out, and its quest begins and ends itself (design §6).
- Events of the server that nobody listens to go, and so do the ranks among listeners that only the old scripts could use (design §8).
- The recording of the quests holds the quest log of the client too, before anything else changes: it is the proof of this change (design §10, §12).
- The runbook about rewriting a script becomes one about changing a script, with the same recording as its proof (design §10).

A player notices nothing. What a game master and the owner of a server can notice is in design §9.

## Impact

- **Code:** `chronicles/high-five/server` (`mechanics`, `quest`, `script`, `scripting`, `event`, `message`, `managers`, `handler`), `chronicles/high-five/scripts` (12 scripts, two admin commands), `engine/core` (one pair of methods of the loop).
- **Tests:** about 140 files, the scenes of the started server among them, stop naming classes of the old engine.
- **Settings:** `l2nx.development.log-quests` and `log-scripts` go.
- **Database, client protocol, link between the servers, datapack, HTTP API, other repositories:** none. The rows of `character_quests` keep their form.

## Out of scope

- `mechanics.events` as the bus by which the server tells the scripts what happens: the script API is built on it, and it stays.
- The handlers of effects, items and commands, which are still started by `MasterHandler` and `EffectMasterHandler`.
- Bugs of quests and of the two admin commands: a slip that is found here is kept and gets an issue of its own.
