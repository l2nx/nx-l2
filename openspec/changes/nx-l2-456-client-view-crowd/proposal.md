# What a client sees of a crowd

## Why

At most 2,500 players are expected in one place: an epic boss, a siege, another mass event. Everybody sees everybody there, so what is sent grows with the square of the
crowd: by calculation about 263 MB/s and 10.4 cores for 2,500 players. That is more than a gigabit link carries and nearly the whole server.

Most of it draws fights between strangers. In a measured crowd of 1,000 hits, casts, turns and target selections are 83% of the packets, and appearances another 7%. Nobody
can follow 2,500 fighters, and the client of High Five itself has a slider for how many characters it draws: 10 to 400, or no limit.

## What Changes

- Around a player that more than 400 clients see, only the 400 nearest viewers get everything.
- A viewer further away no longer gets the hits, casts, turns and target selections of that player, unless they concern the viewer.
- It gets the appearance and the run speed of that player when it comes near or selects them, not at every change.
- Below 400 viewers nothing changes. Who hits whom, for how much and what may be targeted does not change anywhere: the server decides that on its own state.

## Impact

- **Code:** `replication` of the High Five server; both client protocols. The rules are one table, the numbers are settings `l2nx.replication.crowd.*`.
- **Players:** a stranger far away in a crowd stands in combat stance and does not swing, may wear the equipment of a while ago, and may jerk a little after its speed has
  changed on the way.
- **Load, by calculation:** 54 MB/s and 2.5 cores for a crowd that keeps its places, about 90 MB/s and 2.9 cores for one that mixes.
  Movement comes on top and stays visible to everybody: about 109 MB/s and 7 cores when everybody walks every 4 s, a guess the load run has to check.
- **Data, API, other repositories:** none.

## Out of scope

- **NPCs, an epic boss included.** They are always shown whole: one boss is no crowd, and everybody watches it.
- **Which objects a client knows.** Nobody disappears because of a crowd; a player far away stays visible, can be selected and attacked.
- **Chat, system messages, the windows of a party or a clan.** They are not sent by sight.
- **Hiding other players on the wish of one client.** Its own slider does that.
