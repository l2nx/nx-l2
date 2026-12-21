# 003 — Engine core: replication

How simulation results reach clients. Part of [spec 003](spec.md).

A Lineage 2 client does not take world snapshots. It learns objects through spawn packets (`CharInfo`, `NpcInfo`,
`SpawnItem`, ...), forgets them through `DeleteObject`, and between the two receives events: movement
(`MoveToLocation`), attacks, casts, status updates. Replication is therefore an exact mirror of what each client
knows, plus the routing of events to the clients that know the object.

## 1. Client view

- **Each player keeps the set of objects spawned on its client** (`ClientView`), and each object keeps the players that
  see it, its viewers. Both sides change in one place, so a client neither keeps a phantom object nor misses one, and
  a broadcast reads the viewers instead of scanning regions.
- **The view changes at the moment the world changes:** spawn, decay, region switch, instance change, visibility
  change. The spawn is therefore queued before any event about the object, and legacy packets need no buffering or
  reordering. Nothing reaches a socket earlier for it: the flush phase wakes the event loops once per pass
  ([§6](#6-network-hand-off)). Rejected: a diff in the replication phase, which has to hold back every packet of the
  pass and sort it behind the spawns.
- **A character that teleports leaves every view and empties its own,** with a despawn per object; the view fills again
  when the client reports `Appearing`. Whether the client forgets the objects by itself is not confirmed
  ([#307](https://github.com/l2nx/nx-l2/issues/307)).
- **Whatever changes who may see an object says so** (`World.updateVisibility`): the view does not ask again on each
  packet.

## 2. Visibility grid

- **`WorldRegion` is the grid:** uniform cells of 2,048 units, an object is visible in its own and the adjacent cells.
  Visibility is computed again only for an object that changes its cell. Rejected: a second grid beside the regions
  with its own cell size, two structures with the same content.

## 3. Outgoing events

- **Occurrences** (attack, cast, movement, social action) go to the viewers when they happen, in order. There is no
  outbox per entity: the outbound queue of the session already is that buffer. The receivers are copied before the
  walk, and one that stopped being a viewer meanwhile is skipped.
- **State** (HP, MP and CP, appearance, a player's own stats) is to be marked as changed and sent by the replication
  phase, the latest value once per interval; today per-player timers of 50 and 100 ms still do it. Not once per
  pass: under load passes follow each other within milliseconds, so that would send more than the timers do.
- **Events, not packets:** each session's `ClientPort` hands an event to the protocol adapter, which maps it to
  packets ([spec 008 §8](../008-network.md#8-ports-and-protocol-adapters)). Legacy packets go to the same viewers in
  the same order until their family moves.

**Not routed by viewers,** because the receivers are chosen by something else than sight:

| Traffic                                        | Receivers                                          |
| ---------------------------------------------- | -------------------------------------------------- |
| party, clan, alliance and duel windows         | the members                                        |
| HP of the selected target                      | the players that target it (status listeners)      |
| olympiad fights                                | the spectators of the stadium zone                 |
| boats and airships                             | players near the points of the route               |
| speech, NPC lines, dice                        | players in range, also when the speaker is hidden  |
| zone, instance and server-wide announcements   | everyone in the zone, the instance or online       |

## 4. Event classes

| Class              | Examples                                                                  | Rule                          |
| ------------------ | ------------------------------------------------------------------------- | ----------------------------- |
| critical, ordered  | spawn, despawn, own state, damage to self, movement echo, system messages | always sent, in order         |
| coalescable state  | HP / MP / CP of others, stats, appearance                                 | latest value per interval     |
| droppable cosmetic | social actions and visual effects of distant objects                      | may be dropped under a budget |

## 5. Priority and budgets

Built only when a siege run shows the network channel as the bottleneck ([#262](https://github.com/l2nx/nx-l2/issues/262)):
these mechanisms come from engines that replicate hundreds of actors many times a second, and the gain measured so far
came from one serialization per broadcast ([#194](https://github.com/l2nx/nx-l2/issues/194)).

- **Byte budget per connection per pass,** configurable, default 32 KB. Bytes exist only after the adapter maps an
  event, so the phase orders a session's events by class and priority, the adapter maps and serializes them in that
  order, and the budget cuts after serialization: critical events are never cut; coalescable state of low-priority
  objects is sent less often; cosmetic events are dropped first.
- **Priority:** own target, own party, whoever attacks the player, then by distance. This is what keeps a siege with
  hundreds of players inside the network budget.

## 6. Network hand-off

- **The hand-off wakes per event loop, not per connection:** drains queued during the pass wait in their event
  loops' queues without a wake-up, and the flush phase wakes each such event loop once; a send from a thread other
  than the world loop wakes at once ([#194](https://github.com/l2nx/nx-l2/issues/194)). Serialization per session,
  encryption on the IO thread, the drain batch and buffer ownership are
  [spec 008 §6](../008-network.md#6-outbound-path).

## 7. Movement contract

Taken from the measured client behaviour recorded in the `nx-physics` repository (its `docs/specs`, specs 001–008:
click and keyboard movement, follow, validation cadence, start ramp, divergence):

- every accepted movement request is answered (silence lets the client simulate on its own);
- repeated echoes are deduplicated (about 200 ms), or the client shakes;
- observers see others only through `MoveToLocation`;
- a running client ignores `ValidateLocation`; correction goes through the move target.

## 8. Placement

Replication is a phase inside the process. Moving it with the client wire into a separate process is the edge
gateway ([#4](https://github.com/l2nx/nx-l2/issues/4)), taken only if profiles of sieges show the phase does not
fit the partition's budget.
