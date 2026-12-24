# game/character/henna Specification

## Purpose

Hennas of a character: having one drawn or erased by a symbol maker, what it costs, how many a class can have, and what becomes of them when the class changes. Which henna gives what is data and not covered here.

Parent: `game/character`

## Requirements

### Requirement: A class has its own hennas

Each class of a character SHALL have its own hennas: none before its first class transfer, two after it and three after the second one. Together they SHALL add at most 5 to one base stat.

#### Scenario: No slot is left

- **WHEN** a character that has three hennas asks for another one
- **THEN** it is told that there is no slot, and pays nothing

### Requirement: A symbol maker draws a henna for its whole price

The server SHALL draw a henna the class may have, for its dyes and its fee together, at the NPC that opened the window. When the class may not have it or something of the price is missing, the server SHALL take nothing and say that it cannot be drawn. It SHALL NOT punish the player.

#### Scenario: A henna of another class

- **WHEN** a client asks for a henna its class may not have
- **THEN** nothing is drawn, nothing is taken, and the player stays in the game

### Requirement: Erasing gives a part of the dyes back

The server SHALL take the fee before it erases a henna, and SHALL then give a part of its dyes back. Without enough adena the henna SHALL stay, and the player SHALL be told.

#### Scenario: Too little adena

- **WHEN** a player without the fee asks to have a henna erased
- **THEN** the henna and its bonus stay

### Requirement: A new class keeps only what it may have

When a class changes into another one, the server SHALL erase each henna the new one may not have, and give a part of its dyes back. It SHALL take the fee from a player who has it, and erase the henna without it otherwise.

#### Scenario: Without adena

- **WHEN** a character without adena changes to a class that may not have one of its hennas
- **THEN** the henna is gone, and a part of its dyes is in the inventory

## Out of scope

- The henna windows only the 557 client has: joining, strengthening, a fourth slot.
