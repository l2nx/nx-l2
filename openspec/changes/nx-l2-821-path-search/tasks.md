# Tasks

## 1. Before the change

- [x] 1.1 The clicks of the load bots repeated on the geodata, without a server: how many are straight, find a way, find none, and what each costs. The numbers go into the design.
- [ ] 1.2 Scenes and unit tests of section 8 of the design, red on the code of today where they can be (`PlayerWalkTest`, a new nested class).

## 2. The search

- [ ] 2.1 `movement/PathSearches`: two threads with a `PathSearch` each, meters `executor.*` with the name `l2nx-path-search`, ended before the last saves. A request given up is not searched, a failed search
  is logged and answered with "no way".
- [ ] 2.2 `Routes`: a click of a player hands out its request and says `WAIT`; the answers come by one piece of `MassWork` (`WAY`) that goes before the searches of monsters; an answer counts for the order that waits for this very request, is straightened from the
  present place, remembered, and the order given again.
- [ ] 2.3 `Routes` counts what waits and marks what is taken away; the 257th click gets the straight way as far as it is open, without an exception.

## 3. Proof

- [ ] 3.1 Full CI; the hot-path review of the diff.
- [ ] 3.2 The siege of 1,000 before and after on one base with #829 in it, numbers into the design and into the issue.
- [ ] 3.3 A look with the real client: clicks behind a wall, fast clicks to and fro, a click and a cast at once.

## 4. Docs

- [ ] 4.1 `docs/specs/003-engine-core/execution.md`: the row of the threads in §7, "Players and their summons do not wait" in §8.
- [ ] 4.2 `docs/public/{en,ru}/operations.md`: the meters `l2nx-path-search`.
- [x] 4.3 The row `game/character/walk` in `docs/CLAUDE.md`.
