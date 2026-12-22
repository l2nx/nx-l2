## Purpose

The hand-to-hand deal of two characters: one asks, the other accepts, both put items into a window, both confirm, and the items change hands together or not at all. Selling through an open
store is not an exchange.

## ADDED Requirements

### Requirement: Who may exchange

The server SHALL open an exchange only between two living characters with a connected client in the same instance, at most 150 units apart, of whom neither is teleporting, has a private store or workshop open, has another exchange open
or takes part in the Olympiad. Access level, bot penalty, and by the settings karma and jail, forbid it too. The conditions hold for the request and again for the answer. A character that
refuses exchanges or has blocked the asking one is not asked.

#### Scenario: A store opened between request and answer

- **WHEN** a character asks for an exchange, opens a private store, and the other one accepts
- **THEN** no exchange opens, and the one who accepted is told

### Requirement: Requests are limited

The server SHALL let one client ask for an exchange three times at once and then once in 3 seconds. This limit is shared with the other questions that open a window in front of another player.

#### Scenario: A client that keeps asking

- **WHEN** a client asks the same player ten times within a second and is refused each time
- **THEN** the player sees three requests

### Requirement: What is confirmed cannot be changed

Once one of the two has confirmed, the server SHALL refuse every further item of either side. Whoever wants something else cancels and starts again.

#### Scenario: An item added after the partner has confirmed

- **WHEN** one side has confirmed and the other offers one more item
- **THEN** the item is not added, the one who offered it is told, and the confirmation stands for what both have seen

### Requirement: What ends an exchange at once

The server SHALL end an open exchange for both at once, move nothing and tell both, when one of them cancels, leaves the world, opens a warehouse or begins a duel.

#### Scenario: Leaving the game

- **WHEN** one side has confirmed, and the other leaves the game
- **THEN** the window of the first closes, and both keep their items

### Requirement: An exchange ends when its conditions no longer hold

The server SHALL end an open exchange for both within a second, move nothing and tell both, when a condition of "Who may exchange" no longer holds. It SHALL accept no confirmation in between.

#### Scenario: Walking away

- **WHEN** one of two characters with an open exchange walks 200 units away
- **THEN** both windows close within a second, and both keep their items

#### Scenario: Death, teleport or a store

- **WHEN** one of the two dies, teleports, loses the connection or opens a private store
- **THEN** both windows close within a second, and both keep their items

#### Scenario: A confirmation at the last moment

- **WHEN** one side has confirmed, the other dies, and the confirmation of the dead one arrives before the windows close
- **THEN** nothing moves

### Requirement: An exchange ends when an offered item is gone

The server SHALL end an open exchange for both within a second, move nothing and tell both, when an offered item is no longer there in the offered amount or may no longer be given away, or no
longer looks as it was shown. It SHALL accept no confirmation in between.

#### Scenario: Used up

- **WHEN** an offered item is used up before both have confirmed
- **THEN** the exchange ends, and nothing moves

### Requirement: All of it or nothing

When both have confirmed, the server SHALL give each side everything the other has offered, in one commit, or move nothing. It moves nothing when one of them has no room, could not carry the weight or would
exceed the adena limit; both are told why.

#### Scenario: No room

- **WHEN** both have confirmed, and one inventory has no slot for what it would get
- **THEN** both keep what they had, and the exchange is over
