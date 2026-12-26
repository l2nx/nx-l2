# Tasks

Groups 1 to 5 are independent of each other. In group 1 the tasks 1.1 to 1.4 share `TerritoryWarManager` and go in the order of the numbers, 1.5 is
independent. The tasks of group 2 go in order, 3.2 goes after 3.1, and 4.2 after 4.1.

## 1. Territory war and castle siege

- [ ] 1.1 The end of a territory war repairs and shuts the gates of the forts, with a test (design §1.1). After `nx-l2-963-bug-repairs-6`
- [ ] 1.2 A war that the server has missed takes its registrations with it, with tests (design §1.2)
- [ ] 1.3 A dead outpost is no headquarters, with tests (design §1.3)
- [ ] 1.4 The countdown of a war rounds up, with tests (design §1.4)
- [ ] 1.5 The countdown of a castle siege says the time that is left, with tests (design §1.5)

## 2. Commands of the territory war

- [ ] 2.1 `//territory_war_start` says that a war needs two castles with an owner, with tests (design §2.1). After `nx-l2-963-bug-repairs-6`
- [ ] 2.2 `//territory_war_time month` goes across a new year, with tests (design §2.2)

## 3. Other commands of a game master

- [ ] 3.1 A raid boss of a game master is a temporary one and comes once, with tests (design §3.1). After `nx-l2-963-bug-repairs-6`
- [ ] 3.2 `//spawn_misc` leaves out the raid bosses that are known, with a test (design §3.2)
- [ ] 3.3 `//create_coin` answers to an unknown name with a count, with a test (design §3.3). After `nx-l2-963-bug-repairs-6`

## 4. Transmog

- [ ] 4.1 A look goes on weapons and armor only, with tests (design §4.1). After `nx-l2-963-bug-repairs-6`
- [ ] 4.2 The item and its lure stay on while the look changes, with tests (design §4.2)

## 5. Baylor

- [ ] 5.1 Berserk ends before the next move, with a test (design §5). After `nx-l2-963-bug-repairs-6`

## 6. On the merged tree

- [ ] 6.1 The frozen lists and the pinned counts of the architecture tests in `chronicles/high-five/boot` are set to what the merged tree has
- [ ] 6.2 The whole test suite is green
