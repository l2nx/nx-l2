## ADDED Requirements

### Requirement: A clan asks for its dissolution again only after a wait
The server SHALL refuse a request for the dissolution of a clan until the configured time after the previous request is over, also when the leader has taken that one back. A refused request SHALL NOT cost the leader experience. The wait SHALL count from the previous request, not from the day it was taken back, and SHALL outlive a restart.

#### Scenario: Asked again after taking it back

- **WHEN** the leader takes a request back on its sixth day and asks again at once, with a wait of seven days
- **THEN** the request is refused with the message of the client, costs nothing, and the clan stays

#### Scenario: The wait is over

- **WHEN** seven days after the first request are over and the leader asks again
- **THEN** the clan is to be dissolved after the configured time
