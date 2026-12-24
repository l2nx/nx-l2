## Purpose

What happens when a creature dies, where a dead character may get up again and how it is resurrected. The window that asks for a consent is in `game/player-request/player-question`.

Parent: `game/combat`

## ADDED Requirements

### Requirement: A death ends what the creature was doing before it takes anything

The server SHALL end the cast of a dying creature before its items drop and before its effects are taken.

#### Scenario: A caster is killed

- **WHEN** a character is killed in the middle of a cast
- **THEN** everybody who sees it is told that the cast has ended
- **AND** only then do its items drop and its effects end

#### Scenario: The skill is launched already

- **WHEN** a character is killed after its skill was launched and before it has hit
- **THEN** the skill still hits

### Requirement: The server decides where a dead character gets up

The server SHALL offer a dead character the restart points it may use, and SHALL act on a chosen one only when it was offered for this death and is still allowed.

#### Scenario: Return to town

- **WHEN** a dead character chooses the town
- **THEN** it gets up in the town that belongs to the place of its death

#### Scenario: A point that was not offered

- **WHEN** a client asks for the castle although the clan of the character has none
- **THEN** the character stays where it lies

#### Scenario: A point that is gone

- **WHEN** the siege flag offered at the death is destroyed before the character chooses it
- **THEN** the character stays where it lies and can choose another point

#### Scenario: Attackers of a siege

- **WHEN** a dead attacker of a castle under siege chooses a point
- **THEN** it gets up after the delay of the siege, and only if it is still dead then

#### Scenario: An attacker changes its mind

- **WHEN** a dead attacker who waits already chooses another point
- **THEN** it gets up at that point, when the delay of the first choice is over

### Requirement: A resurrection needs the consent of the dead

The server SHALL resurrect a character by the skill or item of another one only when its player agrees, and SHALL keep at most one such offer open.

#### Scenario: Consent

- **WHEN** a dead character accepts a resurrection
- **THEN** it gets up where it lies and regains the share of experience it was told

#### Scenario: A second offer

- **WHEN** somebody offers a resurrection while another offer is open
- **THEN** the second one is told that a resurrection has been proposed already

#### Scenario: The window of a charm of courage has closed

- **WHEN** nobody answers the window of a charm of courage, and it closes by itself
- **THEN** the offer is gone, and somebody else can offer a resurrection
