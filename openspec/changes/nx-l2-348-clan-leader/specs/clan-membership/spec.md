## ADDED Requirements

### Requirement: The leader hands the clan over

The server SHALL let only the leader name another member who follows them, and SHALL refuse a member of the academy. The change SHALL be one save, whether the two are in the game or not. A former leader SHALL have the rank they had before they led.

#### Scenario: The named member is away

- **WHEN** the time of the change comes and the named member is not in the game
- **THEN** they lead the clan, and have the rights of the leader when they enter

#### Scenario: The named member has left

- **WHEN** the named member leaves the clan before the change
- **THEN** the clan keeps its leader, and nobody is named any more

#### Scenario: Killed in between

- **WHEN** the server dies while the leader changes
- **THEN** after the start one of the two leads the clan, and the other has their own rank
