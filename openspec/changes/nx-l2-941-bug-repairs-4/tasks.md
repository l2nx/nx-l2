# Tasks

Groups 1 to 9 are independent of each other. Within a group the order is that of the numbers.

## 1. Territory war

- [ ] 1.1 The end cleans up every territory that was in the war, with tests (design §1.1). After task 1.1 of
      `nx-l2-888-ward-and-quest-repairs`
- [ ] 1.2 A war that is moved away closes the channel, with tests (design §1.2)
- [ ] 1.3 `//territory_war_end` does nothing without a war, with a test (design §1.3)
- [ ] 1.4 Who carries a ward and has no territory is told that the outpost is no target, with a test (design §1.4)

## 2. Dark Water Dragon

- [ ] 2.1 The party gets the drop when the killer has left the game, with tests (design §2). After task 3.1 of `nx-l2-384-dungeons-3`

## 3. Kratei's Cube

- [ ] 3.1 Who is in one arena is refused by the others, with tests (design §3.1). After group 3 of `nx-l2-940-bug-repairs-3`
- [ ] 3.2 The registration ends when the arena is full, and the Entrance Manager says so, with tests (design §3.2)
- [ ] 3.3 The start goes in portions and the match begins when the last one is in, with tests (design §3.3)

## 4. Recipes

- [ ] 4.1 One recipe for the item 5008, with a test (design §4.1). After task 1.1 of `nx-l2-915-bug-repairs-2`
- [ ] 4.2 A recipe nobody knows says so, and the blueprint 3038 is no recipe, with tests (design §4.2)

## 5. Dungeons

- [ ] 5.1 Whose turn comes after the run has closed stays outside, with a test (design §5). After group 1 of `nx-l2-384-dungeons-2` and
      task 1.2 of `nx-l2-384-dungeons-3`
- [ ] 5.2 Nobody is taken back into a run they have left, with tests (design §6). After task 2.2 of `nx-l2-940-bug-repairs-3` and task 6.1
      of `nx-l2-384-dungeons-2`

## 6. Settings

- [ ] 6.1 Five waits have an upper bound, with tests and the page of the settings (design §7)

## 7. Traps

- [ ] 7.1 A deleted trap has no timer, with a test (design §8)

## 8. Pailaka, Injured Dragon

- [ ] 8.1 The fight ends with the death of Latana or when the player has left, and the camera goes with its film, with tests (design §9). After group 7 of
      `nx-l2-384-dungeons-2`

## 9. Teleport lists

- [ ] 9.1 An unknown place is answered with the warning, with a test (design §10)

## 10. On the merged tree, after groups 1 to 9

- [ ] 10.1 The scenes on the started server pass that play in instances, with raid bosses and in Gracia (`boot:test`: `ReflectionScenes`, `RaidScenes`,
      `GraciaScenes`)
- [ ] 10.2 The architecture tests of `chronicles/high-five/boot` pass; no limit is raised, also for the one static lookup that task 5.1 adds
