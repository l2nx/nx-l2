# Design: a script test fails when a timer of the script fails

## 1. What is there

`ScriptPlay.assertNothingFailed` looks at the meter of the guard that runs the hooks of the script. `ScriptPlay.timers()` and
`ScriptPlay.dates()` are static, since a script gets both in its constructor, before there is a play. So each makes a `ScriptGuard` with a
registry that nobody can reach. More than a hundred test classes call them, some of them without a play at all.

## 2. The error leaves the pass

`WorldLoopExtension.callInPass` already carries an error of its own body out of the pass, because the loop logs a failed task and goes on.
An error of a timer takes the same way:

- `WorldLoopExtension.fail(Throwable)` keeps the first error of the pass that runs. `callInPass` and `passAfter` throw it after the pass and
  forget it.
- `ScriptPlay.timers()` and `ScriptPlay.dates()` get a guard that hands every `Throwable` to it. An assertion of a test inside a timer counts
  as well.
- A timer or saved date made in an earlier test of the class does not run in a later one and fails nothing there: the mocks of its test are reset by
  then. `WorldLoopExtension.currentTest()` tells the tests apart, so a test makes its `ScriptPlay.timers()` and `ScriptPlay.dates()` itself.
- An error in a pass that a test runs by its own means comes out with the next pass. `afterEach` runs one, so none is lost between two tests
  of a class.

No test changes its calls. The comment "one that fails is only logged" at `timers()` goes.

> 🤖 Machine decision, 2026-12-26: the error is thrown out of the pass, instead of a list of failures that `ScriptPlay` asks. Tests without a
> play use the same timers, and the stack trace leads to the line of the script. Not validated by a human.

A test that wants a timer to fail builds its own `Timers` with its own meter, as `TimersTest` and `SavedDatesTest` do. They stay as they are.

## 3. Tests that turn red

Each red test is read before it is changed. When the script is right, the test stubs what the timer asks for. When the test is right, the
script is repaired and the repair is a commit of its own with what a player sees. No test gets an exception from the rule.

## 4. How it is proven

`WorldLoopExtensionTest`: an error handed in during a pass is thrown by `passAfter` and by `runInPass`, once. `ScriptPlayTest`: a script whose
timer throws fails `pass`, and so does one whose saved date throws. Both are red without the change.

## Open questions

None.
