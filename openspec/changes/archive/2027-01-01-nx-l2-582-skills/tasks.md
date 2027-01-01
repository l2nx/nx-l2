# Tasks

All tasks are independent of each other and share no file.

## 1. Casts and their targets

- [x] 1.1 Mass Resurrection finds the dead of the clan by itself, and the client is let go of the button when there is none, with tests
  (design §1.1)
- [x] 1.2 Who is provoked selects the one who provokes, with tests (design §1.2)
- [x] 1.3 Charm lowers the hate of a monster, down to none, with tests (design §1.3)
- [x] 1.4 A summoned NPC stands in the instance of the player, with tests (design §1.4)

## 2. Power, chances and numbers

- [x] 2.1 121 skills have the numbers of the skill window: the commits a1e638fce3, 3b943dfe31, e653225a9d, 7990e6bcf1 and fb9211405a of the local
  branch `local/l2_7-skill-numbers-61` are carried over in this order, and `SkillWindowTest` passes on the new base (design §2.1)
- [x] 2.2 The bonuses of physical skills count for the skills that spend energy, with tests (design §2.2)
- [x] 2.3 A triggered skill goes off as often as its chance says, with tests (design §2.3)
- [x] 2.4 Nine attacks of NPCs have their power, critical chance and attribute, with a test over all skills (design §2.4)
- [x] 2.5 Berserker Spirit of Elcadia has the numbers of its text, with a test (design §2.5)
- [x] 2.6 Seduced Wizard's Help raises the maximum MP, with a test (design §2.6)
- [x] 2.7 The header of `SkillWindowTest`, which comes with 2.1, is changed from GPL-3.0-or-later to Apache-2.0 (design §2.1)

## 3. Cubics, servitors and pets

- [x] 3.1 Life Cubic keeps its heals for wounds, with a test (design §3.1)
- [x] 3.2 Attractive Cubic makes a monster hate its owner, with a test (design §3.2)
- [x] 3.3 Only a summon that is there keeps a player from calling another, and a servitor that missed its return is not stored beside the new
  one, with tests (design §3.3)
- [x] 3.4 A baby pet begins a skill when it has all of its MP, and tells of it only then, with tests (design §3.4)
- [x] 3.5 A baby pet has the skills of a new level at once, with a test (design §3.5)
- [x] 3.6 A restored pet keeps its name and all of its experience, with tests (design §3.6)

## 4. The reader of the skills

- [x] 4.1 The eight enchant routes of a skill are read by one piece of code, after tests that hold what is read, with an effect the test
  registers itself (design §4.1)
- [x] 4.2 Required: the listing of all skills of the datapack with the real effects, written in the module `scripts` with the reader before and
  after 4.1 (`./gradlew :chronicles:high-five:scripts:test --tests '*SkillListingTest'`), is the same. The number of levels compared and of
  differences (0) is reported, and the class of the listing is in no commit (design §4.1)

## 5. On the merged tree

- [x] 5.1 `cast-refusals.txt` is what the server says: the lines of Mass Resurrection of 1.1 and no other have changed
- [x] 5.2 `stats-golden.txt` is recorded anew: the lines 343, 355 and 448 (skill 6717) and no other have changed, 185 neither
- [x] 5.3 The frozen lists and the pinned counts of the architecture tests in `chronicles/high-five/boot` are set to what the merged tree has
- [x] 5.4 The whole test suite is green
