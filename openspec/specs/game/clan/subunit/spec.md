# game/clan/subunit Specification

## Purpose

Which subunit of a clan a member is in, and who of the clan looks after a member of its academy. How a subunit is founded and what skills it has is not part of it.

Parent: `game/clan`

## Requirements

### Requirement: Two members change places

The server SHALL let a member with the right to manage ranks exchange two members between two subunits other than the academy. The leader of the clan and the leaders of its subunits stay in the main unit.

#### Scenario: Nobody to exchange with

- **WHEN** the other member is not in the subunit the first one is to go to
- **THEN** both stay where they are

#### Scenario: Killed in between

- **WHEN** the server dies at any moment after an exchange or a new sponsor
- **THEN** both members are changed after the start, or neither is

### Requirement: A sponsor looks after one member of the academy

The server SHALL link a member of the academy with one sponsor from outside it, for a member with the right to it, when neither of them has a link. It SHALL end a link only when the two named are the ones it joins.

#### Scenario: Two who are not linked with each other

- **WHEN** an officer ends the link between a member of the academy and somebody who is not their sponsor
- **THEN** nothing changes for any of them

### Requirement: No two subunits share a name

The server SHALL refuse to found or rename a subunit with a name that a subunit of any clan has, whatever the case of its letters. A subunit SHALL be able to change the case of its own name.

#### Scenario: A taken name

- **WHEN** the leader of a clan renames a subunit to the name of a subunit of another clan
- **THEN** the subunit keeps its name, and the leader is told why
