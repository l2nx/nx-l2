# 003 — Engine core: replication

How simulation results reach clients. Part of [spec 003](spec.md).

A Lineage 2 client takes no world snapshots. It learns objects through spawn packets, forgets them through
`DeleteObject`, and receives events in between. Replication is therefore an exact mirror of what each client knows, plus
the routing of events to the clients that know the object.

## 1. Client view

- **Each player keeps the objects spawned on its client** (`ClientView`), each object its viewers, changed together in
  one place: no phantom, no missing object, and a broadcast scans no regions.
- **The view changes at the moment the world changes,** so a spawn is queued before any event about the object. Nothing
  reaches a socket earlier for it ([§6](#6-network-hand-off)). Rejected: a diff in the replication phase, which would
  hold back every packet of the pass and sort it behind the spawns.
- **Whatever changes who may see an object says so** (`World.updateVisibility`); the view does not ask again on each
  packet.
- **A character that teleports leaves every view and empties its own** until the client reports `Appearing`, or for two
  minutes (`TeleportWatchdogTimeout`): without a limit a silent client would stay out of everybody's reach. Whether the
  client forgets the objects by itself is not confirmed ([#307](https://github.com/l2nx/nx-l2/issues/307)).
- **A character without a client has an empty view** and is nobody's viewer, but it still wakes the monsters around it.
- **Memory grows with the square of a crowd** (computed): 2,000 players who all see each other take about 240 MB of a 3
  GB heap. An unlinked set would save 60 MB and lose the deterministic order
  ([execution.md §7.2](execution.md#72-locks-removed-from-game-state-e6)); taken only if a run shows the heap as the
  limit. The viewers lie in arrays by event loop ([spec 008 §6](../008-network.md)).
- **More than 16 viewers are also a row of bits,** one for the number of each view
  ([#695](https://github.com/l2nx/nx-l2/issues/695)). Who sees at least one of 2,500 is asked when a siege begins: read
  one by one that is 6.25 million viewers, half a second in one pass. Only a crowd had such a row, and it begins up to
  2 s after its viewers have come. Rejected: a crowd at once, since it was prepared by the same walk.
- **The tables of two views do not grow together** (`ViewTables`, [#830](https://github.com/l2nx/nx-l2/issues/830)). In a
  crowd all views have the same size, so with one load factor the 769th in a place made the tables of the other 768 grow
  in one pass: 20 to 60 ms among 1,000, and 70 to 148 ms for the 1,537th of 2,500 (the tables alone, outside a server).
  The load factor of a view follows from the id of its player, between 0.5 and 0.75, so only a few grow at an arrival:
  up to 1.2 and 2.7 ms in those two crowds, the tables alone. They shrink in pieces of `MassWork`. Rejected: the largest
  size from the start, about 100 KB for every player who stands alone.
- **A crowd that is sent away vanishes first** (`Parting`, [#569](https://github.com/l2nx/nx-l2/issues/569),
  [#585](https://github.com/l2nx/nx-l2/issues/585)). One after another each would take itself out of the lists of all
  the others. So each gets at once an instance of its own, a number below every real one: every rule of reach compares
  instances already, so nothing passes between it and anybody else. The lists are emptied in pieces of `MassWork`. A
  death or a logout before that turn runs it first; the client's input waits (`Session.hold`), and what falls from the
  player lies in the instance it came from.
- **Who leaves the game leaves the lists of its viewers in pieces** (`ClientView.close`,
  [#706](https://github.com/l2nx/nx-l2/issues/706)): 500 at once, the rest by `MassWork`. One player in a crowd stands
  in thousands of lists, each elsewhere in memory, and the wait for them held the world up to 44 ms. Its own view is
  empty at once, so it is told nothing more, and nobody who asks for viewers finds it. The number of its view is given
  back after the last list, or another client would get what was meant for it; a restart is answered then too. Among
  2,500 with servitors the first exit after a start takes 21 to 24 ms, later ones 8, and with all at once no pass is
  over 20 ms. The last one is gone 4 to 9 s later than before.
- **A crowd fills a view in turns** (`ViewFilling`, capability `game/client-view/crowd`): a client over 100 new characters in
  50 ms waits in one queue for all clients, with a budget of its own. A turn asks the world for the nearest not in view,
  so there is no list of who is owed to whom, and nobody is forgotten. The turns of an interval are gathered by shown
  character: 500 who arrive together are 500 frames, not 250,000. Rejected: players per tick, since those who wait are
  in no world, and one arrival among 2,500 is 1.1 MB, over the limit that closes a client.

## 2. Visibility grid

**`WorldRegion` is the grid:** cells of 2,048 × 2,048 units and 2,000 in height, an object is visible in its own and the
adjacent ones. A move costs a check only when it changes the cell. Rejected: a second grid with its own cell size, two
structures with the same content.

## 3. Outgoing events

- **Occurrences** (attack, cast, movement, social action) go to the viewers when they happen, in order. No outbox per
  entity: the queue of the session is that buffer.
- **State** (HP, appearance, own stats) is marked as changed and sent by the replication phase, the latest value once
  per interval ([§3.1](#31-changed-state)).
- **Events, not packets:** the `ClientPort` of a session hands an event to the protocol adapter
  ([spec 008 §8](../008-network.md#8-ports-and-protocol-adapters)).
- **One packet for many is serialized once.** `Audience.emit` is the only way to share a frame, so no
  sender can forget it; content that depends on the receiver says so itself
  ([spec 008 §6](../008-network.md#6-outbound-path)).

**Not routed by viewers,** because the receivers are chosen by something else than sight:

| Traffic | Receivers |
| --- | --- |
| party, command channel, clan, alliance and duel windows | the members |
| HP of a selected NPC or summon | the players that target it |
| olympiad fights | everyone in the stadium; some packets only the spectators and the opposing side |
| coliseum and siege status, item auction | the teams, the registered clans, the bidders |
| dock messages and sounds of boats | players near the points of the route |
| what a vehicle tells its passengers | the passengers |
| scenes of raid bosses (Antharas, Baium, Beleth), the monster race | everyone in the zone; a client ignores an object it does not have |
| speech, `Npc.say`, dice | players in the adjacent cells or in range, also when the speaker is hidden; shout and trade may go by map region |
| zone, instance, GM and server-wide announcements | everyone in the zone, the instance, the GMs or online |

### 3.1 Changed state

**One entry point:** `Replication.markChanged(creature, change)`. It sets a flag and sends nothing. The code that
changes the state marks it; the inventory marks every change of equipment itself.

| Change | Sent | To |
| --- | --- | --- |
| `STATUS` | HP, MP, CP of a player; HP of anyone else | a player itself, its party, duel and olympiad windows; who targets an NPC or a summon; the owner of a summon |
| `MOVEMENT` | where a player or its summon walks to, or that it stands | the viewers; the player itself, for its summon too, has every event at once |
| `TARGET` | whom a player has selected, or nobody | the viewers; whoever is selected learns it at once |
| `SPEED` | attack and cast speed | the viewers; `APPEARANCE` covers it |
| `APPEARANCE` | what others see of it | the viewers |
| `RELATION_TO_VIEWERS` | what a player or a summon is to each of its viewers, where it changed; a summon answers by its own place | the viewers; an appearance asks for no relation, whatever changes one says so itself |
| `OWN_STATE` | a player's own full state | the player |
| `INVENTORY` | the items that differ from what the client shows, with load, slots and adena | the player. The inventory notes a change and it is told once; nobody builds the packet by hand. A worn item that was used up brings the whole list, or the client would leave it in the paperdoll |
| `EFFECTS` | effect icons | the player, its party, the observers of an olympiad match; for a summon its owner and the party |
| `PARTY_EFFECTS` | effect icons | the same without the player; `EFFECTS` covers it |
| `RELATIONS` | what every player and summon in its view is to a player | the player alone; marked for many at once, a siege that begins or ends |

- **A throttle with a leading edge,** per creature and queue ([#42](https://github.com/l2nx/nx-l2/issues/42)): the first
  change leaves in the replication phase of its pass, further ones when the interval is over
  (`l2nx.replication.interval` 50 ms; `movement-interval` 100 ms; `appearance-interval` 100 ms, since the appearance is
  the largest packet and goes to the most clients). So a first hit has no delay, and a creature under fire sends once
  per interval. It is [`throttleLatest`](https://reactivex.io/documentation/operators/throttlelatest.html), and Unreal's
  poll frequency with `ForceNetUpdate`; the operator itself would be a timer per stream and knows no pass phases.
  Rejected: a fixed 50 ms grid, up to 50 ms on a single change; every pass, since under load passes follow within
  milliseconds ([execution.md §1](execution.md#1-partition-loop)); a timer per creature and kind.
- **Four queues (`ReplicationLane`), in this order:** changes for a few (`STATUS`, `OWN_STATE`, `EFFECTS`,
  `PARTY_EFFECTS`), movement and target, looks for every viewer (`APPEARANCE`, `SPEED`), relations. An appearance in a
  siege costs about 3 ms, and 2,000 of them in one queue would hold everybody's HP for seconds. Therefore a door, whose
  HP goes to all viewers, marks its appearance. Kinds of one queue share the interval of a creature.
- **`RELATIONS` serves viewers and not the shown.** A siege that begins is 6.25 million answers among 2,500 players; a
  packet for each took 8 s of the loop in one pass. Each client gets all changed answers in its turn, twenty clients in
  50 ms (20 MB/s at most, a fifth of the loop), so the last of 2,500 waits about 6 s. The present target of each is told in
  the next pass and a newly selected one at the click: an attack by an old answer costs karma. Rejected: telling far
  viewers later, since whom one may attack is shown at any distance.
- **One player is told of 400 at a time,** and the budget of the pass is asked in between. The code of a siege is cold
  when the first one begins: a single player of 2,500 held the loop for 38 ms (measured). A pass that has no time left
  goes on with the same player in the next interval, before the others.
- **Who crosses the border of a zone is marked both ways** (`RelationUpdates.placeChanged`): what a click attacks
  depends on where both stand (arena, siege, peace, no PvP, a boat), and nobody looks different for it. A siege that
  begins or ends around somebody is such a border too. Whoever has selected the other is told in the next pass, the rest
  in turn, so the last of 1,000 who are sent into a town together learns it after 2.5 s (computed).
- **A pass has a budget** (`pass-budget`, 10 ms) for all queues, relations one of their own. What does not fit waits for
  a pass 1 ms later, after the input that came meanwhile. Each queue sends at least one creature per pass, in the order
  they were marked, so none is starved (`l2nx.replication.waiting`, `l2nx.replication.wait`).
- **Players in a crowd and the choices of their viewers are counted** ([#822](https://github.com/l2nx/nx-l2/issues/822)): how many players are in one (`l2nx.replication.crowd.players`), and of the choices of the nearest viewers those that changed nobody
  (`l2nx.replication.crowd.same`) and how many the others changed (`l2nx.replication.crowd.changed`).
- **What waits goes before the next thing the viewers see of the same creature** (`Replication.sendMovement`): a hit or
  a cast behind a waiting stop would lose its animation, one before a waiting target would fall on the target before.
- **`Die` and `Revive` send a pending `STATUS` first,** so no client shows a corpse with HP left. Only the HP: the
  appearance already shows the death and would take the fall away. No other event does: an attack that flushed the HP
  would undo the coalescing where it matters most.
- **The movement of a player goes to its own client at once,** to the viewers the last event of an interval: with a key
  held down a client orders 10 to 20 times a second. The event itself waits, not a flag, so that a way toward somebody
  stays one. A summon likewise; monsters and vehicles send at once, since the server gives their orders.
- **The arrival of a player is not sent:** every client has the goal and walks its copy there, seen on a real client
  also after a haste or a slow. A walk toward somebody ends with a stop. Whether a client needs the repeated goal of
  monsters and vehicles is not looked at yet.
- **A stop is told to the viewers also of somebody who stands already:** it may be the only thing that halts the copy at a viewer.
- **A movement does not send a waiting appearance first,** so a haste that comes with the first step shows for up to an
  interval too slow, about 3 units of way. 500 players who start to run would otherwise hold the loop for 1.5 s
  (computed). Not confirmed on a real client: that it applies a new speed to an object already on its way
  ([#363](https://github.com/l2nx/nx-l2/issues/363)).
- **A summon sends its arrival at once,** since the packet carries the animation, and its icons after its status, whose
  packet wipes them on the client.
- **At once, not marked:** the first full state while entering the world; a whole object shown again; the lines of
  `StatusUpdate` that answer an action (items, load, money, the price of a cast, new maxima, the HP of a target just
  selected).

## 4. Event classes

| Class | Examples | Rule |
| --- | --- | --- |
| critical, ordered | spawn, despawn, own state, damage to self, movement echo, system messages | always sent, in order |
| coalescable state | HP / MP / CP of others, stats, appearance | latest value per interval |

Nothing is dropped. What a client in a crowd is not told at all about a strange player is decided by
[`game/client-view/crowd`](../../../openspec/changes/nx-l2-456-client-view-crowd/specs/game/client-view/crowd/spec.md).

## 5. Priority and budgets

**Who comes first in a crowd** (the nearest, the own party, whoever attacks the player, the own target) is part of
[`game/client-view/crowd`](../../../openspec/changes/nx-l2-456-client-view-crowd/specs/game/client-view/crowd/spec.md). With the 64 nearest
among 400 load bots around a boss those rules cut the traffic from 14.0 to 5.0 MB/s, but hardly the CPU (1.23 to 1.17
cores): each connection is flushed as often as before.

**A byte budget per connection and pass** is built only when a siege run with these rules still shows the network channel
as the bottleneck ([#262](https://github.com/l2nx/nx-l2/issues/262)). It would never cut critical events.

## 6. Network hand-off

**It wakes per event loop, not per connection,** once in the flush phase
([#194](https://github.com/l2nx/nx-l2/issues/194)); a send from another thread wakes at once. The rest is
[spec 008 §6](../008-network.md#6-outbound-path). Netty's `FlushConsolidationHandler` merges flushes, not state.

## 7. Movement contract

Measured client behaviour, recorded in the `nx-physics` repository (its specs 001 to 008):

- every movement request, accepted or refused, is answered (silence lets the client simulate on its own);
- an order to walk that a client was told is carried out by the server or taken back, and no client is told to walk where the
  server does not lead it; the window of an NPC in reach opens where the player stands, the packet only turns it;
- repeated echoes are deduplicated (about 200 ms), or the client shakes;
- observers see others only through `MoveToLocation`;
- a running client ignores `ValidateLocation`; correction goes through the move target.

## 8. Placement

A phase inside the process. The edge gateway ([#4](https://github.com/l2nx/nx-l2/issues/4)) is taken only if profiles of
sieges show that the phase does not fit the partition's budget.
