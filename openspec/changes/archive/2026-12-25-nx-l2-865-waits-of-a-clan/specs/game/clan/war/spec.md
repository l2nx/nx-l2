## ADDED Requirements

### Requirement: Two clans keep a truce after a war
When a war has ended, the server SHALL refuse a declaration between the two clans, whichever of them makes it and whichever had declared the last war, until the configured time after the end is over. The refusal SHALL be the message of the client that names the other clan. The truce SHALL be stored with the clans and outlive a restart. It SHALL end with either of the two clans.

#### Scenario: The other clan declares

- **WHEN** a clan has ended the war it had declared, and on the same day the other clan declares one on it
- **THEN** the declaration is refused and nothing begins

#### Scenario: The truce is over

- **WHEN** the configured time after the end of the war is over and one of the clans declares war
- **THEN** the war begins, also when the server was restarted meanwhile
