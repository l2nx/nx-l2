# Tasks

Group 1 comes first. The groups 2 and 3 are independent of each other. Within group 2 the tasks follow one another, as they share `ScheduledStartTest`. Within group 3 each builds on the one before. Group 4 follows on both, then come 5 and 6.

Every converted script: the outcomes are read from the old class before it is replaced, `main` goes, and the script is broken once on purpose: a test turns red for that reason (design §13).

## 1. The common code

- [x] 1.1 `StartableEvent` and `EventStarts`, and `AdminEvents` asks them before the old list; each with a test of its own (design §2)
- [x] 1.2 `EventPlayers.raiseBy` and `raise`, and `RestartPoints` asks it before the old listeners; `hold`, `release`, `protect` and `unprotect` for a `Playable`, each with its case in the test of its class (design §2)
- [x] 1.3 `Reflections.open` and `InstanceWorld.closeIn`, each with its case in the test of its class (design §2)
- [x] 1.4 `FlagInHand` and its test move to `custom/events`, beside `EventBuffs`: `git mv`, the package line, the modifiers and the import of `CtF`, a commit of its own
- [x] 1.5 The seven zones of the Coliseum get the ids 200138 to 200144 and keep their names, with a test over the shipped files (design §3)

## 2. The events of the open world

- [x] 2.1 `Elpies` on the script API; `EventMonster` loses its two switches, also where the recorder of `boot` sets one (`CastRefusals`); `ElpiesTest` asks by kills and time; its line leaves `ScheduledStartTest` (design §7)
- [x] 2.2 `Rabbits` on the script API, with a test of its own; its line leaves `ScheduledStartTest` (design §8)
- [x] 2.3 `Casting.end` for a kind of effect, and `Race` on the script API, with a test of its own; `900104.htm` and `ScheduledStartTest` go (design §9)

## 3. The games of the arena

- [x] 3.1 `ArenaEvents`, `ArenaRules`, `ArenaGame` and `ArenaMatch` for a match without sides, with `ArenaEventsTest`, and `Deathmatch` on them; `Deathmatch` leaves
      the four shared tests (design §3, §4)
- [x] 3.2 The sides: bases, teams, points, an empty team, the results, the manager in the arena; `TvT` on them; `TvT` leaves the four shared tests (design §3, §5)
- [x] 3.3 `FlagInHand` takes care of the hands and the bag, and `CtF` on the script API. `EventEntryTest` and `EventBuffsTest` ask their classes themselves, `EventListeners`,
      `EventListenersTest` and `CancelledRegistrationTest` go (design §3, §6)

## 4. The old class

- [x] 4.1 `mechanics.script.Event` goes, with the old list of `AdminEvents` and the search of `RestartPoints` (design §15)
- [x] 4.2 The two pages of `Deathmatch`, the two of `CtF` and the two texts that nothing opens or tells any more go (design §15)

## 5. On the merged tree, after groups 1 to 4

- [x] 5.1 The new scenes on the started server (design §13): a Team vs Team with 24 players and their servitors from the sign-up to Giran, and a second one that is cancelled; a Deathmatch with the same; the elpies, the rabbits and a race with 80 racers. In none of them a pass of the world loop is longer than its budget
- [x] 5.2 The architecture tests of `chronicles/high-five/boot`: the six old scripts leave the two frozen lists that name them in `archunit-store`; `MOST_VIOLATIONS` goes down by as many lines; `STATIC_LOOKUPS` and `SINGLE_WRITER_TYPES` are set to the
      numbers found
- [x] 5.3 The lists by name: in `ServerTextArchitectureTest` the line without words is that of `ArenaMatch`, no longer those of `CtF`, `Deathmatch` and `TvT`; where `ScriptRules` and `PlayerWalkArchitectureTest` name one of the six or a call that only
      they made, the line goes
- [x] 5.4 The server starts with the six scripts, and without custom NPCs as well (`boot:test`)
- [x] 5.5 `docs/runbooks/script-conversion.md`, the table "Old and new": the class `Event` is `StartableEvent` with `EventStarts.define(..)`, and the other methods of design §2. `docs/public/en/feature-map/event.md` names `ArenaEvents` beside the three
      games of the arena and `EventStarts` beside the mini events

## 6. The rules of design §11, each in a commit of its own, after group 5

- [x] 6.1 A party whose only member goes leaves its command channel (`PartyTest`)
- [x] 6.2 Who leaves the game during a match comes back outside (`ArenaEventsTest`, `InstanceWorldTest`)
- [x] 6.3 Each game of the arena counts the players of an address for itself (`ArenaEventsTest`)
- [x] 6.4 Only the kill of somebody else counts (`ArenaEventsTest`)
- [x] 6.5 The players of a Deathmatch go home one by one (`ArenaEventsTest`)
- [x] 6.6 Only who is on the list takes the shape and finishes the race, and the list closes with the start (`RaceTest`)
- [x] 6.7 Who is carried off is out of the race (`RaceTest`)
- [x] 6.8 After the race only who is on the way comes back to the start, and nobody out of a fight (`RaceTest`)
- [x] 6.9 A chest of the rabbits opens once (`RabbitsTest`)
- [x] 6.10 A racer who comes back to the game goes on with the race (`RaceTest`)
