# A ship is no creature

## Why

- `Vehicle` extends `Creature` and switches most of it off: two AI classes of empty methods, 50,000 HP nobody can hurt, stats, effects, weapons and a template of thirty numbers. What a ship needs of it is a place, a speed and a step along a straight line.
- The other client sees no ship at all: everything about them is written as packets of High Five.
- Who is on board is kept twice, by the player and by the ship, and the two agree only when the fare is paid. So the ferry walks over all players of the server at each departure.
- A full ship puts everybody ashore in one pass of the world.

## What Changes

- `Vehicle` is one final class on `WorldObject`. What a ship may do, its routes, docks and licences are in the slice `vehicle`. `Boat`, `AirShip` and `ControllableAirShip` become data: its kind and the components `Voyage`, `Passengers` and `Helm`.
- A ship has a movement of its own: its place follows from the game time since the leg began. A pass that comes late puts it where it has to be, and every point of the way that does something (a dock, an announcement, a teleport) is still carried out, in order and once.
- A player on board holds the handle of the ship and its place on the deck (`Aboard`); `Player` loses the two fields and their methods.
- A full ship puts its passengers ashore in portions. Whoever waits for its turn is on board by every rule, and the ship does not leave before the last one has gone.
- Commands and view events of ships, for both clients.
- The fuel of a clan airship lives in its licence and is saved with it (#638).
- A clan does not pay again for the airship it lost with the server, and passengers come back ashore (#705).

## Impact

- **Specs:** new capability `game/world/vehicle`.
- **Code:** the slice `vehicle`, the two managers, ten scripts, the packets of ships, `Player`, movement.
- **Players with the High Five client:** the same ways, times and packets, but for the fuel and what is listed in tasks, section 3.
- **Players with the other client:** ships appear.
- **Data:** the row of a licence gets a column, whether its summon is paid (#705); no NPC, item or skill changes.

## Out of scope

- A cannon of the airship: the client has the items, nothing in the data uses them.
- The walk over all players for the announcements of the ports (#342).
