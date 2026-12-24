# Design

- **The meters count players, not their summons.** A summon takes the choice of its owner.
- **How many are in a crowd is recorded at each round of the grid,** every 500 ms, as a summary like the other meters of the replication. Rejected: a gauge, which another thread reads, so the world loop would have to publish
  the number in a volatile field of a type of its own.

## Open questions

None.
