# Quality rules as tests, and the first two repairs they point at

## Why

Most of the code of this repository is written by agents, and nobody reads all of it. What may not reach `main` therefore has to be
checked by tests, not by a reader. Three rules of the code quality canon are checked by nothing yet: a production type that nothing uses,
a test switched off with `@Disabled`, a test that waits with `Thread.sleep` (l2nx/nx-l2#895).

Two findings of the same day show the kind of defect the rules are for:

- Mutation testing of `engine/mail` left three places where the release of the reserved items can be deleted and no test fails
  (l2nx/nx-l2#894).
- `MercTicketManager` writes the same ticket table nine times, once per castle: 188 copied lines in one file.

## What Changes

- A project of the build that sees every module, with three ArchUnit rules over the whole repository: no production type without a
  consumer, no `@Disabled`, no `Thread.sleep` in test code. The violations of today are frozen and may only shrink.
- `CONTRIBUTING.md` gets a section on code quality: the limits, the exceptions, how each is checked.
- `engine/mail` gets the missing tests: when the database is busy, the reserved items come back to their owner.
- `MercTicketManager` writes its ticket table once.

## Impact

- Build: one more project, `:architecture`, with tests only. `./gradlew build` and CI run it with everything else.
- Code: `engine/mail` tests, `chronicles/high-five/server` (`siege/MercTicketManager` and its test).
- No behaviour of the server changes. No API, no data, no other repository.

## Out of scope

- Repairing the frozen violations: each is a cleanup of its own, one cause, one task.
- Cognitive complexity, copied code and empty `catch` blocks: they are seen only by comparing with the version before and stay with the
  check of the workstation that compares.
- The ticket table as a datapack file: it would need a reader and a schema, which is a design of its own.
