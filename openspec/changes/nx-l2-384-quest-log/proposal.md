# The quest log for both protocols

## Why

- The list of quests, the mark of a quest and the counters of kills are packets of High Five that scripts and the quest state build by hand. A 557 client gets none of
  them and cannot ask for the list or give a quest up.

## What Changes

- The slice `quest` tells five events: the log, the mark of a quest, the kills, the client's guide of quests, and the question mark of the tutorial.
- Two commands, show the log and abandon a quest, with one decoder for each protocol. The rule of abandoning moves from the packet into `QuestLog`.

## Impact

- **Players:** a 557 client gets the log. For High Five every byte stays.
- **Code:** `QuestState`, the entry into the world and six scripts send no quest packets any more.

## Out of scope

- Steps that were skipped are still not shown to a High Five client (#493).
- The window in which a GM looks at the quests of another player.
- The clicks on the tutorial mark, and the quest system 557 has of its own.
