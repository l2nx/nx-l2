# Tasks

The groups 1, 2 and 3 are independent of each other. Group 4 needs the groups 2 and 3, group 5 needs group 1. Group 6 comes last. Every
converted script: the outcomes are read from the old class before it is replaced, `main` goes, and the script is broken once on purpose: a
test turns red for that reason (design §8).

## 1. A folder of its own

- [ ] 1.1 `git mv` of `FantasyIsle/TalentShow.java` to `FantasyIsle/TalentShow/`, with nothing but the package line changed, as a commit of its
      own

## 2. The older farm goes

- [ ] 2.1 `git rm` of `BeastFarm/FeedableBeasts.java`; its name leaves `docs/public/en/feature-map/pet.md`, which `FeatureMapPathsTest` checks
      (design §3)
- [ ] 2.2 `TamedBeast` loses what only that script used: a constructor, `onReceiveFood`, the count of its minutes, the blessings and healing of
      its own accord (design §3)
- [ ] 2.3 The Old Golden Spice leaves the three buy lists of Quigby, with a test that no shipped buy list sells an old spice (design §3)
- [ ] 2.4 `TamedBeastTest`: a tamed beast that has died is deleted without a failure, and its check of the food stops with it. Task 2.2
      repaired `deleteMe` on its way and left it without a test

## 3. A beast is tamed

- [ ] 3.1 `TamedBeasts.tame` and the fact `BeastTamed` in the slice `pet`, with `TamedBeastsTest` (design §4)
- [ ] 3.2 The quests 20 and 655 listen to `BeastTamed`; their tests tell the fact instead of calling the quest. The two static methods the old
      scripts call stay until 4.3

## 4. The beast farm

- [ ] 4.1 `Scenes.select`, with its case in `ScenesTest` (design §2)
- [ ] 4.2 `BeastFarm` on the script API, with a test of its own: every beast with every spice, every chance at its border (design §5)
- [ ] 4.3 `Q00020_BringUpWithLove.checkJewelOfInnocence` and `Q00655_AGrandPlanForTamingWildBeasts.checkCrystalofPurity` go: nobody calls them

## 5. The talent show

- [ ] 5.1 `TalentShow` on the script API, with a test of its own that plays the whole show twice (design §6)

## 6. On the merged tree, after groups 1 to 5

- [ ] 6.1 The architecture tests of `chronicles/high-five/boot`: the three scripts leave the frozen list of old scripts and those of changing
      state in `archunit-store`; `MOST_VIOLATIONS` goes down by as many lines, `STATIC_LOOKUPS` and `SINGLE_WRITER_TYPES` are set to the
      numbers found
- [ ] 6.2 What reaches beyond `TamedBeast`: its flag `freyaBeast` with the question in `Hostility`, the constructor without an owner, and the
      attacker in `onOwnerGotAttacked` go, with their callers `Player`, `TamedBeasts` and `PlayerScenes` (design §3)
- [ ] 6.3 The table "Old and new" of `docs/runbooks/script-conversion.md`: `player.setTarget(npc)` is `scenes.select(player, npc)`
- [ ] 6.4 The server starts with the two scripts and without the third (`boot:test`)
