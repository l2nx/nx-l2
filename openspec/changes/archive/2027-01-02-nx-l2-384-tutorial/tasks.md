# Tasks

Groups 1 to 3 follow on one another; the tasks within group 1 and within group 3 are independent of each other, but for 3.5, which needs 3.1. Group 4 comes last.

Task 2.1 needs `TerritoryWars.territoryOf`, which comes with the change `nx-l2-384-territory-war-quests` (its 1.1), and 3.3 needs the whole of that change, since until then `TerritoryWarManager` calls `setOnEnterWorld`.

The outcomes are read from the old class before it is replaced, each registration is followed to the event of the server first, and the script is broken once on purpose: a test turns red for that reason (design §13).

## 1. What a script hears

- [x] 1.1 The facts `TutorialLinkFollowed` and `TutorialEventReported`, told beside the old call for now, with their cases in `FollowTutorialLinkHandlerTest` and a new `ReportTutorialEventHandlerTest` (design §2)
- [x] 1.2 The facts `PlayerSatDown` and `ItemPickedUp`, told beside the old events for now, and the service `SwingWatch`, with their cases in `SeatsTest` and `GroundItemTest` and a new `SwingWatchTest` (design §2)

## 2. The script

- [x] 2.1 `Q00255_Tutorial` on the script API, with the tables `Village`, `Beginner` and `LevelHint` beside it and a test of its own; `QuestMasterHandler` goes with its last entry (design §3 to §8)
- [x] 2.2 `NewbieGuide` asks its own value for the first click and tells the tutorial by `leaveToTheGuide`; its test no longer knows the quest (design §9)
- [x] 2.3 `PlayerHooks.levelChanged` hands over the level that was reached, so two levels in one pass bring the hint and the letter of each (design §2, §7); who has been to the helper stays at that step from the first talk on (design §3)

## 3. What goes with it

- [x] 3.1 The old way of a click in the tutorial window and of a report goes: `Tutorials`, `UntypedLinks.followTutorial` and its body in `LinkCommandRoute` (design §11)
- [x] 3.2 The old events of a rest and of a pickup: two values of `EventType`, `OnPlayerSit`, `OnPlayerItemPickup` (design §11)
- [x] 3.3 `QuestLog` and `QuestWindow` no longer ask for 255, and the methods of the old `Quest` and `QuestState` that only the tutorial called go (design §11)
- [x] 3.4 The 16 pages nobody can open go (design §11)
- [x] 3.5 After 3.1: the bypass handlers `ScriptLink` and `TutorialClose`, which nothing reaches any more, and `Player.closeTutorialHtml` go (design §11)

## 4. On the merged tree, after groups 1 to 3

- [x] 4.1 A new scene `FirstStepsOfANewcomer` on the started server: a new character enters, has the first page after 5 seconds, walks to the Newbie Helper and talks to him, is wounded by a Gremlin, slays it with a real cast, sits down and picks the Blue Gemstone up from the ground; leaves with the recommendation and enters again, where the mark of the map
      waits; hands it to the master and has the shots. Each hint comes once, and the log of quests stays empty
- [x] 4.2 The architecture tests of `chronicles/high-five/boot`: `Q00255_Tutorial` leaves the frozen list of `NO_NEW_SCRIPT_OF_THE_OLD_API` in `archunit-store`; `MOST_VIOLATIONS` goes down by as many lines as go; `STATIC_LOOKUPS`, `SINGLE_WRITER_TYPES` and the limits of `Player` in `EntityFacadeSizeTest` are set to the numbers found. The two tables of the script name their conditions by an interface of their own, since `STATE_REFERS_BY_HANDLE` takes a `Predicate<Player>` in a record for a reference to a player
- [x] 4.3 The server starts with the script, and with `l2nx.tutorial.skipped` too (`boot:test`); the scenario of `tools/load` that clicks through the first two pages stays green.
- [x] 4.7 With the real client of High Five a new character plays the lessons once up to the helper: the pages, the marks, the reports of a move and of a turned view, with no quest 255 in its list (design §10). Played on 2027-01-02 as Human, Elf, Dark Elf and Kamael; the turned view was not reported, since the tool that drives the client cannot drag the view
- [x] 4.4 `docs/runbooks/script-conversion.md`: no `QuestMasterHandler` in step 4; in the table "Old and new" the facts of design §2 and `SwingWatch`, and a link of the tutorial window is heard by `on.happened(TutorialLinkFollowed.class, ..)`. The comments of `ScriptEngine` and `ScriptCatalog` and spec 001 name another script as the example
- [x] 4.5 Spec 015 D9, the services of the module `script`: `SwingWatch`. Spec 012 §3.4 and spec 014: a click in the tutorial window goes to the scripts as a fact
- [x] 4.6 `docs/public/en/feature-map/quest.md`, "Tutorial": the script hears facts, `TutorialClose` is gone. The glossary in both languages, `tutorial`: quest 255 of the client by name alone, in the log of nobody
- [x] 4.7 `nx-l2-982-scenes-into-tests`, design, what it names of `QuestLogTest`: `abandon_shouldKeepTheTutorial` is gone
