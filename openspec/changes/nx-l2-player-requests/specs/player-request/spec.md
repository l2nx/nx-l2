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

### Requirement: Requests are limited

The server SHALL let one client ask eight times at once and then once in 3 seconds, whatever it asks for: eight is a whole party. Only a question that really opens counts. A player who was declined SHALL NOT ask the same player for anything for
10 seconds.

#### Scenario: A leader invites a party

- **WHEN** a leader invites eight players one after another, and each accepts
- **THEN** no invitation is refused for its haste

#### Scenario: A gesture while walking

- **WHEN** a player asks for a couple gesture while they walk
- **THEN** both are free until the walk ends and the other one sees the question

#### Scenario: Asking again after a refusal

- **WHEN** a player is declined and asks the same player again at once, for the same or for something else
- **THEN** the other one sees nothing, and the asking player is told to wait

#### Scenario: The one who declined asks

- **WHEN** the player who has declined asks the other one
- **THEN** the request opens
