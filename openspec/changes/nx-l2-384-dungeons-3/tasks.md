# Tasks

Groups 1, 2 and 3 are independent of each other. Groups 4 to 8 follow one another in this order, since each takes a part out of the same old class;
the caverns can be played after each of them (design §3). 4.1 needs nothing, the rest of group 4 needs 1.1 and group 2, groups 6 and 7 also need 1.2.
Group 9 needs 1.1 and nothing of the caverns. Group 10 comes last. Every converted part: the outcomes are read from the old class before it is
replaced, and the script is broken once on purpose: a test turns red for that reason (design §13).

## 1. The common code

- [ ] 1.1 `Pack`, `Spawns.layTrap` with `Quest.addTrap` on it, and `NpcHooks.disarmed`, each with its test (design §2)
- [ ] 1.2 `Drops.nearest` and `takeAway`, `Scenes.loseTarget`, `Flights.throwUp` with the effect `ThrowUp` on it, `ReflectionScope.age`, each with its
      test (design §2)

## 2. The template of the caverns

- [ ] 2.1 The groups of the template 10, with a test over the shipped file that holds every number of the old arrays (design §4)

## 3. The Water Dragon Scale

- [ ] 3.1 The NPC 18485 drops one Water Dragon Scale, with a test over the shipped file (design §10, l2nx/nx-l2#938)

## 4. The steam corridor

- [ ] 4.1 `Caverns`: who may go on, and what the end of a way gives, with a test of its own (design §3)
- [ ] 4.2 `SteamCorridor`, from Provo's death to Kechi's, with a test of its own (design §8); the three pages of the oracles move into the folder of the
      script and name it
- [ ] 4.3 The part leaves the old class, whose `TEMPLATE_ID` is no longer private; its case leaves `RunsSideBySideTest`

## 5. The Emerald Square

- [ ] 5.1 `EmeraldSquare`, from Lohan's death to Darnel's, with a test of its own; the part leaves the old class (design §7)

## 6. The Coral Garden

- [ ] 6.1 `JointUse`, with a test of its own (design §3)
- [ ] 6.2 `CoralGarden`, with a test of its own; the page of the guide inside names it; the part leaves the old class, which asks from now on that the guide is
      still there (design §3, §6)

## 7. Baylor

- [ ] 7.1 `BaylorsLair`, with a test of its own; the pages of the guides 32279 and 32280 name it; the part and `RaidersOfBaylorTest` go (design §8)

## 8. The entrance

- [ ] 8.1 `CrystalCaverns` on the script API, with a test of its own: the entry, the guide inside and outside, the halls before the gatekeepers; the page
      of the guide outside moves into the folder of the script (design §5)

## 9. The Dark Cloud Mansion

- [ ] 9.1 The groups of the template 9, with a test over the shipped file that holds every number of the old class (design §4)
- [ ] 9.2 `DarkCloudMansion` on the script API, with a test of its own; the page of the Symbol of Truth moves into its folder; the case of the mansion leaves
      `FightsToTheEndTest` (design §9)

## 10. On the merged tree, after groups 1 to 9

- [ ] 10.1 The scenes of both dungeons in `ReflectionScenes` ask the scripts through their links; outcomes unchanged. A scene saves a kindred of Fafurion
      and finds a scale
- [ ] 10.2 The architecture tests of `chronicles/high-five/boot`: the two scripts leave the frozen lists in `archunit-store`; `MOST_VIOLATIONS` goes
      down by as many lines, `STATIC_LOOKUPS` and `SINGLE_WRITER_TYPES` are set to the numbers found; `CrystalCaverns` leaves the list of scripts that take and give by
      themselves in `ScriptRules`
- [ ] 10.3 `SkillSource.SCRIPT` goes: nobody uses it
- [ ] 10.4 `docs/runbooks/script-conversion.md`: the new methods of design §2 in the table "Old and new"
- [ ] 10.5 The server starts with the six scripts (`boot:test`)
