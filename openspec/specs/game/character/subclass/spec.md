# game/character/subclass Specification

## Purpose

How a character gets a subclass, plays another one of its classes and gives one up for another, and what each class keeps for itself.

Parent: `game/character`

## Requirements

### Requirement: Which subclasses a character can have

The server SHALL offer and accept the same classes: those the village master teaches, that suit the race and the sex of the character, are not like its base class, and are not one it has. It SHALL check the class and the place the client names.

#### Scenario: A class that was not offered

- **WHEN** the client names a class that is not on the page, or none at all
- **THEN** the character keeps the classes it has

#### Scenario: A place without a subclass

- **WHEN** the client asks to replace a subclass at a place where the character has none
- **THEN** the character keeps its classes and the one it plays

### Requirement: Each class keeps its own

The server SHALL keep level, experience, SP, learned skills, shortcuts and dyes for each class of a character. When the server stores cooldowns, a class left SHALL get its own back when it is played again.

#### Scenario: There and back

- **WHEN** a character changes to a subclass and back
- **THEN** it has the skills, shortcuts and cooldowns it left with

### Requirement: A change is whole or not at all

The server SHALL make a change in one step of the world. A change that is refused SHALL leave the character as it was, and what is stored SHALL be either the character before it or after it.

#### Scenario: The server dies after a change

- **WHEN** the server dies before the character is stored
- **THEN** the character has the class it had before, with everything that belongs to it

#### Scenario: A change that cannot be made

- **WHEN** the class at the place is not known to the server
- **THEN** the character keeps its class, its cooldowns and its servitor

### Requirement: A replaced subclass leaves nothing behind

The server SHALL forget what it kept for a replaced subclass, its cooldowns and recipes included, and take the items given for it, in the same step that puts the new one in its place.

#### Scenario: The subclass in play is replaced

- **WHEN** a character replaces the subclass it plays while a skill is on cooldown
- **THEN** the new subclass has no cooldown

#### Scenario: One dwarf for another

- **WHEN** a character replaces a dwarven subclass that knows recipes by another dwarven one
- **THEN** the new one knows no recipes

### Requirement: Looking is not changing

The server SHALL take a player off the waiting list of the Olympiad when they add, change or replace a subclass, and not when they only look at the pages.

#### Scenario: The menu

- **WHEN** a player who waits for an Olympiad game opens the list of their subclasses
- **THEN** they still wait for the game

### Requirement: The client knows the classes of its player

The server SHALL tell a client that lists the classes of a character all of them, with their levels and the one in play, when the player enters the world and after each change of a class.

#### Scenario: A subclass is added

- **WHEN** a player of the 557 client adds a subclass
- **THEN** the client gets the base class and the subclasses, with the new one in play

## Out of scope

- The certificates of a replaced subclass: they stay as they are until it is known what the original game does.
- Class transfers by quests: only the step itself follows these rules.
