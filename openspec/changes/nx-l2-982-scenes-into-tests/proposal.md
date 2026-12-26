# The rules of the game are proved by tests that move the time

## Why

Before a release, automated clients play the server for about three hours as real clients (l2nx/nx-l2#982). Most of that time checks rules of the game, which a test
proves in seconds when it moves the time itself. The long run holds up small deliveries, and its reds are often faults of the scene, not of the server.

An inventory of 481 points says: 16 have to stay live, 322 are held by a test, 130 have to move, 13 checked the tooling only. Since then the tests of
several batches of repairs and conversions have come to hold 14 of the 130, and one goes with the function it checks. This change moves the other 115 and proves the 336 held ones.

## What Changes

- 115 points get a test: the lightest that can prove the point, or a scene on the started server where several real parts have to meet.
- A scene can follow a link of the last page, put a character through its whole entry, ask whether a player was told a message, and make a clan
  with a leader and a castle.
- At the end of every scene the bag its clients were shown is compared with the inventory, and every system message has as many parameters as its text.
- Each point is proved by a fault put into the code on purpose. The test is red with it and green without it, and the fault never stays.
- The points a test held already are proved the same way, area by area, before their live scene goes. 104 of them, whose live scenes have nothing
  else left, come first, in a batch of their own.

> 🤖 Machine decision, 2026-12-26: no delta spec, instead of one for the tests. The change adds no rule of the game and changes none. Not validated by a human.

## Impact

- **Players, game masters, operators:** none. No production code changes.
- **Tests:** `chronicles/high-five/boot`, `server` and `scripts`, and `engine/geo`. No new dependency and no new framework.
- **The live run:** the live scene of a point goes once its test has been red and green. What stays takes 15 to 20 minutes: the entry of both clients by
  the real protocol, the lobby, a lost connection, restart and kill of the server, the length of a pass with a crowd or a siege, the memory of the process.
- **Database schema, settings, data, API, other repositories:** none.
- **Order:** after `nx-l2-384-dungeons-2`, `nx-l2-384-dungeons-3`, `nx-l2-384-area-scripts-2`, `nx-l2-384-town-scripts`, `nx-l2-384-siege-npc-scripts`, `nx-l2-903-area-script-repairs`, `nx-l2-941-bug-repairs-4` and `nx-l2-970-bug-repairs-7`, whose
  code and tests this change is designed on. Task 5.4 also comes after `nx-l2-972-bug-repairs-8`, which works on `SiegeFlagTest`. Group 7 comes after `nx-l2-384-gracia-halls`,
  `nx-l2-384-heart-of-infinity`, `nx-l2-384-seed-of-destruction` and `nx-l2-384-tower-of-naia`.

## Out of scope

- A client of protocol 557 in the scenes. Its entry stays live; its packets are held by the tests of its decoders and mappers.
- Cells of a real geodata tile in the repository.
- Bugs that a new test finds. Each gets an issue of its own, and the task says so.
- `.bank`, `.deposit` and `.withdraw`: `nx-l2-17-extra-functions-go` deletes them.
