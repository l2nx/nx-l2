# Tasks

## 1. Before the change

- [x] 1.1 The clicks of the load bots repeated on the geodata, without a server: how many are straight, find a way, find none, and what each costs. The numbers go into the design.
- [x] 1.2 Scenes and unit tests of section 8 of the design, red on the code of today where they can be (`ClickBehindAWallTest`).

## 2. The search

- [x] 2.1 `partition/PathSearchThreads` with two threads and the meters `executor.*` of the name `l2nx-path-search`, `movement/PathSearches` with a `PathSearch` for each thread. A request given up is not searched, a failed search
  is logged and answered with "no way".
- [x] 2.2 `Routes`: a click of a player hands out its request and says `WAIT`; the answers come by one piece of `MassWork` (`WAY`) that goes before the searches of monsters; an answer counts for the order that waits for this very request, is straightened from the
  present place, remembered, and the order given again.
- [x] 2.3 `PathSearches` counts what waits and marks what is taken away; the 257th click gets the straight way as far as it is open, without an exception.

## 3. Proof

- [ ] 3.1 Full CI; the hot-path review of the diff (done: a queue without a lock, no click lost after a toggle or at a door, threads started with the server).
- [ ] 3.2 The siege of 1,000 before and after on one base with #829 in it, numbers into the design and into the issue.
- [ ] 3.3 A look with the real client: clicks behind a wall, fast clicks to and fro, a click and a cast at once.

## 4. Docs

- [x] 4.1 `docs/specs/003-engine-core/execution.md`: the row of the threads in §7, "Players and their summons do not wait" in §8.
- [x] 4.2 `docs/public/{en,ru}/operations.md`: the meters `l2nx-path-search`.
- [x] 4.3 The row `game/character/walk` in `docs/CLAUDE.md`.
