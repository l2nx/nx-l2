## Purpose

Hitting with a weapon: when a blow is decided and when it lands, what it takes to spend a shot, and how long a fight lasts. Skills are in `game/combat/cast`, what a death does in `game/combat/death`. Who in a crowd is shown a hit is in
`game/client-view/crowd`.

Parent: `game/combat`

## ADDED Requirements

### Requirement: A blow is decided at the swing and lands later

The server SHALL decide at the start of a swing whether each of its blows misses, is blocked or is critical, and how much damage it does, and SHALL take the HP only when the blow lands.

#### Scenario: A blow lands

- **WHEN** a character swings at a monster and the blow does not miss
- **THEN** everybody who sees the swing is told its result at once
- **AND** the monster loses the HP when the blow lands

#### Scenario: The target dies before

- **WHEN** the target dies between the swing and the landing
- **THEN** the blow does nothing to it

#### Scenario: The target leaves before

- **WHEN** the target is teleported away between the swing and the landing
- **THEN** the blow does nothing to it

### Requirement: A shot is spent by a swing that hits

The server SHALL spend a charged soulshot with a swing of which at least one blow does not miss, and SHALL keep it charged when all miss.

#### Scenario: Every blow misses

- **WHEN** both blows of dual swords miss
- **THEN** the weapon is still charged

### Requirement: An attack stance lasts 15 seconds after the last hit

The server SHALL show a character in attack stance from the first hit it gives or takes until 15 seconds have passed without another one.

#### Scenario: The fight goes on

- **WHEN** a character in attack stance hits again after 14 seconds
- **THEN** the stance does not end one second later

### Requirement: An attack is asked for the same way in every protocol

The server SHALL accept an attack on a target from a client of any supported protocol under the same conditions, and SHALL answer a refused one so that the client can act again.

#### Scenario: A target that cannot be attacked

- **WHEN** a client asks to attack something that is gone, in another instance or not visible to it
- **THEN** nothing is attacked
- **AND** the client is told that the action has ended
