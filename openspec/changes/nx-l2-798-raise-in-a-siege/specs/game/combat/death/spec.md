## ADDED Requirements

### Requirement: An attacker is raised while its headquarters stand

The server SHALL let a skill or a scroll raise an attacker in the zone of a siege only while the clan of the dead has headquarters there, and SHALL tell the healer when there is no base camp.

#### Scenario: The headquarters stand

- **WHEN** a healer raises an attacker whose clan has headquarters before the castle
- **THEN** the attacker is asked whether they want to be raised

#### Scenario: The headquarters have fallen

- **WHEN** the headquarters are destroyed and a healer tries to raise an attacker
- **THEN** nothing is cast, and the healer is told that there is no base camp

### Requirement: Fortresses, clan halls and territory wars ask for headquarters too

The server SHALL ask for headquarters of the clan also at a fortress, at a clan hall and of whoever fights in a territory war. In a clan hall whose battle gives the dead a place of its own, they SHALL be raised without headquarters.

> 🤖 Machine decision, 2026-12-24: they follow the rule of a castle, instead of asking only who takes part. Not validated by a human.

#### Scenario: Before a fortress

- **WHEN** a healer tries to raise an attacker of a fortress whose clan has no headquarters
- **THEN** nothing is cast, and the healer is told that there is no base camp

#### Scenario: A hall with places for the dead

- **WHEN** a member of a clan dies in the arena of Rainbow Springs and a healer raises them
- **THEN** they are asked whether they want to be raised

### Requirement: A defender is raised while the towers stand

The server SHALL let a skill or a scroll raise a defender of a castle only while at least two of its three control towers stand, and SHALL tell the healer when the guardian tower has been destroyed. The defenders of a fortress SHALL NOT be raised: a fortress has no towers.

> 🤖 Machine decision, 2026-12-24: two of three towers, instead of the last one. Not validated by a human.

#### Scenario: One tower has fallen

- **WHEN** two control towers stand and a healer raises a defender
- **THEN** the defender is asked whether they want to be raised

#### Scenario: One tower is left

- **WHEN** two of the three control towers are destroyed and a healer tries to raise a defender
- **THEN** nothing is cast, and the healer is told that the guardian tower has been destroyed

### Requirement: Whoever takes no part is not raised on the battlefield

The server SHALL refuse every raise of somebody who lies in the zone of a siege and takes no part in it. For a pet its owner SHALL count, in this and in every other rule of a raise in a siege. Who raises SHALL NOT matter.

#### Scenario: A passer-by

- **WHEN** a player without a clan dies between the walls and a healer tries to raise them
- **THEN** nothing is cast, and the healer is told that nobody is raised where a siege is taking place

#### Scenario: The healer of another clan

- **WHEN** a healer of an allied clan raises an attacker whose clan has headquarters
- **THEN** the attacker is asked whether they want to be raised

### Requirement: A mass resurrection asks for each one

A skill that raises a whole clan SHALL reach only those whom the rules of the siege allow to be raised, each by its own place.

#### Scenario: Two members, one on the battlefield

- **WHEN** a mass resurrection reaches a member before the castle, whose clan has no headquarters, and one outside the battlefield
- **THEN** only the one outside is asked

### Requirement: A battleground scroll raises without headquarters

The Battleground Blessed Scroll of Resurrection SHALL raise whoever takes part in the siege, whatever stands or has fallen.

#### Scenario: No tower is left

- **WHEN** a member of the defending clan uses the scroll on a dead one after the last tower has fallen
- **THEN** the dead one is asked whether they want to be raised
