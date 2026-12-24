# Meters for the players in a crowd

## Why

- The rules for a crowd (`game/client-view/crowd`) choose the nearest viewers of each player of a crowd every 2 s. How many players are in a crowd, and how often a choice changes anything, nobody can see on a running server, and
  whether a cheaper choice is worth it depends on it ([#822](https://github.com/l2nx/nx-l2/issues/822)).

## What Changes

- Three meters: `l2nx.replication.crowd.players` (how many players are in a crowd, counted every 500 ms), `l2nx.replication.crowd.same` (choices that changed nobody) and `l2nx.replication.crowd.changed` (how many viewers a
  choice has changed, without those that changed nobody).

## Impact

- **Players:** none.
- **Code:** `Viewers`, `Crowd`, `CrowdReplication`, `ReplicationMetrics`.
- **Data, API, other repositories:** none.

## Out of scope

- What the rules cost and a cheaper choice: [#822](https://github.com/l2nx/nx-l2/issues/822).
