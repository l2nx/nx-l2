# Combat is owned by its slices and reaches both protocols

## Why

- A player with the client of protocol 557 cannot hit, die properly or cast: every packet of combat is still written for protocol 267 only.
- The state of a fight lies in about 36 fields and 155 methods of `Creature` and `Player` ([#348](https://github.com/l2nx/nx-l2/issues/348)), and the end of a cast is found out in several places. From this come known defects: a side cast
  stops an attack or a walk ([#439](https://github.com/l2nx/nx-l2/issues/439), [#484](https://github.com/l2nx/nx-l2/issues/484)), an item skill that waits starts after a stun or death ([#443](https://github.com/l2nx/nx-l2/issues/443)).

## What Changes

- Hits, attack stance, shots, death, return to a restart point, resurrection, casts, cooldowns and the icons of own effects are told as events and asked for by commands. Both protocols map them.
- Combat state moves into components of the slices `combat` and `skill`.
- Every death ends the cast at once, before items drop and effects are taken. Today a death by damage does; one by a script or a game master leaves the cast running to its next phase.
- A side cast stops neither an attack nor a walk.
- An item skill no longer waits for another one: without a cast time it works at once, with one it is refused before the item is spent.
- The server acts on a restart point only if it offered it, and on an answer only once, to the question it asked and in time.

## Impact

- **Code:** `combat`, `skill`, `Creature`, `Player`, `ai`, the combat packets of 267, one overload in `replication`.
- **Players:** the last four bullets; for protocol 267 every other byte stays as it is.
- **Data, API, other repositories:** none; the database is not touched.

## Out of scope

- HP of a target, appearance and spawn of creatures: they belong to the replication of state.
- The party window with its icons.
- The action bar: sitting, orders to a pet or a servitor.
- What a monster decides: whom it fights and with which skill.
- Damage formulas and the choice of targets of a skill.
