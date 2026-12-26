# Tasks

Group 2 needs group 1, since both change `QuestMasterHandler` and the test of 2.3 plays the quests of both. Group 3 is independent. Group 4 comes
last. Every converted script: the outcomes are read from the old class before it is replaced, and the script is broken once on purpose: a test
turns red for that reason (design §6).

## 1. The two certificates

- [ ] 1.1 `QuestProgress.fail` is called `finishQuietly`, and `Q00457_LostAndFound` calls it so (design §2)
- [ ] 1.2 The quests 147 and 148 on the script API, each with a test of its own; both leave `QuestMasterHandler` (design §3)

## 2. Steps for Honor

- [ ] 2.1 `TerritoryWars` in the slice `territory` (design §2)
- [ ] 2.2 Quest 176 on the script API, with a test of its own; it leaves `QuestMasterHandler` (design §4)
- [ ] 2.3 `WarQuestStepsTest`: the unchanged `TerritoryWarSuperClass` moves the steps of all three (design §6)

## 3. The pomanders

- [ ] 3.1 `HolyPomanders` in the slice `subclass` with its test; `Subclasses.replace` calls it in place of the event
      `OnPlayerProfessionCancel`; `SkillTransfer` goes in the same commit (design §5)
- [ ] 3.2 `PlayerLoadTest`: the replacing of a subclass asks `HolyPomanders` in place of the event `OnPlayerProfessionCancel`
- [ ] 3.3 The page `skill.md` of the feature map names `HolyPomanders`, `FeatureMapPathsTest` checks it

## 4. On the merged tree, after groups 1 to 3

- [ ] 4.1 The architecture tests of `chronicles/high-five/boot`: the four scripts leave the frozen list of old scripts and any other of
      `archunit-store` they stand in; `MOST_VIOLATIONS` goes down by as many lines, `STATIC_LOOKUPS` and `SINGLE_WRITER_TYPES` are set to the
      numbers found
- [ ] 4.2 The event `OnPlayerProfessionCancel` goes with its `EventType`, and so do `setPlayerProfessionChangeId` and
      `setPlayerProfessionCancelId` of the old `Quest` (design §5)
- [ ] 4.3 `CombatScenes.HolyPomanders`: `logIn` calls `entered` of the bean `HolyPomanders` instead of telling `OnPlayerLogin`;
      the healer gets a client first, since a character without one is not checked
- [ ] 4.4 The quests 147, 148 and 176 recorded before their conversion and with the same cases on this tree
      (`"-Pquest.names=(Q00147|Q00148|Q00176)_.*"`); each difference has its line: was, is, reason
- [ ] 4.5 `fail()` is `finishQuietly()` in the table "Old and new" of `docs/runbooks/script-conversion.md`, whose row also names a quest that is
      done without the sound (`exitQuest(false)`), and in D15 of `docs/specs/015-script-api.md`
- [ ] 4.6 The server starts with the three quests and without `SkillTransfer`, and the scene of the pomanders passes (`boot:test`)
