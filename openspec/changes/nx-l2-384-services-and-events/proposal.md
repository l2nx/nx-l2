# The service NPCs, three events and the wedding on the script API

## Why

Eight more scripts still extend the old `Quest` classes (l2nx/nx-l2#384). What they are is hard to see:

- `NewbieGuide` is one class of 2,370 lines. More than half of them are six `switch` blocks that hold nothing but places on the map, and what the guide has to pay stands as digits of one number.
- `Minigame` keeps its two rooms in a field, and the skill listener of a room hangs on the player.
- `SavingSanta` builds four pages out of strings. It walks over all players every two minutes, and the game it is about can never be won: the handler that decides a round is never called.
- `LoveYourGatekeeper`, `SavingSanta` and `WatermelonNinja` are the last three classes that extend the old class of events.

Three points of l2nx/nx-l2#887 are open: two about Santa's weapons, one about the watermelons.

## What Changes

- `MercenaryCaptain`, `TerritoryManagers`, `Minigame` and `NewbieGuide` are rewritten under their names as `Script` (design §3 to §6).
- So are the events `LoveYourGatekeeper`, `WatermelonNinja` and `SavingSanta` (design §7 to §9), and `Wedding` (design §10).
- The common code gets a few small methods, each for the script that needs it (design §2).
- Repairs follow, each in a commit of its own (design §11):
  - Santa's helper shows the weapons to who has a ticket, and a better ticket brings no wrong message any more;
  - a fully grown watermelon stays for a minute and 30 seconds;
  - Santa can be rescued: Thomas D. Turkey plays his game of scissors, rock and paper, and the skills of Santa's hat, which the server refused, can be cast.

Chances, numbers, places, lines and times stay as they are, but for these repairs. What else a player can notice is listed in design §12.

## Impact

- **Code:** `chronicles/high-five/scripts` (`ai/others`, `events`, `custom`), `chronicles/high-five/server` (`event`, `script`, `item`, `quest`, `territory`, `couple`, `character`, `world/combat`, `ai`, `cache`,
  `taskmanagers`, `LongTimeEvent`).
- **Data:** one page of Santa's helper comes, one that never opens goes. No spawn, item or skill changes.
- **Stored values:** the errands of a newcomer get a new name. What is stored under the old one is not read: a character below level 18 in the middle of an errand loses what is not paid yet, and some of it
  cannot be made up for (design §6). Nobody plays on this version yet. The gifts that come once in a life keep their names and come once.
- **API, database schema, settings, other repositories:** none.

## Out of scope

- `Q00255_Tutorial`, the quest the guide looks at: it stays on the old API, and the guide reads and sets its step as today.
- The quests that report an errand to the guide: they go on calling `NewbieGuide.finishErrand` and `takesTheFirstShots`.
- The territory war itself (`TerritoryWarManager`, `TerritoryWarSuperClass`).
- The games for many players in `custom/events` (Team vs Team, Capture the Flag and the like).
- `BankingAutoConvert`, `DelevelManager`, `NoblessMaster`, `FactionSystem` and `PvpFlaggingStopTask`: the open change `nx-l2-17-extra-functions-go` is about them.
