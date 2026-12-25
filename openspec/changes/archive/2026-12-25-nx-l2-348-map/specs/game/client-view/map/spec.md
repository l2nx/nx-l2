## Purpose

What the map of the client and its compass show a player: who owns what, where the cursed weapons are, and what kind of place this is.

Parent: `game/client-view`

## ADDED Requirements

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
