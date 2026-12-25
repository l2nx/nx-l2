# Tasks

The groups 2 and 4 are independent of each other and of the rest. Group 3 needs group 1. Group 5 comes last. Every converted script: the
outcomes are read from the old class before it is replaced, `main` goes, and the script is broken once on purpose: a test turns red for that
reason (design §8).

## 1. A folder of its own

- [x] 1.1 `git mv` of `ai/others/SiegeGuards.java` to `ai/others/SiegeGuards/`, with nothing but the package line changed, as a commit of its own

## 2. Scripts that need nothing new

- [ ] 2.1 `FortressSiegeManager` on the script API, with a test of its own (design §4)
- [ ] 2.2 `OracleTeleport` on the script API, with a test of its own: all 64 ways back (design §5)

## 3. The guards

- [ ] 3.1 `SiegeGuards` on the script API, with a test of its own (design §6)

## 4. The manor

- [ ] 4.1 `NpcHooks.manorMenu` with the record `ManorRequest`, and `Talk.openNothingToSay`, with their cases in `ScriptsTest` (design §2)
- [ ] 4.2 `ManorManager` on the script API, with a test of its own (design §3)

## 5. On the merged tree, after groups 1 to 4

- [ ] 5.1 The architecture tests of `chronicles/high-five/boot`: the four scripts leave the frozen list of old scripts and any other of
      `archunit-store` they stand in; `MOST_VIOLATIONS` goes down by as many lines, `STATIC_LOOKUPS` and `SINGLE_WRITER_TYPES` are set to the
      numbers found
- [ ] 5.2 `docs/runbooks/script-conversion.md`, the table "Old and new": a listener for `ON_NPC_MANOR_BYPASS` is `manorMenu`. Spec 015 names the
      hook in D12
- [ ] 5.3 The server starts with the four scripts (`boot:test`)
