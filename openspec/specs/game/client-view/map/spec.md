# game/client-view/map Specification

## Purpose

What the map of the client and its compass show a player: who owns what, where the cursed weapons are, and what kind of place this is.

Parent: `game/client-view`

## Requirements

### Requirement: The map shows who owns the residences

The server SHALL answer the map with every castle, fortress and clan hall sold at auctions, and the name of the clan that owns it at that moment, or no name.

#### Scenario: A castle nobody owns

- **WHEN** a player opens the map and a castle has no owner
- **THEN** the castle is in the list, without a name

### Requirement: A fortress under siege shows its barracks

The server SHALL show for each barracks of a fortress under siege whether its commander is dead, and all of them as held outside a siege.

#### Scenario: One commander has fallen

- **WHEN** the second of three commanders is dead and a player looks at the map of the fortress
- **THEN** the second barracks is shown as taken

### Requirement: The compass follows the player

The server SHALL tell the client the kind of place once when it changes, by the strongest zone the player is in.

#### Scenario: From a town into the field

- **WHEN** a player walks out of a peace zone
- **THEN** the compass changes once, and not again while the player walks on in the field

### Requirement: Who comes from a siege is flagged

The server SHALL flag a player for PvP who was in a siege zone and is now at a place without a rule of its own, whether the player has moved or the siege has ended around them.

#### Scenario: Out of the castle grounds

- **WHEN** a player leaves the siege zone into the open field
- **THEN** the player is flagged

## Decisions

- **The new slices hold only what the map asks for.** The rules of residences and cursed weapons still live in the managers; they come here when they are moved.
- **`Compass` is read at each zone check of a player,** walking, after a teleport and in a vehicle. It makes nothing while the answer stays the same. Zones overlap: altered comes first, then siege, PvP, a dungeon of the Seven Signs, peace.
- **Who comes from a siege zone into the open is flagged for PvP.** The zone flags who leaves while the siege runs; the compass also reaches a player who was inside when the siege ended, and prolongs the flag. Both
  stay as they were. Coming from a siege into a town flags nobody.
- **State is read when the event is made,** on the world loop, and not while the packet is written.
- **The request for the fortresses is answered before the character is in the world too,** as before; the others only in the world.
- **No request costs more than a packet** in the budget of a client. Opening the map may bring eight of them, and a higher price would cut off an honest player who opens it again and again. The longest answer, the
  clan halls, has 3 KB. Nothing is kept between requests.
- **`residence` asks `party`:** the request for the castles also brings the places of the party, as before. That goes when the party tells them by itself.
- **The map of a fortress always has one mark for each barracks.** With fewer than three commanders configured the old packet was shorter than it said. All fortresses of the datapack have three or four.
- **An unknown fortress is refused without a line in the log;** the client chooses the number.
- **Kept as they were:** the request for the castles also brings the places of the party; no answer comes while no cursed weapon has appeared; the control room of a large fortress is shown as taken.
- **557:** numbers and layouts come from servers of protocols near 557; no real client confirms them.
