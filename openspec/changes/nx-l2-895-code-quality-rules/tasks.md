# Tasks

## 1. Rules over the whole repository

- [ ] 1.1 Project `:architecture` in `settings.gradle.kts`, with the production classes of every other project on its test classpath
      and their test and test fixture classes as an input of its tests (design §1)
- [ ] 1.2 Rule: no production type without a consumer, entry points named by kind (design §2), with a test of the rule on small
      example classes
- [ ] 1.3 Rules: no `@Disabled`, no `Thread.sleep` or `TimeUnit.sleep` in test code (design §3), with a test of each on example classes
- [ ] 1.4 The violations of today frozen in `architecture/src/test/archunit-store`; a run on CI may not create or widen the store
      (design §4)
- [ ] 1.5 `CONTRIBUTING.md`: a section on code quality with the limits, the exceptions and how each is checked, without links to
      private repositories

## 2. The reserve of a busy mail

- [ ] 2.1 `SendMailHandlerTest`: the reserved items are free again when the write is refused as busy
- [ ] 2.2 A test of `CancelMailHandler`: the same for a cancelled mail
- [ ] 2.3 `MailExpiryTest`: the same for an expiry that fails and for one that is deferred as busy

## 3. The ticket table

- [ ] 3.1 `MercTicketManagerTest`: the answers of the manager for every ticket item id, pinned before the rewrite
- [ ] 3.2 `MercTicketManager`: the table written once (design §6)

## 4. The store on CI

- [ ] 4.1 `chronicles/high-five/boot`: on CI the store of the frozen rules is neither created nor rewritten (design §7)

## 5. `AdminSpawn`

- [ ] 5.1 A test of every command of `AdminSpawn`, pinned before the split
- [ ] 5.2 `AdminSpawn.onCommand` chooses, each command has its own method (design §8)

## 6. The datapack root in tests

- [ ] 6.1 Every test that writes `ServerConfig.DATAPACK_ROOT` holds the lock `ServerConfig` and restores the value (design §9)
