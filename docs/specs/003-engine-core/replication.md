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

- **`WorldRegion` is the grid:** uniform cells of 2,048 × 2,048 units and 2,000 in height, an object is visible in its
  own and the adjacent cells. A move costs a visibility check only when it changes the cell. Rejected: a second grid beside the regions
  with its own cell size, two structures with the same content.

## 3. Outgoing events

- **Occurrences** (attack, cast, movement, social action) go to the viewers when they happen, in order. There is no
  outbox per entity: the outbound queue of the session already is that buffer. The receivers are copied before the
  walk, and one that stopped being a viewer meanwhile is skipped.
- **State** (HP, appearance, own stats and the like) is marked as changed and sent by the replication phase, the latest
  value at most once per interval ([§3.1](#31-changed-state)).
- **Events, not packets:** each session's `ClientPort` hands an event to the protocol adapter, which maps it to
  packets ([spec 008 §8](../008-network.md#8-ports-and-protocol-adapters)). Legacy packets go to the same viewers in
  the same order until their family moves.

**Not routed by viewers,** because the receivers are chosen by something else than sight:

| Traffic                                                           | Receivers                                                                                                        |
| ----------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------- |
| party, command channel, clan, alliance and duel windows           | the members                                                                                                      |
| HP of a selected NPC or summon                                    | the players that target it (status listeners)                                                                    |
| olympiad fights                                                   | everyone in the stadium; some packets only the spectators and the opposing side                                  |
| coliseum and siege status, item auction                           | the teams, the registered clans, the bidders                                                                     |
| dock messages and sounds of boats                                 | players near the points of the route; movement of boats and airships goes to viewers                             |
| what a vehicle tells its passengers                               | the passengers                                                                                                   |
| scenes of raid bosses (Antharas, Baium, Beleth), the monster race | everyone in the zone; a client ignores an object it does not have                                                |
| speech, `NpcSay` through `Npc.broadcastSay`, dice                 | players in the adjacent cells or in range, also when the speaker is hidden; shout and trade may go by map region |
| zone, instance, GM and server-wide announcements                  | everyone in the zone, the instance, the GMs or online                                                            |

### 3.1 Changed state

Design of the second piece of E8 ([#307](https://github.com/l2nx/nx-l2/issues/307)), not built yet. Until then a player's
status and appearance wait on timers of their own (50 and 100 ms), a summon's on one of 50 ms, and the rest goes at once.

- **One entry point:** `Replication.markChanged(creature, change)`, world loop only. It sets a flag on the creature and
  sends nothing; marking again before the send costs nothing and sends once. The code that changes the state marks it,
  and E7's recalculation of stats in the side-effect phase does so too.

| Change       | Sent                                                | To                                                              |
| ------------ | --------------------------------------------------- | --------------------------------------------------------------- |
| `STATUS`     | HP, MP, CP                                          | itself, who targets it, party, duel and olympiad windows        |
| `SPEED`      | attack and cast speed                               | the viewers; covered by `APPEARANCE` when both are marked       |
| `APPEARANCE` | what others see of it, relation where it changed    | the viewers                                                     |
| `OWN_STATE`  | a player's own full state                           | the player                                                      |
| `EFFECTS`    | effect icons                                        | the player, party and olympiad windows                          |

- **When:** a throttle with a leading edge, one rule for every kind. If the interval (`l2nx.replication.interval`, 50 ms
  by default, [#42](https://github.com/l2nx/nx-l2/issues/42)) has passed since the creature's last send, the change leaves
  in the replication phase of the same pass; otherwise it waits until the interval has passed. So a first hit or a single
  buff has no delay, and a creature under fire still sends at most once per interval. The send waits for the
  replication phase, since stats are final only after the side effects. While a creature waits, one loop timer at the
  earliest due time wakes the loop. Rejected: a fixed 50 ms grid (up to 50 ms of delay on a single change, and the
  client takes the speed of its cast animation from its own state); every pass (more packets than the timers of today,
  §3); a timer per creature and kind, as today.
- **Order:** creatures in the order they were first marked, over a copy; a mark set while sending waits for its
  interval. A creature that fails is logged and costs only its own send.
- **State before the event that depends on it:** `Die` and `Revive` first send what the creature has pending, so no
  client shows a corpse with HP left or a revived character with none. No other event does: an attack that flushed the
  HP would undo the coalescing in the fight, where it matters most. A spawn carries the state of its moment, and a
  mark still pending repeats it at most once.
- **Leaving the world** needs no clean-up: a creature without viewers sends to no one, and a player's own state still
  has to reach it during a teleport.
- **At once, not marked:** the first full state while entering the world, which the client needs before anything else;
  the item, load and money lines of `StatusUpdate`, which answer an action.
- **Not moved:** the overload and expertise refresh behind `updateAndBroadcastStatus` recalculates and does not
  send; it keeps its timer until E7 takes the recalculation.

What it costs: the time of the last send per creature and a check of the waiting creatures in each pass. What proves it:
the timers of `Player` and `Summon` that only send are gone; tests cover the first hit in its own pass, ten hits within
an interval as two sends with the latest value, `Die` and `Revive` after the pending HP, marks set while sending, a
failing creature, and the whole teleport (an empty view until `Appearing`, then every object once); `load-crowd-pvp`
before and after shows no more frames and no higher pass p99.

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

- every movement request, accepted or refused, is answered (silence lets the client simulate on its own);
- repeated echoes are deduplicated (about 200 ms), or the client shakes;
- observers see others only through `MoveToLocation`;
- a running client ignores `ValidateLocation`; correction goes through the move target.

## 8. Placement

Replication is a phase inside the process. Moving it with the client wire into a separate process is the edge
gateway ([#4](https://github.com/l2nx/nx-l2/issues/4)), taken only if profiles of sieges show the phase does not
fit the partition's budget.
