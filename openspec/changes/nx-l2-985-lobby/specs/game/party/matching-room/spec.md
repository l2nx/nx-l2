## MODIFIED Requirements

### Requirement: The room follows the party

A player who joins the party of somebody in a room SHALL come into that room when it has a place and the player is in no other. A player who leaves the party by its own choice SHALL leave the room; one whom the party expels, or whose party disperses, SHALL stay in it. When the owner hands over the leadership of the party to a member of the room, the room SHALL be handed over too. Everybody in the room SHALL be told when somebody in it comes into the party of the owner, or is no longer in it.

#### Scenario: The room of somebody else

- **WHEN** the leadership of a party changes while its members are in a room that another player owns
- **THEN** the owner of the room stays the same

#### Scenario: An expelled member

- **WHEN** the owner of a room expels a member of the room from the party
- **THEN** the member stays in the room, and everybody in it sees it as a guest

#### Scenario: The party disperses

- **WHEN** the party of the owner disperses while its members are in the room
- **THEN** all of them stay in the room, and everybody in it sees all but the owner as guests

#### Scenario: The owner goes out of the party and the room

- **WHEN** the owner leaves the party by its own choice, the party goes on without it, and the next owner is in that party
- **THEN** everybody in the room sees the others of the party as members of the party of the new owner
