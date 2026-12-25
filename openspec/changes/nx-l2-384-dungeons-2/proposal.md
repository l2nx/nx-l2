# Eleven more dungeons on the script API

## Why

Eleven dungeon scripts still extend the old `Quest` classes (l2nx/nx-l2#384): the prison under a castle, the cavern of Zaken, both gardens of
Nornil, two dungeons of the Pailaka and five of the Seven Signs quests. What they are is hard to see:

- The nine castles are two maps filled line by line, and two thirds of the second one are never read.
- The cavern of Zaken is 36 places and a table of 15 rooms with seven bare numbers each, though its three floors are the same.
- Nornil's Garden keeps its progress in the stored state of a quest that does not exist, and overrules three values of its own template.
- The film before the fight with Latana is a chain of 30 timers, spread over a `switch` of 300 lines.
- The dungeons of the Seven Signs are a list of links that all do the same: they take the player and Elcadia to a place.

## What Changes

- All eleven are rewritten under their names as `Script`, one after the other, each with a test of its own.
- They enter through the common entry of a reflection, which the converted dungeons use already.
- The common code gets seven small abilities: each member of a group may arrive at a place of its own, a hidden door, an NPC that hides, shows
  itself or takes its fighting pose, a whisper that names somebody, and the answer of one fortress (design §2).
- In four dungeons of the Seven Signs the first click on an NPC, which the old scripts never answer, opens its page (l2nx/nx-l2#921, design §3).
- What stands in a dungeon from the beginning goes into its template where a script placed it: Nornil's Garden and the Necropolis.

Who may enter, what stands where, chances, times, lines and prizes stay as they are. What a player can notice is listed in design §14.

## Impact

- **Code:** `chronicles/high-five/scripts` (eleven scripts under `instances`), `chronicles/high-five/server` (`reflection`, `script/Scenes`,
  `chat/Speech`, `siege/FortContracts`).
- **Data:** two instance templates (Nornil's Garden, the Necropolis) and one mark in the data of Latana. No new file format.
- **API, database, other repositories:** none.

## Out of scope

- The other old dungeons: each group has a change of its own.
- The quests that lead into these dungeons: they are on the script API already and stay as they are.
- Repairing what else the old scripts do oddly: this change keeps it, a repair is a change of the game with an issue of its own.
