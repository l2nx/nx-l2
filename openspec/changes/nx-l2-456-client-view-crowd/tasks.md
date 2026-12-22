# Tasks

## 1. Rules

- [x] 1.1 The rule table in `replication`: kind of event → what far viewers get of it. The class of a packet or event names its kind, and the compiler demands it.
- [x] 1.2 One place that answers "does this viewer see this player whole": near, target, party, attacker within the combat stance, game master, observer. A test per reason, and one each for command channel, clan and alliance.
- [x] 1.3 Settings `l2nx.replication.crowd.near-viewers` and `near-refresh` in `CrowdProperties`, checked at the start.

## 2. Sending

- [ ] 2.0 First of all a benchmark of one choice with the views of 2,500 real clients: too much of the loop (17 to 52 ms a second `[C]`) means a bit for each viewer at the shown player instead of 400
  questions to 400 views, and the rest is built on that.
- [ ] 2.1 `Viewers` keeps the groups of those who see a player whole, for a player with more viewers than `near-viewers`; they are chosen again in the replication phase and within its budget.
- [ ] 2.2 A broadcast about a player or its summon goes by the row of its kind, with a test per row. Also what passes by the typed methods today: `CharInfo`, `ExBrExtraUserInfo` and the
  speeds (a row for `StateChange`), a changed shape and an opened or closed shop as a change of its own that goes to all, `SummonInfo`, soulshots and dice
  (`World.broadcastTo…VisiblePlayers`). Hits and casts aimed at a far viewer are sent to it one by one.
- [ ] 2.3 The current appearance is sent when a viewer becomes near or begins to see the player whole, if it changed meanwhile: a bit for each pair, cleared by a change. Property test with random walks, changes and selections.
- [ ] 2.4 A selection and an attack add a viewer to those who see a player whole at once; the area of a cast at its start.
- [ ] 2.5 With `near-viewers` viewers or fewer the bytes are the ones of today: test for both protocols.

## 3. Proof

- [ ] 3.1 `load-battle` with 2,500 players in one place, with and without the rules: MB/s, cores of the event loops, share of the loop, longest pass.
- [ ] 3.2 The numbers of the design replaced by the measured ones.

## 4. Docs

- [ ] 4.1 `docs/specs/003-engine-core/replication.md` §4 and §5: the parts about distant objects and priorities replaced by a link to the capability.
- [ ] 4.2 The state of `client-view-crowd` in `docs/CLAUDE.md` points at the living spec.
