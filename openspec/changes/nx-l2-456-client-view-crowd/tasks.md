# Tasks

## 1. Rules

- [ ] 1.1 The rule table in `replication`: kind of event → everybody, whole viewers, or whole viewers now and the others later; an event without a row goes to everybody. A test per row.
- [ ] 1.2 One place that answers "does this viewer see this player whole": near, target, party, attacker within the combat stance, game master, observer. A test per reason, and one each for command channel, clan and alliance.
- [ ] 1.3 Settings `l2nx.replication.crowd.near-viewers` and `near-refresh` in `ReplicationProperties`, checked at the start.

## 2. Sending

- [ ] 2.1 `Viewers` keeps the near groups of a player with more viewers than `near-viewers`; they are chosen again through the queue of the replication phase, from cells of 128 units, one list for each cell. Test: a crowd in one cell gives exactly `near-viewers`.
- [ ] 2.2 Every broadcast about a player or its summon names its kind; hits and casts aimed at a far viewer are sent to it one by one.
- [ ] 2.3 The current appearance is sent when a viewer becomes near or begins to see the player whole, if it changed meanwhile: a bit for each pair, cleared by a change. Property test with random walks, changes and selections.
- [ ] 2.4 With `near-viewers` viewers or fewer the bytes are the ones of today: test for both protocols.

- [ ] 2.5 The set of those who see a player whole for another reason: selection, party, attack with its time, game masters, observers; area of a cast at its start.

## 3. Proof

- [ ] 3.1 `load-battle` with 2,500 players in one place, with and without the rules: MB/s, cores of the event loops, share of the loop, longest pass.
- [ ] 3.2 The numbers of the design replaced by the measured ones.

## 4. Docs

- [ ] 4.1 `docs/specs/003-engine-core/replication.md` §4 and §5: the parts about distant objects and priorities replaced by a link to the capability.
- [ ] 4.2 The state of `client-view-crowd` in `docs/CLAUDE.md` points at the living spec.
