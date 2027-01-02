# The tutorial on the script API

## Why

`Q00255_Tutorial` is the last script that extends the old `Quest` class and belongs to no other open change (l2nx/nx-l2#384). What it does is hard to see:

- It is one class of 2,934 lines. Seven villages with a helper and a master each are written out as fourteen methods for the talks and seven for the payments, and a `switch` over the class stands in a dozen places. They differ in pages, places and a few numbers.
- How far a newcomer is stands in two numbers: one goes from -5 to 5, the other mixes a step with the bits of what the client is asked to report.
- It hangs up to four listeners by hand on each new player, and the server tells it of the clicks in the tutorial window by texts (`TL:`, `TC:`, `QM:`, `CE:`), which it takes apart again.
- It is no quest: nobody takes it, it has no step, it never ends. `QuestLog` and `QuestWindow` have to treat it apart by its number.
- It keeps notes of its own about the territory war that nobody reads.

## What Changes

- `Q00255_Tutorial` is rewritten under its name as a `Script`, with three tables beside it: the villages, the eleven classes a character begins with, and the hints by level (design §3 to §8).
- The tutorial is no quest any more: how far a player is stands in three values of the character (design §3).
- The server tells four facts a script can hear: a click in the tutorial window, what the client reports, a player who sits down, an item picked up. Two events of the old engine go for it. The swings at a newcomer it hears through a small service, only while it waits for them (design §2, §11).
- A script that hears of a change of the level is told which level it has brought (design §2).
- `NewbieGuide` no longer reads the state of the tutorial (design §9).
- What only the tutorial used goes, with 16 pages nobody can open (design §11).

Chances, numbers, places, lines and times stay as they are. What a player can notice all the same is listed in design §10.

## Impact

- **Code:** `chronicles/high-five/scripts` (`quests/Q00255_Tutorial`, `quests/QuestMasterHandler`, `ai/others/NewbieGuide`, two bypass handlers), `chronicles/high-five/server` (`html`, `quest`, `script`, `movement`, `loot`, `handler`, `mechanics/events`, the old `Quest` and
  `QuestState`, `Player`).
- **Data:** 16 of the 214 pages go. No spawn, item or skill changes.
- **Stored values:** the progress gets a new place and the old one is not read: a character below level 6 begins the tutorial anew (design §3). Nobody plays on this version yet.
- **API, database schema, settings, client protocol, other repositories:** none.

## Out of scope

- The quests of the territory war: the change `nx-l2-384-territory-war-quests` converts them. This change builds on its `TerritoryWars.territoryOf`.
- The rest of the old script engine: design §12 says what of it is left and who uses it.
- The marks of `ClassMaster` and of the quests 334, 336, 384 and 386: they use the same mark of the client and are not touched.
- Any change of what the tutorial teaches or pays.
