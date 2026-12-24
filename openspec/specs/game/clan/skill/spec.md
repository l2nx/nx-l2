# game/clan/skill Specification

## Purpose

Which skills of a clan and its subunits a member has, and when they get and lose them.

Parent: `game/clan`

## Requirements

### Requirement: A member has the clan skills of their social class

The server SHALL give a member the skills of the clan whose social class in the skill tree is not above their own, and the skills of the subunit they are in. It SHALL be the same set in the game as after the next login.

#### Scenario: The clan learns a skill

- **WHEN** a clan of level 8 learns a skill for barons while a member of the academy and one of the main unit are in the game
- **THEN** the member of the main unit has it, and the member of the academy does not

#### Scenario: The class of a member changes

- **WHEN** the clan gains a level, or a member becomes a captain, the leader, a noble or a hero
- **THEN** they have the skills of the new class without entering the game again

#### Scenario: Two members change places

- **WHEN** a member of the main unit and one of a royal guard are exchanged
- **THEN** each has the skills of the unit they are in now, and no longer those of the other

### Requirement: No clan skills in an Olympiad game

The server SHALL give no clan skills to a player in an Olympiad game, whatever changes in their clan meanwhile, and SHALL give those they should have after it.

#### Scenario: The clan learns during a game

- **WHEN** a clan learns a skill while a member is in an Olympiad game
- **THEN** the member gets it only after the game

## Decisions

- **The rule is that of the login.** The skill tree names the lowest social class for each skill. The rule that once applied in the game read a field none of the clan skills has, and so gave everything to everybody.
- **A change compares, it does not add.** What a member should have is worked out and the difference is given or taken; without one nothing is sent. Rejected: giving and taking for each kind of change, which is how the two rules came apart.
- **A change of the whole clan goes member by member** through the common queue of mass work: a new level sends up to 220 lists of skills.

## Out of scope

- The skills of residences: they do not ask for a social class.
- Which skill asks for which class: that is data.
