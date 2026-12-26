# Tasks

The groups 1, 2 and 3 are independent of each other. Group 4 needs all three: 1 and 2 for what they bring, 3 because both edit `GraciaLoader`. Group 5 comes last.

Starts when these are on main: the groups 1 to 6 of `nx-l2-384-gracia-halls`, 1.1 and group 4 of `nx-l2-384-dungeons-3`, and group 2 of `nx-l2-870-quest-repairs`.

It shares files with two changes and never has them at the same time:

- with `nx-l2-384-energy-seeds`: 3.1 there comes before 2.1 here, its 1.1 and 3.3 before 3.1 and 4.1, its 2.1 and 2.2 before 4.1;
- with `nx-l2-384-heart-of-infinity`: its groups 3 and 4 come before 3.1 and 4.1 here.

Both converted scripts: the outcomes are read from the old class before it is replaced, and the script is broken once on purpose: a test turns red for that reason (design §7).

## 1. What stands in the fortress

- [ ] 1.1 The groups of the template 110, with a test over the shipped file. The file is compared with the tables of the old class, place by place, before they go (design §3)

## 2. The common code

- [ ] 2.1 `Spawns.noticeSilentMove` and `ReflectionScope.makeBreakable`, with cases in `SpawnsTest` and `ReflectionScopeTest` (design §2)

## 3. The battles against the Mounted Troops

- [ ] 3.1 `MountedTroop` on the script API, one script with four rows; the four subclasses and their lines in `GraciaLoader` go. The names of the three numbers of quest 693 are public, its four pages call the one script, and its case of
      the victory moves to `MountedTroopTest` (design §5)

## 4. The dungeon of Tiat

- [ ] 4.1 `SeedOfDestruction` on the script API, with a test that asks it by talks, blows, kills, the zone and time; its list of traps is compared with the old class (design §3); its line leaves `GraciaLoader`, its cases leave `RunsSideBySideTest`, which goes (design §4)

## 5. On the merged tree, after groups 1 to 4

- [ ] 5.1 The scene of the shields in `GraciaScenes` enters the dungeon by a talk with Alenos and the new script; outcomes unchanged
- [ ] 5.2 A scene that plays the dungeon once from the entrance to the way out: every group appears, and no pass of the world loop is longer than its budget. One that plays each of the four battles once
- [ ] 5.3 The architecture tests of `chronicles/high-five/boot`: the six old scripts leave the frozen lists in `archunit-store`; `MOST_VIOLATIONS` goes down by as many lines, `STATIC_LOOKUPS` and `SINGLE_WRITER_TYPES` are set to the
      numbers found
- [ ] 5.4 The table "Old and new" of `docs/runbooks/script-conversion.md`: `setSeeThroughSilentMove` is `spawns.noticeSilentMove(..)`, `setIsAttackableDoor` is `dungeon.makeBreakable(..)`, `addTrap` is `spawns.layTrap(..)`
- [ ] 5.5 The server starts with the two scripts (`boot:test`)
