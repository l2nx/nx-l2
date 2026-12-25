## 1. Seen first

- [x] 1.1 `SilentDatabaseTest`: a database silent for 90 s, 20 players, one who enters and one who creates a character; red on the code of today

## 2. The state

- [x] 2.1 `AggregateWriter` knows that the database is away, ends what is queued and says it once
- [x] 2.2 `WriteBehind` starts nothing meanwhile and asks every 5 s; no comparison for a save that was not tried
- [x] 2.3 Hikari waits 5 s for a connection

## 3. The lobby

- [ ] 3.0 What the load of a character with full bags costs, in ms and queries; the number of threads by it
- [ ] 3.1 `GameClient.awaitDatabase()` with the limit since the last answer, for the list, the selection, the creation and the second password
- [ ] 3.2 Refusal at once with a page while the database is away
- [ ] 3.3 Threads and connections of its own

## 4. Proof

- [ ] 4.0 2,000 entries at once with a healthy database, nobody is disconnected
- [ ] 4.1 `SilentDatabaseTest` green; who left and comes back, and a database that is gone instead of silent
- [ ] 4.2 Specs 003 persistence §4.4 and §4.5, 006 §1, `operations.md`; the line for the players
