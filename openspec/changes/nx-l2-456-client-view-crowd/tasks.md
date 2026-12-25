# Tasks

## 1. Rules

- [x] 1.1 The rule table in `replication`: kind of event → what far viewers get of it. The class of a packet or event names its kind, and the compiler demands it.
- [x] 1.2 One place that answers "does this viewer see this player whole": near, target, party, attacker within the combat stance, game master, observer. A test per reason, and one each for command channel, clan and alliance.
- [x] 1.3 Settings `l2nx.replication.crowd.near-viewers` and `near-refresh` in `CrowdProperties`, checked at the start.

## 2. Sending

- [x] 2.0 A benchmark of one choice with the views of 2,500 real clients (`CrowdChoiceBenchmark`): a bit for each viewer at the shown player, five times cheaper than 400 questions to 400 views.
- [x] 2.1 `Viewers` keeps the groups of those who see a player whole, for a player with more viewers than `near-viewers`; they are chosen again in the replication phase and within its budget.
- [x] 2.2 A broadcast about a player or its summon goes by the row of its kind, with a test per row. Also what passes by the typed methods today: `CharInfo`, `ExBrExtraUserInfo` and the
  speeds (a row for `StateChange`), a changed shape and an opened or closed shop as a change of its own that goes to all, `SummonInfo`, soulshots
  (`World.broadcastToSelfAndVisiblePlayersInRange`). Hits and casts aimed at a far viewer are sent to it one by one.
- [x] 2.3 The current appearance is sent when a viewer becomes near or begins to see the player whole, if it changed meanwhile: a bit for each pair, cleared by a change. Property test with random walks, changes and selections.
- [x] 2.4 A selection and an attack add a viewer to those who see a player whole at once; a cast that is no attack goes to its far targets one by one.
- [x] 2.5 With `near-viewers` viewers or fewer nothing changes, for any protocol: no crowd is formed at the limit, and without one every kind takes the way of today. A test for each of the two.
- [x] 2.6 The settings in `docs/public/{en,ru}/operations.md`.

## 3. Proof

- [x] 3.1 `load-siege` with 1,000 players, with and without the rules: MB/s, cores of the event loops, share of the loop, longest pass. The same with 2,500 is part of the run of [#330](https://github.com/l2nx/nx-l2/issues/330).
- [ ] 3.2 The numbers of the design for 2,500 replaced by the measured ones, after that run. Those for 1,000 are in the design.
- [ ] 3.3 When a client knows the 100 and the 400 nearest, measured with 1,000 players at the start of a siege.

## 4. Docs

- [x] 4.1 `docs/specs/003-engine-core/replication.md` §4 and §5: the parts about distant objects and priorities replaced by a link to the capability.
- [ ] 4.2 The state of `game/client-view/crowd` in `docs/CLAUDE.md` points at the living spec.
