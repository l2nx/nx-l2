# Tasks

Group 1 comes first, as a commit of its own. Groups 2 to 7 are independent of each other; the two scripts of group 5 share `GraciaLoader`.
Group 8 comes last. Every script: the outcomes are read from the old class before it is replaced, `main` goes, and the script is broken once
on purpose: a test turns red for that reason (design §11).

## 1. Folders of their own

- [x] 1.1 `git mv` of `FantasyIsle/KrateisCube.java` to `FantasyIsle/KrateisCube/` and of `FantasyIsle/HandysBlockCheckerEvent.java` to
      `FantasyIsle/HandysBlockCheckerEvent/`, with nothing but the package line changed

## 2. Kratei's Cube

- [x] 2.1 `KrateiCube.countMonster`, with its cases in `KrateiCubeTest` (design §2, §3)
- [x] 2.2 `KrateisCube` on the script API, with a test of its own

## 3. Handy's Block Checker

- [x] 3.1 `BlockChecker.openArenas` and `register`: the refusals in their order, both teams at the minimum and one player below it, in
      `BlockCheckerTest` (design §4)
- [x] 3.2 `HandysBlockCheckerEvent` on the script API: each manager and its arena, nothing with the setting off

## 4. Shadai

- [x] 4.1 `Shadai` on the script API: day, night and a respawn (design §5); he leaves `HellboundLoader`

## 5. The gates of Gracia

- [x] 5.1 `SecretArea` on the script API: entry, return, refusal and the way out (design §6); it leaves `GraciaLoader`
- [x] 5.2 `EkimusMouth` on the script API: the mouths of each stage, the pages of both links (design §7); `EkimusMouthTest` plays it with
      `ScriptPlay`; it leaves `GraciaLoader`

## 6. Dragon Valley

- [x] 6.1 `Scenes.showAsSummoned`, with a test, and its line in the table "Old and new" of `docs/runbooks/script-conversion.md`
- [x] 6.2 `DragonValley` on the script API: ghosts and their explosion, assassins, herbs, the points of all 36 classes and the borders of
      the boost (design §8)

## 7. The Monastery of Silence

- [x] 7.1 `MonasteryOfSilence` on the script API: scarecrows, blows, armed visitors, the Divinity clan, every chance at its border (design
      §9)

## 8. On the merged tree, after groups 1 to 7

- [x] 8.1 The architecture tests of `chronicles/high-five/boot`: the seven scripts leave the frozen list of old scripts and the mouths of
      Ekimus that of changing state in `archunit-store`; `MOST_VIOLATIONS` goes down by as many lines, `STATIC_LOOKUPS` and
      `SINGLE_WRITER_TYPES` are set to the numbers found
- [x] 8.2 `docs/public/en/feature-map/minigame.md`: the new places of `KrateisCube` and `HandysBlockCheckerEvent`
- [x] 8.3 The server starts with the seven scripts (`boot:test`), and `InstanceTermsTest` is green
