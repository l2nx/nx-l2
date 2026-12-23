# summon-order

## ADDED Requirements

### Requirement: Both clients command a summon by the same orders

The server SHALL carry out the orders of a player to its servitor and its pet, whichever client it plays with: follow or stay, attack, stop, move to the target, send away, mount, and the skills of the summon.
An action that is no order and no action of the character SHALL be refused.

A servitor SHALL obey an order to a pet as its own: the High Five client sends those for it, from the action bar and by commands such as `/petattack`. A pet does not obey an order to a servitor.

#### Scenario: A servitor is sent to fight and dismissed

- **WHEN** a player of the 557 client selects a monster, orders the attack and after the fight dismisses the servitor
- **THEN** the servitor attacks the monster and leaves

### Requirement: Every refusal is told

The server SHALL answer an order it does not carry out, so that the client waits for nothing, and SHALL say why where the client has a message for it:

| Refused                       | When                                                                                                        |
| ----------------------------- | ----------------------------------------------------------------------------------------------------------- |
| any order                     | the player is dead, out of control, or forbidden the action as a reported bot                               |
| mounting and a few skills     | the player is transformed                                                                                   |
| any order but mounting        | there is no summon of the kind, the summon is betrayed, or the pet is starving                              |
| attack, move                  | no target is selected, the target is out of reach, or the summon casts or cannot move                       |
| sending away                  | the summon fights or cannot move; a pet also when it is dead or has less than 40 % of its food              |
| stop                          | the summon cannot move                                                                                      |
| a skill                       | the summon has not learned it, a pet is more than 20 levels above its owner, or a baby pet is switched off  |
| the skills of siege weapons   | the target is no door, for the cannon also no flag of a siege                                               |

#### Scenario: A starving pet

- **WHEN** a player orders a pet without food to attack
- **THEN** the pet stays and the player is told that it is starving and will not obey

### Requirement: A baby pet is switched on and off

A baby pet that is switched off SHALL use no skills, and SHALL be switched on again by the same order.

#### Scenario: Off and on

- **WHEN** a player switches the state of a baby pet twice
- **THEN** the pet uses its skills again
