# game/item/exchange Specification

## Purpose

The hand-to-hand deal of two characters: one asks, the other accepts, both put items into a window, both confirm, and the items change hands together or not at all. Selling through an open
store is not an exchange.

Parent: `game/item`

## Requirements

### Requirement: Who may exchange

The server SHALL open an exchange only between two living characters with a connected client in the same instance, at most 150 units apart, of whom neither is teleporting, has a private store or workshop open, has another exchange open
or takes part in the Olympiad. Access level, bot penalty, and by the settings karma and jail, forbid it too. The conditions hold for the request and again for the answer. A character that
refuses exchanges or has blocked the asking one is not asked.

#### Scenario: A store opened between request and answer

- **WHEN** a character asks for an exchange, opens a private store, and the other one accepts
- **THEN** no exchange opens, and the one who accepted is told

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

## Decisions

1. **One `Exchange` for two players.** It has two sides, each with its player, what the player offers and whether the player has confirmed. Both players carry the same object as a component; to
   end the exchange is to take the component off both. Today each has a list of its own, and every step proves first that the two lists mean each other. Rejected: two components that point at each
   other, which is today's design.
2. **One question, "may it go on?", instead of a listener for each reason.** It is asked before every command and once a second while an exchange is open. The same question decides about a request and its
   answer. The reasons lie in seven different places of the game (death, teleport, walking, stores, warehouses, other instances, items); a listener in each is seven places to forget one.
   The timer belongs to the exchange, so nobody else is looked at. The price is up to a second in which the window is still open; nothing can be confirmed in it, since the confirmation asks first. Leaving the world ends an exchange at once, by
   `PlayerLifecycle.leaving`.
3. **After one side has confirmed, nothing can be added.** The client has a text for exactly this: what is confirmed cannot be changed, cancel and start again. Rejected: a change takes both
   confirmations back. That protects against a swap in the last moment as well, but leaves the moment between the change and the click; here there is no change at all.
4. **`exchange` asks `trade` whether a store is open, never the other way round.** Rejected: a store that ends the exchange itself, which would make the two slices know each other.
5. **A fight does not end an exchange.** The combat stance lasts 15 seconds after each hit, so a party that hunts could hardly exchange anything. The client has a text that refuses a private
   store in a fight and none for an exchange. Death and distance end it anyway.
6. **The limit of requests is the one of every request between players:** change `nx-l2-player-requests`.

## Threat model

The attacker is a player with a changed client who sends any packet at any time and may work together with the partner. The attacker wants an item twice, an item of a clan that has dismissed them, or a
partner who confirms something else than they saw. The world loop runs one command at a time, and the items of both sides move in one commit, so a crash leaves all of it or nothing. Out of
scope: persuading a partner to confirm a bad deal.
