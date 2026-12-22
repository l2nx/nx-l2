## Why

The map of the client and its compass were High Five packets, built in the client packets, in items, in a static object and in `Player`. A 557 client could not open the map and did not learn where fighting is allowed.

## What Changes

- Slice `residence`: who owns the castles, fortresses and clan halls, the map of a fortress under siege, the entrances of the seeds; a command and an event for each question of the map.
- Slice `cursedweapon`: which there are and where they are. Slice `sevensigns`: opens the map, which shows the period.
- `message`: `MapShown`, `TownMapShown`, `SurroundingsShown`. The compass leaves `Player` for `Compass` in `world`.
- **Players:** a 557 client gets the map and the compass. For High Five every byte stays with the configuration of the datapack.

Out of scope: the mark of Hellbound on the small map, dominion wars, the seeds of the manor.

## Impact

- Eight client packets and the field `lastCompassZone` of `Player` are gone; `CastleManager`, `FortManager`, `ClanHallTable` and `CursedWeaponsManager` stay where they are.
