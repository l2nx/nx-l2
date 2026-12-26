# Design

## 1. One project sees the whole repository

The three rules are about the repository, not about one server. A type of `libs/gslink` may be used by the login server alone, a test
with `Thread.sleep` may sit in any module. The existing `JavaConventionsTest` is extended by the `boot` module of each server and sees
only that server, so a rule placed there would call a library type unused when the other server is its only consumer.

Decision: a new project `:architecture` without production code. Its test classpath holds the production classes of every other project
of the build, and its tests import the test and test fixture classes of every other project. It is found from `settings.gradle.kts`, so a
new module is covered without a line of its own.

> 🤖 Machine decision, 2026-12-25: a project of its own instead of one more subclass per module. Not validated by a human.

Rejected:

- A rule in `JavaConventionsTest`: no module sees both servers, the libraries would be judged wrongly.
- One subclass of a shared test in each of the twenty modules: a module that forgets it is not checked, and a type used across modules
  still cannot be judged.
- A source scan in the build (a regular expression over `*.java`): the canon puts on ArchUnit everything that can be seen from
  dependencies and names, and the message of a failed rule says what to do.

How the project gets the classes is the implementer's choice within these limits: Gradle idioms only (project dependencies, declared
task inputs), compatible with the configuration cache that CI stores, no path of the workstation.

## 2. A type somebody uses

A top-level production type under `app.l2nx` has a consumer when another top-level production type depends on it. A nested type counts
with its outer type. A use by test code alone is no consumer.

A type without a consumer is still right when the running system finds it by itself. Those are named by kind, never by a list of class
names:

- what Spring manages or binds (stereotypes, configuration classes, configuration properties, the application class);
- a class with a `main` method;
- what the server loads by name or by scanning: scripts and handlers found through their registration, and any other kind the
  implementer finds in the code, each with one line that says who loads it.

A type the spec of an open change keeps for its next step is an exception with the id of that change beside it. The list of exceptions
is a weakening of the rule and is accepted by whoever leads the work, not by the author of the code.

## 3. Tests that are switched off or wait

Over the test and test fixture classes of every module:

- no class and no method carries JUnit's `@Disabled`;
- no code calls `Thread.sleep` or `TimeUnit.sleep`.

> 🤖 Machine decision, 2026-12-25: `TimeUnit.sleep` is forbidden with `Thread.sleep`, the canon names only the second; it is the same
> wait under another name. Not validated by a human.

A test that has to wait for another thread waits for the condition with a time limit; a test of game time moves the clock.

## 4. What breaks the rules today

Each rule is a `FreezingArchRule` with the text store of ArchUnit in `architecture/src/test/archunit-store`, wired like the store of
`chronicles/high-five/boot`: the build passes the path, a run on CI may not create or widen a store. The store only shrinks. On the day
of the design: no `@Disabled`, twenty `Thread.sleep` in twelve test files of six modules; the number of types without a consumer is
counted by the first run and written into the report of the task.

## 5. The tests of `engine/mail`

Three places give the reserved items back when the write could not begin because its owner is in another write: `busy()` of
`SendMailHandler` and of `CancelMailHandler`, and `MailExpiry` (after a failure and after `busy`). The code is right. Each place gets a
test that fails when its release is deleted: the items are free again after the refusal, checked on the fake item store the module
already has. No production line changes; a production change that turns out to be needed stops the task with a question.

## 6. The ticket table of `MercTicketManager`

`MAX_MERC_PER_TYPE`, `ITEM_IDS` and `NPC_IDS` repeat one table per castle. The table is written once: what is the same for every castle
stands once, what differs per castle (its item ids, its limit) stands per castle. Before the rewrite a test pins the present answers of
the manager for every ticket item id (castle, NPC, limit); the rewrite keeps that test green without changing it.

Rejected: moving the table into a datapack file. It is the right home for a table of rows, but it needs a reader and a schema; a
cleanup changes no format.

## 7. The store on CI is only read

A frozen rule rewrites its store when a violation is gone. On a workstation that is how the list shrinks: the author commits the shorter
file. On CI nobody commits, so a run there would shorten its own copy and say nothing. The store of `chronicles/high-five/boot` gets what
the store of `:architecture` has: on CI the store may be neither created nor rewritten, and a rule whose store no longer fits fails. The
message of ArchUnit names no file: the author runs the tests of the module on a workstation and commits the changed files of
`src/test/archunit-store`.

## 8. `AdminSpawn.onCommand`

One method answers every spawn command of a game master, with a cognitive complexity of 596. Each command gets a method of its own and
`onCommand` only chooses. Before the split a test pins what each command does today (the refusals and usage texts included); the split
keeps that test green without changing it. No command changes its answer.

A command that is a single call (the menu pages `show_spawns`, `show_npcs` and `spawn_debug_menu`, and `spawnday` and `spawnnight`) stays a
line of the choice: a method of its own would only forward.

The choice has two steps: `onCommand` compares the whole command for those that take no argument, and `onCommandWithArguments` chooses by
the name for the rest. A choice by the name alone would run a command such as `show_spawns` also with an argument, and today it does nothing
then.

## 9. Tests that move the datapack root

`ServerConfig.DATAPACK_ROOT` is one static field of the JVM, and the tests of a module run in parallel. A test that points it at its own
folder while another reads pages through it makes that other test fail now and then (`SettingsInDatapackPagesTest` did). Every test that
writes the field holds `@ResourceLock("ServerConfig")`, as three of them already do, and puts the former value back when it ends.

## Open questions

None.
