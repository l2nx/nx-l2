# Tasks

Group 1 comes first: 3.3 needs 1.1 and 1.2, 2.4 and 4.1 need 1.3. The groups 2 to 4 are independent of each other; 3.3 comes after 3.1 and 3.2, since with the last of the three the old half of `LongTimeEvent` goes.
Group 5 follows on group 3, one task after the other on the same file. Group 6 comes last.

Every converted script: the outcomes are read from the old class before it is replaced, each registration is followed to the event of the server first, `main` goes, and the script is broken once on purpose: a test
turns red for that reason (design §13).

## 1. The common code

- [x] 1.1 An event tells when it begins and has a life: `EventRegistration.begun` and `life`, told by `LongTimeEvent`; `RunningEvent` of the tests knows both (design §2)
- [x] 1.2 `Items.giveEnchanted` and `Messages.showToEverybody`, with the cases in `ItemsTest`; `Bag` of the test fixtures remembers the enchant level (design §2)
- [x] 1.3 `NpcHooks.allPages`, `Click.openFor` and `PageClick.openFor`, with their cases in `ScriptPagesTest` and `ScriptLinksTest` (design §2)

## 2. Service NPCs

- [x] 2.1 `MercenaryCaptain` on the script API; its test asks it by clicks, links and time (design §3)
- [x] 2.2 `TerritoryWars.rewardOf`, `Quests.complete`, and `TerritoryManagers` on the script API with a test of its own (design §4)
- [x] 2.3 `Minigame` on the script API; its test asks it by clicks, links, skills and time (design §5)
- [x] 2.4 `NewbieGuide` on the script API with `GuidePlaces` beside it; its test asks it by clicks and links; `finishErrand` and `takesTheFirstShots` keep their form, so no quest changes (design §6)

## 3. Events with dates

- [x] 3.1 `LoveYourGatekeeper` on the script API (design §7)
- [x] 3.2 `WatermelonNinja` on the script API (design §8)
- [x] 3.3 `SavingSanta` on the script API, its three offers in one page; what only the old events used leaves `LongTimeEvent` and `AccountValues` (design §9)

## 4. The wedding

- [x] 4.1 `Weddings` in the slice `couple`, and `Wedding` on the script API; its test asks it by links (design §10)

## 5. By the pages, each in a commit of its own (design §11)

- [x] 5.1 `WatermelonNinja`: a fully grown watermelon stays for a minute and 30 seconds (l2nx/nx-l2#887)
- [x] 5.2 `SavingSanta`: the list of weapons opens for who has a ticket, and the page about the ticket for who has none (l2nx/nx-l2#887)
- [x] 5.3 `SavingSanta`: the better ticket brings a weapon and no wrong message (l2nx/nx-l2#887)
- [x] 5.4 `SavingSanta`: Thomas D. Turkey plays, who wins four times in a row rescues Santa, and Santa brings his gifts; needs `Fighters` (design §11)
- [x] 5.5 `SavingSanta`, from the review: a visit of Santa is a piece of mass work also when it begins with the answer of the store, and a store that has not answered is asked again (design §11)
- [x] 5.6 `SavingSanta`, from the review: the wins in a row belong to one visit of Thomas (design §11)
- [x] 5.7 `PlayerAI`, from the scene: a skill on oneself leaves the selected target alone, so the skills of Santa's hat can be cast (design §11)

## 6. On the merged tree, after groups 1 to 5

- [x] 6.1 The scene `GiftsOfTheNewbieGuide` in `ScriptScenes` asks the guide by links; outcomes unchanged
- [x] 6.2 Three new scenes on the started server (design §13): the welcome of a newcomer and the payment of an errand; the furnaces of both rooms of the Monastery of Silence, lit with the torch in the order they were shown;
      Santa from the hat of his helper over four wins against Thomas to his visit
- [x] 6.3 The architecture tests of `chronicles/high-five/boot`: the converted scripts leave the frozen lists in `archunit-store`; `MOST_VIOLATIONS` goes down by as many lines; `STATIC_LOOKUPS` and
      `SINGLE_WRITER_TYPES` are set to the numbers found
- [x] 6.4 The lists by name: `LoveYourGatekeeper`, `MercenaryCaptain`, `Minigame` and `TerritoryManagers` leave `TAKE_AND_GIVE_BY_THEMSELVES` in `ScriptRules`, `SavingSanta` stays there, and `GIVES` learns
      `giveEnchanted`; in `PlayerWalkArchitectureTest` `SavingSanta` goes
- [x] 6.5 The server starts with the converted scripts (`ScriptScenes` and the architecture tests of `boot:test`)
- [x] 6.6 `docs/runbooks/script-conversion.md`, the table "Old and new": the new methods of design §2; `docs/public/en/feature-map/event.md` no longer says that the script of an event extends `LongTimeEvent`
- [x] 6.7 The full check and the live run
