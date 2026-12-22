## ADDED Requirements

### Requirement: An open request keeps nobody from acting

An open request SHALL keep neither the asking nor the asked player from anything but another request.

#### Scenario: Asked in a fight

- **WHEN** a player who fights is asked for a duel, a friendship or an exchange
- **THEN** they go on attacking, and use automatic shots and social actions as before

#### Scenario: Items while an exchange is asked for

- **WHEN** a player who is asked for an exchange drops, destroys or enchants an item before they answer
- **THEN** they can, and the window that opens afterwards shows what they have then

### Requirement: The answer obeys the rules of the request

The server SHALL ask again when a request is accepted whether it is still allowed; for a couple gesture only whether the two are near each other. When it is not, nothing begins, and the accepting player learns that the request is no longer valid or why.

#### Scenario: The room has another owner

- **WHEN** a player accepts an invitation into a matching room whose owner is not the inviter any more
- **THEN** the player does not enter it

#### Scenario: One of the two leads no party any more

- **WHEN** an invitation into a command channel is accepted after one of the two has handed over the lead of their party
- **THEN** neither party joins a channel
