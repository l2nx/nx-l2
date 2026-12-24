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
  when the client reports `Appearing`, or after two minutes without that answer (`TeleportWatchdogTimeout`): nobody sees a
  character in between, so without a limit a silent client would stay out of everybody's reach. Whether the client forgets the objects by itself is not confirmed
  ([#307](https://github.com/l2nx/nx-l2/issues/307)).
- **A character without a client has an empty view** and is nobody's viewer: an offline shop or a character playing
  offline would only cost the broadcasts of a town. It still wakes the monsters around it.
- **The viewers of an object are kept by the event loop of their clients,** in arrays, for the broadcast
  ([spec 008 §6](../008-network.md)). A walk goes group by group, in the order the groups came up.
- **Memory** (computed): view and viewers grow with the square of a crowd. The view is a linked identity set, 16
  bytes per slot under ZGC, which has no compressed references; the viewers take 24 to 32 bytes each, their handles 4 to 6, and the ports of their groups about 20 more once somebody has broadcast to them. 2,000 players who all see each
  other take about 240 MB of a 3 GB heap. An unlinked set for the view would save about 60 MB and lose the deterministic order
  ([execution.md §7.2](execution.md#72-locks-removed-from-game-state-e6)); taken only if a run at 2,000 shows the heap or
  the garbage collector as the limit.
- **A crowd that is sent away vanishes first** (`Parting`, [#569](https://github.com/l2nx/nx-l2/issues/569), [#585](https://github.com/l2nx/nx-l2/issues/585)). One after another each would take itself out of the
  viewers of all the others, and the first of them after a ZGC cycle would pay for reading all those lists. So each gets at once an instance of its own, a number below every real one: all rules of reach compare
  instances already, so nothing passes between it and anybody else, and nobody new sees it. Then come single pieces of `MassWork`: each who leaves drops its viewers, each who stays takes all of them out of its
  viewers and its view, and each who leaves empties its view, gets its instance back and goes. A death or a logout before that turn runs it first. Whatever the client asks for
  meanwhile stays in the queue of its session (`Session.hold`), and what falls from the player lies in the instance it came from.
- **A crowd fills a view in turns** (`ViewFilling`, capability `client-view-crowd`). A client over 100 new characters in 50 ms waits in one queue
  for all clients, in the replication phase with a budget of its own. A turn asks the world for the nearest it has not in view,
  so there is no list of who is owed to whom and nobody is forgotten or shown after leaving. One search (0.14 ms among 2,500, JMH) finds the
  next 400 and serves up to 16 turns. The turns of one interval are gathered by shown character, so each is written once for all its new
  viewers: 500 who arrive together are 500 frames in an interval, not 250,000. The budget is in bytes as the last interval had them.
  Rejected: players per tick, since those who wait are in no world, and one arrival among 2,500 is 1.1 MB, over the limit that
  closes a client.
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

- **One packet for many is serialized once.** `ServerPacket.sendTo` is the only way to share a frame, so no sender can
  forget it; a packet whose content depends on the receiver says so itself (`receiverDependent`). View events share
  frames the same way through `Audience.emit` ([spec 008 §6](../008-network.md#6-outbound-path)).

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
| speech, `NpcSpoke` through `Npc.say`, dice                 | players in the adjacent cells or in range, also when the speaker is hidden; shout and trade may go by map region |
| zone, instance, GM and server-wide announcements                  | everyone in the zone, the instance, the GMs or online                                                            |

### 3.1 Changed state

- **One entry point:** `Replication.markChanged(creature, change)`, world loop only. It sets a flag on the creature and
  sends nothing; marking again before the send costs nothing and sends once. The code that changes the state marks it,
  and E7's recalculation of stats in the side-effect phase does so too. The inventory marks every change of
  equipment itself, so code that takes an item off a player needs no refresh of its own.

| Change          | Sent                                             | To                                                                                                                                  |
| --------------- | ------------------------------------------------ | ----------------------------------------------------------------------------------------------------------------------------------- |
| `STATUS`        | HP, MP, CP of a player; HP of anyone else        | a player itself, its party, duel and olympiad windows; who targets an NPC or a summon; the owner of a summon                          |
| `MOVEMENT`      | where a player or its summon walks to, or that it stands | the viewers; the player itself, for its summon too, has every event at once                                                   |
| `TARGET`        | whom a player has selected, or nobody            | the viewers; whoever is selected learns it at once                                                                                    |
| `SPEED`         | attack and cast speed                            | the viewers; `APPEARANCE` covers it                                                                                                 |
| `APPEARANCE`    | what others see of it, relation where it changed | the viewers                                                                                                                         |
| `RELATION_TO_VIEWERS` | what a player is to each of its viewers, where it changed | the viewers; `APPEARANCE` covers it                                                                                      |
| `OWN_STATE`     | a player's own full state                        | the player                                                                                                                          |
| `EFFECTS`       | effect icons                                     | the player, its party, the observers of an olympiad match; for a summon its owner and the party                                     |
| `PARTY_EFFECTS` | effect icons                                     | the same without the player; `EFFECTS` covers it                                                                                    |
| `RELATIONS`     | what every player in its view is to a player     | the player alone; marked for many at once, a siege that begins or ends                                                              |

- **Queues (`ReplicationLane`), served in this order:** changes for a few (`STATUS`, `OWN_STATE`, `EFFECTS`,
  `PARTY_EFFECTS`), the movement and the target of players and the movement of their summons, and looks for every viewer (`APPEARANCE`, `SPEED`), then the relations. An appearance in a siege
  costs about 3 ms of the loop, and 2,000 of them in one queue would hold everybody's HP and steps for seconds. The HP of a
  door goes to all its viewers, so a door marks its appearance.
- **The last queue, `RELATIONS`,** serves viewers and not the shown: a siege that begins changes what 2,500 players are to each other, 6.25 million answers. One packet for each took
  1.3 µs with its answer, 8 s of the loop in one pass (measured, JMH); the answer alone takes 180 ns. So each client is told in its turn, all changed answers in one go, in packets of up to 400 (8 KB). Twenty clients in
  50 ms, however many passes that is, are at most 1 MB, 20 MB/s, and a fifth of the loop; the last of 2,500 waits about 6 s. It comes after the other queues, so nobody's HP waits for it, with a budget of its own once in an interval, or a fight would leave it nothing. The present target of each is told in the next pass, a newly selected one at the click (`Targets.show`): an attack by an old answer costs karma.
  Rejected: telling far viewers later, as their looks: whom one may attack is shown at any distance (`client-view-crowd`).
- **When:** a throttle with a leading edge, per creature and queue. If the interval of the queue (`l2nx.replication.interval`,
  50 ms by default, [#42](https://github.com/l2nx/nx-l2/issues/42); for the viewers `appearance-interval`, 100 ms, since
  the appearance is the largest packet and goes to the most clients; for movement `movement-interval`, 100 ms) has passed since the last send, the change leaves
  in the replication phase of the same pass; otherwise it waits until the interval has passed. So a first hit or a single
  buff has no delay, and a creature under fire still sends at most once per interval. The send waits for the
  replication phase, since stats are final only after the side effects. While a creature waits, one loop timer at the
  earliest due time wakes the loop. Rejected: a fixed 50 ms grid (up to 50 ms of delay on a single change, and the client
  takes the speed of its cast animation from its own state); every pass (under load passes follow each other within
  milliseconds, [execution.md §1](execution.md#1-partition-loop)); a timer per creature and kind.
- **Kinds of one queue share the interval** of a creature: a first step within 100 ms after a new target reaches the viewers when that time is over.
- **What waits goes before the next thing the viewers see of the same creature** (`Replication.sendMovement`): a hit or a cast behind a
  waiting stop would lose its animation, and one before a waiting target would fall on the target before.
- **A pass has a budget** (`pass-budget`, 10 ms) for all queues together: a siege that starts changes thousands of
  appearances at once, each for thousands of viewers. What does not fit waits for a pass one millisecond later, after
  the input that came meanwhile. A creature leaves its queue with its send and joins the end when it changes again, and
  each queue sends at least one creature per pass, so none is starved. Meters, by `lane` (`few`, `movement`, `viewers`, `relations`):
  `l2nx.replication.waiting` (creatures) and `l2nx.replication.wait` (the longest wait of a pass, its interval included).
- **Order:** within a queue, creatures in the order they were marked, over a copy; a mark set while sending waits for its
  interval, or goes in the same pass when it falls into the queue served next. A creature that fails is logged and costs only its own send.
- **What each kind of creature sends** is not in `Player` and `Creature` but behind `StateSender`, implemented by the p267 adapter
  (`P267StatePackets`); the view events of P3 replace it.
- **HP before the event that depends on it:** `Die` and `Revive` first send a pending `STATUS`, so no client shows a
  corpse with HP left or a revived character with none. Only the HP: the appearance already shows the death, and in
  front of `Die` it would take the fall away. No other event does: an attack that flushed the HP would undo the
  coalescing in the fight, where it matters most. A faked death and the death shown on entering the world change no
  HP. A spawn carries the state of its moment, and a mark still pending repeats it at most once.
- **The movement of a player** goes to its own client with every order, at once. The viewers get the last event when the
  interval is over: with a key held down a client orders 10 to 20 times a second, and each order would go to thousands.
  They walk its copy toward the goal meanwhile. The event itself waits, not a flag, so that a way toward somebody stays one. A
  corrected place goes after a way that waits, or not at all while the player walks: the way starts from the place of its
  moment. Anything else the viewers get of the player sends a waiting movement first, since a stop behind a hit or a cast
  would end the animation. The movement of a summon is told the same way. Its owner is one of its viewers and gets the last event of an interval again, since
  viewers of one event loop share a frame. Monsters and vehicles get their orders from the server and send at once.
- **The arrival of a player is not sent.** Every client has the goal since the player set out and walks its copy there:
  with a real client the copy stands at the goal also after a haste or a slow on the way. A walk toward somebody still
  ends with a stop. Monsters, summons and vehicles repeat their way at the goal; whether a client needs that is not
  looked at yet.
- **A movement does not send a waiting appearance first.** The client moves an object at the speed it was last shown, so
  a haste that comes with the first step shows for up to an interval too slow, about 3 units of way at 100 ms. Rejected: sending
  it ahead, as `Die` does with the HP. An appearance costs about 3 ms of the loop for 2,000 viewers, and 500
  players who start to run in one pass would hold everybody's HP and input for 1.5 s (computed), past the interval and the budget.
  The player itself waits for nobody else's interval: its speed is in `OWN_STATE`. Running and walking go at once, in a
  small packet of their own. Not confirmed on a real client yet: that it applies a new speed to an object already
  on its way ([#363](https://github.com/l2nx/nx-l2/issues/363)); if not, the movement is sent again after the speed.
- **A summon** sends its arrival at once, since the packet carries the animation; its icons follow its status, whose
  packet wipes them on the client.
- **Leaving the world** needs no clean-up: a creature without viewers sends to no one, and a player's own state still
  has to reach it during a teleport.
- **At once, not marked:**
  - the first full state while entering the world, which the client needs before anything else; a character still being
    selected marks none;
  - a whole object shown again (`broadcastInfo`), as a spawn;
  - the lines of `StatusUpdate` that answer an action: items, load, money, the MP and HP a cast costs, the new maxima
    of a level, the HP of a target just selected.
- **Not moved:** the overload and expertise refresh behind `updateAndBroadcastStatus` recalculates and does not
  send; it keeps its timer until E7 takes the recalculation.

**What libraries and engines already do, and what stays ours:**

- The rule itself is standard: it is [`throttleLatest`](https://reactivex.io/documentation/operators/throttlelatest.html) of
  ReactiveX (the first item at once, then the latest one per timeout). The operator is not used: it is one subscription
  with a timer of a scheduler per stream, by default on the computation threads, so thousands of creatures would each
  hold several, and it knows neither the pass phases nor "send now, before `Die`". What stays ours is a flag set per
  creature and one loop timer.
- Unreal Engine replicates by the same pair: a poll frequency per object and
  [`ForceNetUpdate`](https://dev.epicgames.com/documentation/unreal-engine/API/Runtime/IrisCore/UReplicationSystem/ForceNetUpdate)
  for a change that must not wait. It is no library for a JVM server and serves its own client.
- Netty merges flushes, not state: `FlushConsolidationHandler` would still write every HP packet. The hand-off of
  [§6](#6-network-hand-off) already wakes each event loop once per pass.

What it costs: the time of the last send per creature and a check of the waiting creatures in each pass.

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
  than the world loop wakes at once ([#194](https://github.com/l2nx/nx-l2/issues/194)). Serialization,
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
