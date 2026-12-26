# Tasks

Groups 1 to 7 are independent of each other. Within groups 1, 3 and 6 the tasks are too. Group 2 goes in the order of the numbers.

## 1. Commands of a game master

- [ ] 1.1 `//delete_item` and `//use_item` answer with their usage, with tests (design §1.1). After `nx-l2-900-bug-repairs` and
      `nx-l2-915-bug-repairs-2`
- [ ] 1.2 `//summon` refuses a count below 1, with a test (design §1.2)
- [ ] 1.3 `//list_spawns` and `//list_positions` take any number of spaces, with tests (design §1.3). After `nx-l2-888-ward-and-quest-repairs`
- [ ] 1.4 `//spawn` refuses more than one of a raid boss, with tests (design §1.4)

## 2. Territory war

- [ ] 2.1 A new flag of a clan takes the place of the older one, with tests (design §2.1). After `nx-l2-941-bug-repairs-4`
- [ ] 2.2 Every ward that stands is on the list of the war, with tests (design §2.2)
- [ ] 2.3 Without a war there is no countdown and no end, with tests (design §2.3)
- [ ] 2.4 `//territory_war_time` during a war sets the date of the next one, with tests (design §2.4)

## 3. Transmog

- [ ] 3.1 What is worn on all of the hair is returned when it is taken off, with a test (design §3.1)
- [ ] 3.2 A look whose item is gone is taken off like any other, with a test (design §3.2). After `nx-l2-384-town-scripts`
- [ ] 3.3 Each look is on one page, and formal wear has a link, with tests (design §3.3)

## 4. Received items

- [ ] 4.1 The event for a received item is told of what a mail brings, with tests (design §4). After `nx-l2-384-town-scripts`

## 5. Seal of the Emperor

- [ ] 5.1 The last film comes once, also after the player has come back, with tests (design §5). After `nx-l2-941-bug-repairs-4`

## 6. Two dungeons

- [ ] 6.1 Dark Cloud Mansion: a column counts whenever it dies, with tests (design §6.1). After `nx-l2-384-dungeons-3`
- [ ] 6.2 Nornil's Garden: one herb jar in its place, with a test (design §6.2). After `nx-l2-384-dungeons-2`

## 7. Seed of Infinity

- [ ] 7.1 The timer of the open day comes again when it was early, with a test (design §7). After `nx-l2-870-quest-repairs`

## 8. On the merged tree

- [ ] 8.1 The frozen lists and the pinned counts of the architecture tests in `chronicles/high-five/boot` are set to what the merged tree has
- [ ] 8.2 The whole test suite is green
