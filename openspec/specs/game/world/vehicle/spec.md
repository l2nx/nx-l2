# game/world/vehicle Specification

## Purpose

Ferries and airships: how they keep their timetable, who is on board, how passengers come ashore, and the fuel of a clan airship. Which ways and times there are is data and not covered here.

Parent: `game/world`

## Requirements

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

## Decisions

- **Nobody strikes a ship.** No player can select one, monsters leave it alone, and the packet of an airship knows only its helm and its captain. Should a source for a cannon turn up, being damaged can be added to the finished kind.
- **One class with components.** What kinds of ships differ in is which packets are sent, how one gets on board and who steers, and that is data. Rejected: a subclass for each kind; a common interface with the movement of creatures, since a ship knows no geodata, no obstacle and no pursuit.
- **The place is computed from the start of the leg,** not added up step by step, so nothing has to wake a ship that has stopped. A long pass may end several legs, one after another, each with what it does at its end.
- **One list says who is on board.** It belongs to the ship; the player keeps the handle of the ship and its place on the deck.
- **Each step moves every passenger.** Measured before the change: a step takes 7 to 27 us with 0 to 500 passengers, while 500 put ashore in one pass took 21 to 39 ms. Hence the turns ashore, and no place of a passenger computed only when asked for.
- **Fuel changes in one place, the licence.** Refuelling joins the transaction of what is paid; the consumption of each minute only marks the licence changed.

## Out of scope

- A cannon of the airship: the client has the items, nothing in the data uses them.
