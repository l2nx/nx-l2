# A script test fails when a timer of the script fails

## Why

A test of a script stays green when a timer of the script ends with an error (l2nx/nx-l2#950). On the server `ScriptGuard` ends the timer that
fails, writes the error to the log and counts it, so that the other scripts go on. The tests build their timers and saved dates with a guard
and a meter of their own, and nobody looks at that meter. A script whose timer was refused for being longer than a day passed its test this
way and then stopped the start of the server.

## What Changes

- An error in a timer or in the work of a saved date fails the test, in the pass of the world loop it happens in.
- The tests that turn red with it are repaired: the test where it is wrong, the script where the test is right.

## Impact

- **Tests:** the test fixtures `ScriptPlay` and `WorldLoopExtension` of the server module; every script test that lets time pass.
- **Code of the servers, data, API, database, other repositories:** none, except a script that proves to be wrong.

## Out of scope

- The guard of the running server: it goes on after an error, on purpose.
- An error of a task on the world loop that belongs to no script.
