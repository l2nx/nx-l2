# Tasks

All of them come after `nx-l2-970-bug-repairs-7`. Groups 1 to 4 are independent of each other, but for 3.2, which shares `AdminSiege` with 1.1 and
goes after it. In group 2 the tasks 2.1 to 2.4 share `TerritoryWarManager` and go in the order of the numbers, 2.5 is independent.

## 1. A castle that is given up

- [ ] 1.1 A castle that a clan gives up for another loses its owner in full, its territory too, with tests (design §1)

## 2. Territory war and castle siege

- [ ] 2.1 A war whose time runs out before it could begin plans the next one, with tests (design §2.1)
- [ ] 2.2 Each step of the countdown to a war is told once, with tests (design §2.2)
- [ ] 2.3 A war leaves a castle or a fort in the middle of its own siege alone, with tests (design §2.3)
- [ ] 2.4 A clan flag that dies is gone, with a test (design §2.4)
- [ ] 2.5 The countdown of a castle siege ends with it, with a test (design §2.5)

## 3. The two commands for a date

- [ ] 3.1 `//territory_war_time` answers with its usage, and its page has no day 0, with tests (design §3.1)
- [ ] 3.2 `//setsiegetime` answers with its usage and goes across a new year, and its page has no day 0, with tests (design §3.2)

## 4. NPCs

- [ ] 4.1 The Fenril Hounds are raid bosses, and Blackdagger Wing comes from a vortex alone, with tests (design §4.1)
- [ ] 4.2 An NPC that a game master brings for once has no respawn delay, with tests (design §4.2)

## 5. On the merged tree

- [ ] 5.1 The frozen lists and the pinned counts of the architecture tests in `chronicles/high-five/boot` are set to what the merged tree has
- [ ] 5.2 The whole test suite is green
