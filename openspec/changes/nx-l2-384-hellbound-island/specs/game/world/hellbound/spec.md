## Purpose

What the level of the island of Hellbound changes on it: its inhabitants and its doors. The level belongs to the whole server; the glossary has it as `hellbound-level`.

Parent: `game/world`

> 🤖 Machine decision, 2026-12-25: whoever lives on the island at both levels keeps its wounds. How the official server treats them is not known. Not validated by a human.

## ADDED Requirements

### Requirement: The level says who lives on the island

When the level changes, the inhabitants that do not live there at the new level SHALL leave and those of the new level SHALL come. Whoever lives there at both SHALL be left as it is.

#### Scenario: Another level in the middle of a fight

- **WHEN** the level rises while a player fights a monster that also lives there at the new level
- **THEN** the monster stays where it is and keeps its wounds and its enemies

#### Scenario: The one whose death has raised the level

- **WHEN** the death of an inhabitant raises the level to one it does not live at
- **THEN** its body stays for whoever has slain it
- **AND** it does not come back

#### Scenario: One that waits for its return

- **WHEN** the level changes while a slain inhabitant of both levels waits to come back
- **THEN** it comes back once, at its own time

#### Scenario: Two levels at once

- **WHEN** the level changes twice before the inhabitants of the first change have come
- **THEN** those of the last level live on the island, each once

### Requirement: The level opens the doors of the island

Each of the four doors of the island that follow the level SHALL be open from its level on and closed below it, also when the level falls.

#### Scenario: The level falls

- **WHEN** a game master sets the level from 5 to 4
- **THEN** the two doors that open at level 5 are closed

### Requirement: A restart keeps the island

After a restart the inhabitants and the doors SHALL be those of the stored level, wherever the change of the level stood when the server stopped.

#### Scenario: A stop in the middle of a change

- **WHEN** the server stops after the level has changed and before all inhabitants have come
- **THEN** after the start all of the new level live there
