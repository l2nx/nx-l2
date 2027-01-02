# Tasks

Starts when `ReflectionScope.spawnGroupInTurn` is on the branch.

Group 1 comes first: the groups 2, 6 and 7 use its methods, the groups 2 to 5 its `DungeonStage`. Some groups share a file and never run at the same time: 2 and 5 `WayOutOfARunTest`, 4 and 6 `ReadyForTheNextTest`, 6 and 7 `GraciaLoader`.
Group 8 comes last.

`HellboundLoader` is shared with the conversion of `TullyWorkshop`, a change of its own: whichever of the two comes second finds its line the last one and deletes the loader, with its path in
`docs/public/en/feature-map/region.md`. The same change takes cases out of `ReadyForTheNextTest`: never at the same time as the groups 4 and 6.

Every converted script: the outcomes are read from the old class before it is replaced, and the script is broken once on purpose: a test turns red for that reason (design §10).

## 1. The common code

- [x] 1.1 `ReflectionScope.timeLeft` and `eject`, `Scenes.changeTitle`, `Neighbours.nearest`, each with its case (design §2)
- [x] 1.2 `DungeonStage` knows when a run ends and brings a group in turn (design §10)

## 2. The Chambers of Delusion

- [x] 2.1 `ChambersOfDelusion` on the script API in place of `Chamber` and its six subclasses, with a test of its own; the two cases of the chambers leave `WayOutOfARunTest` (design §3)
- [x] 2.2 The 44 pages of the guardians and the managers name the one script, and nothing else in them changes (design §3)
- [x] 2.3 The monsters of the templates 127 to 132 are a group of their own, with a test over the shipped files. After 2.1, which asks for that group: before it a chamber would stand empty (design §3)

## 3. Pailaka, Devil's Legacy

- [x] 3.1 The groups of the template 44, with a test over the shipped file; every place is compared with the old file and the old class before it goes (design §4)
- [x] 3.2 `PailakaDevilsLegacy` on the script API; its test asks it by links, blows, kills, zones and time (design §4)

## 4. The Sanctum of the Lords of Dawn

- [x] 4.1 `SSQSanctumOfTheLordsOfDawn` on the script API; its test asks it by talks, approaches and time; its case leaves `ReadyForTheNextTest` (design §5)

## 5. The town of the natives

- [x] 5.1 `UrbanArea` on the script API, Amaskari stands in the template 2, the guards are a group with her there, with a test over the shipped file; its test asks it by talks, links, blows and time; its line leaves `HellboundLoader`, `EntryOfAPartyTest` and `WayOutOfARunTest` go (design §6)

## 6. The Maguens

- [x] 6.1 `Maguen` moves into `AI/Maguen`: `git mv` and the package line, the imports of `GraciaLoader` and `Nemo`, a commit of its own
- [x] 6.2 `Maguen` on the script API with Nemo in it, and a test of its own; the seven pages move by `git mv` and name it; `Nemo` goes, both leave `GraciaLoader`, the case of Nemo leaves `ReadyForTheNextTest` (design §7)

## 7. The guards of the air harbour

- [x] 7.1 `ZealotOfShilen` on the script API, with a test of its own; `GraciaLoader` and its path in `docs/public/en/feature-map/region.md` go (design §8)

## 8. On the merged tree, after groups 1 to 7

- [x] 8.1 The scenes `RunsOfTheChambersOfDelusion` and `GuardsOfTheDawn` in `ReflectionScenes` enter by a talk and ask by links: the hero of the sanctum gets quest 195 at step 3, the card and the shape; outcomes unchanged. After each entry they let time pass until everybody stands there (design §10)
- [x] 8.2 A scene that opens the Devil's Isle once: all 180 stand there, and Lematan goes from the ground to his ship and dies there. One that opens the town once: Amaskari and her prisoners are there. In both, and at an entry into the
      Tower and into the sanctum, no pass of the world loop is longer than its budget
- [x] 8.3 The architecture tests of `chronicles/high-five/boot`: the thirteen old classes leave the frozen lists in `archunit-store`, `Chamber` leaves `TAKE_AND_GIVE_BY_THEMSELVES`; `MOST_VIOLATIONS` goes down by as many lines as go, `STATIC_LOOKUPS` and
      `SINGLE_WRITER_TYPES` are set to the numbers found
- [x] 8.4 `docs/runbooks/script-conversion.md`, the table "Old and new": `getInstanceEndTime` is `dungeon.timeLeft(..)`, `Instance.eject` is `dungeon.eject(..)`, `npc.setTitle` is `scenes.changeTitle(..)`, `World.getNearestVisibleObject` is
      `neighbours.nearest(..)`
- [x] 8.5 The server starts with the six scripts and without `GraciaLoader` (`boot:test`)
