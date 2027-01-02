# Tasks

Group 1 comes first; its tasks are independent of each other. Group 2 needs all of group 1 and is one piece of work, group 3 needs group 2. Group 4 comes last.

`TerritoryWars` and `Quests` are shared with the conversion of the service NPCs (`TerritoryManagers`), a change of its own: 1.1 and 1.2 never run at the same time as that task, and whoever comes second adds to what is there, also in `TerritoryWarsTest`.

The outcomes are read from the old classes before they are replaced, each registration is followed to the event of the server first, and the script is broken once on purpose: a test turns red for that reason (design §10).

## 1. The common code

- [x] 1.1 `TerritoryWars` answers what the script asks; the facts `TerritoryWarBegan` and `TerritoryWarEnded`, told beside the old call for now; the experience for all fighters goes in turns. With the cases in `TerritoryWarManagerTest` and a new `TerritoryWarsTest` (design §2)
- [x] 1.2 `Quests.defineForTheLog`, `Quests.byName`, `QuestProgress.startUnasked` and `startForNow`, with their cases in `QuestProgressTest` (design §2)

## 2. The script

- [x] 2.1 `TerritoryWarQuests` in place of `TerritoryWarSuperClass`, its loader and the nineteen quests, with a test of its own that takes over the cases of `TerritoryWarSuperClassTest`, which goes. `CreatureDied` becomes a `WorldFact` (design §2 to §7)
- [x] 2.2 `WarQuestStepsTest` asks the new script by deaths and kills; its cases and numbers stay (design §5, §6)
- [x] 2.3 `TerritoryWarManager` no longer looks for a script and loses `giveTWPoint` with its numbers and `giveTWQuestPoint`, a ward and a minute give their point by `givePoint`; `WorldLoader` takes up the wars (design §2)

## 3. What goes with it

- [x] 3.1 The list of quests that ask of the death of a player goes: from `Playable`, `QuestLog`, `QuestStates`, `QuestState` and the old `Quest` (design §12)

## 4. On the merged tree, after groups 1 to 3

- [x] 4.1 The architecture tests of `chronicles/high-five/boot`: the twenty old classes leave the frozen lists in `archunit-store`; `MOST_VIOLATIONS` goes down by as many lines; `STATIC_LOOKUPS` and `SINGLE_WRITER_TYPES` are set to the numbers
      found; `TerritoryWarSuperClass` leaves `PlayerWalkArchitectureTest`
- [x] 4.2 The scene `WarOfTheTerritories` in `SiegeScenes`, which `nx-l2-982-scenes-into-tests` (5.9) plans as well: two castles have an owner and a planned war begins at its hour; both lords have the quest of their territory; one slays the other, a real death, and the quest of its class counts one; the war
      ends and the quests with it. No pass of the world loop is longer than its budget
- [x] 4.3 The server starts with the script (`boot:test`, the scenes)
- [x] 4.4 `docs/runbooks/script-conversion.md`, the table "Old and new": the new methods and facts of design §2; `onDeath` of a quest that asked by `QuestLog.askOfDeath` is
      `on.happened(CreatureDied.class, ..)`
- [x] 4.5 `docs/public/en/feature-map/siege.md`, "Territory War": the quests are 717 to 725 and 729 to 738, and the paths of `TerritoryWarQuests` and `TerritoryWars` stand in its list
- [x] 4.6 `nx-l2-982-scenes-into-tests`, design §6 and the table of its task 8.17, and its task 5.5: what they name of `TerritoryWarSuperClass`, its test and `Q00729` is named by `TerritoryWarQuests` and `TerritoryWarQuestsTest`

## 5. The rules of the war, each with a test (design §9)

- [x] 5.1 A catapult and a Supplies Safe are hurt by who fights for another territory, in a war: `TerritoryStructure`, `TerritoryWarManager.isEnemyField`
- [x] 5.2 The experience of a war goes to who may fight in it
- [x] 5.3 Everybody who takes part is told and rewarded once
- [x] 5.4 A death counts by the rules for any other victory in PvP: `TerritoryWars.isVictory`
- [x] 5.5 The quests that end with the war are ended by their script alone (`QuestOfTheLog`); a hunt can be given up, and the next enemy of its class resumes it with its numbers (`Quests.defineAbandonable`)
- [x] 5.6 A death counts when an enemy of the fallen one has struck, who is not of its party
- [x] 5.7 A mercenary needs a catapult of another territory
- [x] 5.8 A blow told after the end of a war begins no quest; a catapult counts by the time of its fall, and after the end its gates stay shut
- [x] 5.9 A lethal strike asks the rule of its target: `Lethal`
- [x] 5.10 A game master is told when a target refuses `//kill`
- [x] 5.11 The structures of the territories open no page and take the multipliers of a monster

## 6. Before it goes out

- [ ] 6.1 The full check, and the date of the next war in the log of the started server
- [ ] 6.2 A live run: a war at its hour, its quests in the log of the client, its end
