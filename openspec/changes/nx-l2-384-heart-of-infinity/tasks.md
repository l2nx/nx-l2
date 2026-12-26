# Tasks

The groups 1 and 2 are independent of each other. Group 3 needs both, group 4 needs 3. Group 5 comes last.

Starts when these are on main: the groups 1 to 6 of `nx-l2-384-gracia-halls`, 1.2 of `nx-l2-384-dungeons-3`, 1.1 of `nx-l2-940-bug-repairs-3` and 6.1 of
`nx-l2-941-bug-repairs-4`.

The groups 3 and 4 share `GraciaLoader`, and 4 edits `RunsSideBySideTest`. The change `nx-l2-384-energy-seeds` edits both files too: the two changes never have them
at the same time.

Every converted script: the outcomes are read from the old class before it is replaced, and the script is broken once on purpose: a test turns red for that reason (design §8).

## 1. What stands in the hall

- [ ] 1.1 The groups of the templates 121 and 122 (design §3), in the test over the shipped files that holds the other four halls

## 2. The common code

- [ ] 2.1 `Speech.sayInShoutChat` with parameters, with its test (design §2)
- [ ] 2.2 `TumorHalls`: the message without a command channel, `leadsAParty` and `bring`, `lead` built on both, with their cases in `TumorHallsTest` (design §2)

## 3. The attack

- [ ] 3.1 `HeartInfinityAttack` on the script API; its test asks the script by talks, links, blows, kills and time (design §4, §5)

## 4. The defence

- [ ] 4.1 `HeartInfinityDefence` on the script API; its test asks the script by talks, kills, arrivals and time; its cases leave `RunsSideBySideTest` (design §4, §6)

## 5. On the merged tree, after groups 1 to 4

- [ ] 5.1 The scenes of the Heart in `GraciaScenes` ask the scripts by a talk and by links; outcomes unchanged. A helpless hound is one that is disabled, no longer one that is
      paralysed
- [ ] 5.2 The scene of the defence that nobody defends is l2nx/nx-l2#628 played: when it passes, the issue is closed
- [ ] 5.3 The architecture tests of `chronicles/high-five/boot`: the two scripts leave the frozen lists in `archunit-store`; `MOST_VIOLATIONS` goes down by as many lines, `STATIC_LOOKUPS` and
      `SINGLE_WRITER_TYPES` are set to the numbers found
- [ ] 5.4 `docs/runbooks/script-conversion.md`: an NPC that stands helpless and the stats of an NPC (design §2) in the table "Old and new"
- [ ] 5.5 The server starts with the two scripts (`boot:test`)
