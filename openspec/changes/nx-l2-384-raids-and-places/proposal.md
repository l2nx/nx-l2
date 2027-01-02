# Raids and places of the open world on the script API

## Why

Six more scripts of `ai/areas` still extend the old `Quest` classes (l2nx/nx-l2#384). What they are is hard to see:

- `FourSepulchers` keeps four runs side by side in static maps, and what a room is stands in five tables that belong together by a number. Up to 60 NPCs appear in one pass of the world loop.
- `AndreasVanHalter` and `Venom` keep their fight in fields of the script: the boss, his helpers, whom he has noticed, what the siege is at.
- `PrimevalIsle` waits for a word that is never told to it: the rage of a wounded tyrannosaur stands in the code and in the data, and no player has ever met it.
- `TullyWorkshop` is one class of 1,250 lines for three things: the ways and floors of the citadel, what Tully leaves behind when he dies, and the doors around Darion on the roof.
- `Venom` and `EilhalderVonHellmann` are the last listeners of three old events: the begin and the end of a siege, and nightfall.

## What Changes

- `FourSepulchers`, `AndreasVanHalter`, `Venom`, `EilhalderVonHellmann`, `PrimevalIsle` and `TullyWorkshop` are rewritten under their names as `Script` (design §3 to §8).
- Out of `TullyWorkshop` come two scripts of their own: `SteelCitadelRoof` and `TullyDetonator` (design §8).
- Three facts take the place of the three old events: `DayNightChanged`, `CastleSiegeBegan`, `CastleSiegeEnded` (design §2).
- Four services get one method each or take one kind more (design §2).
- Rooms full of monsters appear a few in each pass.

Chances, numbers, places, lines and times stay as they are, but for the repairs of design §9. The three that change most:

- **The Primeval Isle:** a tyrannosaur goes berserk at 60 % of its HP and again, stronger, at 30 %, and uses its skills more often then (design §7). Before, it fought on as at full HP.
- **The roof of the Steel Citadel:** the doors around Darion move also when he appears or dies while the crystal pillar is away. Before, they stayed as they were.
- **The Four Sepulchers:** the kill of a shadow of Halisha that was led out of its tomb brings the Treasure Chests and the ghost that leads out. Before, it brought nothing.

## Impact

- **Code:** `chronicles/high-five/scripts` (`ai/areas`), `chronicles/high-five/server` (`Movements`, `Death`, `Items`, `Speech`, `period`, `siege`, `Siege`, `GameTimeTaskManager`; three
  events and four methods of `Quest` go).
- **Data:** 16 effect zones of the Four Sepulchers get an id, the crystal pillar of the citadel stands in the spawn data, 23 pages of Tully move into the folder of `TullyDetonator`. No new
  file format.
- **API, database, other repositories:** none. The stored status of Venom keeps its name.

## Out of scope

- The town of the natives (`UrbanArea`), the last script `HellboundLoader` starts then: it has a change of its own.
- `Q00620_FourGoblets`, `AltarGatekeeper`, `Sailren`, `ElrokiTeleporters`, `TowerOfNaia` and `CoreNaia`: they are on the script API already and are used as they are.
- Any other change of the game: it gets an issue of its own.
