# Design: wars between clans

1. **A clan keeps the wars it has declared,** one row for each, and knows from the others who has declared one against it. A declaration changes one clan, so nothing is linked there. The end changes both when both had declared it, so it is one linked move.
2. **Ending a war is one command,** and surrendering is the same with another message to who asks.
3. **What a war changes for others is the relation of each member to each enemy.** Only the two clans see it, so only their members are told, each in its turn (`RelationUpdates.changedFor`): a crowd around them has nothing to learn. The clan itself is told once, as a change like any other. Rejected: the whole window,
   which has nothing about a war but the mark that there is one.

| Commands                | View events               |
| ----------------------- | ------------------------- |
| `DeclareWar`, `EndWar`  | `ClanChanged`, messages   |
| `ShowWars`              | `WarsShown`               |

## What is standard

Components, commands and view events of spec 003, linked saves of its persistence chapter.

## Threat model

A player with a changed client who sends any packet at any time. They want to put their clan into a war, or out of one, without the right, or to flood two clans. Out of scope: an officer who misuses a right their leader gave them.

## Open questions

None.
