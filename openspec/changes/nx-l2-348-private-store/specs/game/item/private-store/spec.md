## Purpose

Selling and buying through the store a character opens: what a customer sees, when a deal counts, and what happens when the items or the adena are no longer there. Private workshops and the
sale of buffs are not covered here.

Parent: `game/item`

## ADDED Requirements

### Requirement: A deal goes whole or not at all

The server SHALL move everything a customer has confirmed, and its price, in one commit, or nothing. It moves nothing when a row, its count or its price differs from the list of the store.

#### Scenario: Somebody was faster

- **WHEN** a store sells 100 arrows, another customer buys 60, and the first one confirms 100
- **THEN** nothing moves, and the first customer gets the reason and a list with 40 arrows

#### Scenario: A package

- **WHEN** a store sells its items as a whole and a customer confirms only some of them
- **THEN** nothing moves

### Requirement: A customer buys only from the list they have seen

The server SHALL refuse a purchase when the owner has filled the list anew since the customer saw it, even when the items, counts and prices are the same.

#### Scenario: The item is worth less now

- **WHEN** a customer looks at a weapon of enchant level 16, the owner closes the store, the weapon loses its enchant, the store opens again with the same price, and the customer confirms the old window
- **THEN** nothing moves, and the customer gets the new list

### Requirement: A refusal names the side that is short

The server SHALL tell the customer whether their own or the owner's adena, room or weight stands against the deal.

#### Scenario: The buying store has no adena left

- **WHEN** a character sells to a store whose owner can no longer pay the whole sum
- **THEN** nothing moves, and the seller is told that the owner lacks the adena

### Requirement: A list holds only what its owner has

The server SHALL compare the list of a selling store with the inventory of its owner before it is shown and before each deal, and remove what is gone or may no longer be sold. A store without any row SHALL close.

#### Scenario: An item left another way

- **WHEN** one of two items on sale is destroyed while the store is open
- **THEN** the next customer sees the other one and can buy it

#### Scenario: An item held back for a while

- **WHEN** an item on sale is in an enchant window of its owner and a customer confirms it
- **THEN** nothing moves, the customer is told, and the item stays on the list

#### Scenario: Nothing left

- **WHEN** the last item on sale is gone and a customer opens the list
- **THEN** the store closes

### Requirement: An unwanted item is refused, not punished

When a character sells a store an item it does not ask for, the server SHALL move nothing and write a warning to the log. It SHALL NOT punish the character.

#### Scenario: A foreign item

- **WHEN** a client names the item of another template than the row of the store
- **THEN** nothing moves, and the character stays in the game

### Requirement: Deals are limited

The server SHALL accept purchases from stores and sales to them no more often than other transactions of a client.

#### Scenario: A client that keeps buying

- **WHEN** a client sends ten purchases within a second
- **THEN** those above the limit are not carried out

### Requirement: A store opens with the whole list or stays closed

The server SHALL open a store only with every row its owner has confirmed. When a row may not be sold, is listed twice, or its price or the sum is above the limit, the server SHALL tell the owner the reason, show the window again and keep the last list. It SHALL NOT punish the owner.

#### Scenario: An item was lost meanwhile

- **WHEN** the owner confirms a list of three items and one of them has left the inventory
- **THEN** the store stays closed, and the owner gets the reason and the window with what can be sold

#### Scenario: Too expensive

- **WHEN** the owner asks for more than their adena pays for
- **THEN** the store stays closed, and the owner is told that the price is higher than the adena they have

### Requirement: An owner without a store stands up

When a store closes for whatever reason, the server SHALL make its owner stand up. An owner who is still sitting down SHALL stand up as soon as they sit. The character of an owner who has left the game keeps its seat.

#### Scenario: Everything is sold

- **WHEN** the last item of a store is sold
- **THEN** the owner stands up and can use items again

#### Scenario: Closed at once

- **WHEN** the owner closes the store a second after it has opened
- **THEN** the owner stands within six seconds
