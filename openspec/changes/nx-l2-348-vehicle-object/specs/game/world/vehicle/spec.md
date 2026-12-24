## Purpose

Ferries and airships: how they keep their timetable, who is on board, how passengers come ashore, and the fuel of a clan airship. Which ways and times there are is data and not covered here.

Parent: `game/world`

## ADDED Requirements

### Requirement: A ship keeps its time

The place of a ship SHALL follow from the time since it set off. When the server was busy, the ship SHALL be where it would have been, and every dock, announcement and teleport on its way SHALL still come, in their order and once.

#### Scenario: A pause of the server

- **WHEN** the server stands still for ten seconds while a ferry sails past an announcement
- **THEN** the ferry is ten seconds further, and the announcement is made once

### Requirement: Both clients see ships and ride them

A player of either client SHALL see ships, get on board, walk on the deck and go ashore, and as the captain steer the airship of the clan. Nobody SHALL be able to attack a ship.

#### Scenario: Two clients on one deck

- **WHEN** a player with the 557 client and one with High Five ride the same ferry
- **THEN** each sees the other walk on the deck

### Requirement: Passengers go ashore one after another

When a ship puts everybody ashore, the server SHALL do so in turns without holding up the world. Who waits for its turn SHALL be on board by every rule. Until the last one has gone, the ship SHALL NOT leave, and nobody SHALL get on board. Who dies or leaves the game before its turn SHALL have it at once.

#### Scenario: A logout on a full ship

- **WHEN** 500 passengers are put ashore and one of them leaves the game before its turn
- **THEN** that one enters the game again ashore

### Requirement: The fare is taken before the ship leaves

Where a ride needs a ticket, the server SHALL take one from everybody on board before the ship leaves, also from who rode the last time. Who has none SHALL be put on the pier and told why.

#### Scenario: Stayed on board

- **WHEN** a passenger stays on board for the way back and has no second ticket
- **THEN** the ferry leaves without them

### Requirement: Fuel belongs to the licence of the clan

The fuel of a clan airship SHALL be kept with the licence of the clan, also while no airship is out and over a restart of the server. Without fuel the airship SHALL go on slowly, and its passengers SHALL be told.

#### Scenario: Put away and summoned again

- **WHEN** a clan airship with half of its fuel is put away and summoned again after a restart
- **THEN** it has half of its fuel

### Requirement: A clan pays once for a summon

A summon of the clan airship SHALL be paid from the moment the stones are taken until the airship is put away. When the server stops or falls in between, the airship is gone, and the next summon of the clan SHALL be free, at any dock.

#### Scenario: The server falls while the airship is out

- **WHEN** a clan has paid for its airship, the server is started again, and the clan summons it
- **THEN** no stones are taken, and the airship comes

#### Scenario: The airship was put away

- **WHEN** the airship of a clan has been put away as usual, and the clan summons it again
- **THEN** the stones are taken

### Requirement: No ship outlives the server

Whoever is on board SHALL be stored ashore: where the ship last put passengers ashore, or in the nearest town.

#### Scenario: The server falls while an airship is in the air

- **WHEN** a passenger enters the game after the start of the server
- **THEN** it stands ashore, not in the air
