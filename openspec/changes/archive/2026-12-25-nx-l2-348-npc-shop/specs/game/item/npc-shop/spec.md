## Purpose

Buying from an NPC, selling to it and taking back what was sold: what a player sees, when a deal counts, what it costs.

Parent: `game/item`

## ADDED Requirements

### Requirement: A deal counts only against the window that was shown

The server SHALL refuse a purchase, a sale and a refund for a list that is not the one the player was shown last, and when the NPC that showed it is no longer in reach, in the world or in the same instance.

#### Scenario: Another list of the same merchant

- **WHEN** a merchant has shown list 2 and the client buys from list 1
- **THEN** nothing moves

#### Scenario: The merchant is left behind

- **WHEN** a player walks out of reach, tries to buy, and comes back
- **THEN** nothing moves until the merchant shows the list again

#### Scenario: A cast in between

- **WHEN** a player buys while casting, and again when the cast is over
- **THEN** the first purchase is refused with a reason, the second one counts

### Requirement: The right to a shop is asked at each deal

The server SHALL sell from the lists of a castle and of a clan hall only to a player who has the right at the moment of the deal: the clan owns the castle or the hall, the player has the rank, the function of
the hall runs, and for mercenaries the seal period is on and no siege is in progress.

#### Scenario: The castle is taken

- **WHEN** a lord has the shop of the chamberlain open, another clan takes the castle, and the former lord buys
- **THEN** nothing moves, and the player is told to talk to the NPC again

#### Scenario: The function of a clan hall runs out

- **WHEN** a player has the list of the item creation open and the function ends
- **THEN** nothing moves

### Requirement: The player pays the price the window shows

The server SHALL take exactly the price shown, all taxes included. When the tax or the list has changed since, nothing moves and the player gets the window with the new prices.

#### Scenario: The lord raises the tax

- **WHEN** the window shows 130 adena at 30 % tax, the tax becomes 50 %, and the player buys
- **THEN** nothing moves, and the new window shows 150

#### Scenario: Mercenary posting tickets

- **WHEN** a player buys a ticket the manager shows for 60,000
- **THEN** they pay 60,000, and the castle gets no tax

### Requirement: A deal goes whole or not at all

The server SHALL commit the price, the goods, the stock and the tax of the castle together, or change nothing.

#### Scenario: The bag is full

- **WHEN** a player without a free slot buys an item that does not stack
- **THEN** no adena is taken, and the stock stays as it was

### Requirement: A limited stock is never sold twice

The server SHALL count all lines of a purchase against the stock at the moment of the deal.

#### Scenario: The last piece

- **WHEN** two players have the window open, one piece is left, and both buy it
- **THEN** the first gets it; the second pays nothing, is told that the store has changed, and gets the window without it

#### Scenario: More than is left

- **WHEN** five pieces are left and a player asks for six
- **THEN** nothing moves, and the player is told that it is too many

### Requirement: A sold item comes back as it was

The server SHALL keep the twelve items sold last until the player leaves the game, and give one back with its enchant, attributes and augmentation for the price it was sold for.

#### Scenario: An enchanted ring

- **WHEN** a player sells a ring of enchant level 5 for 500 adena and takes it back
- **THEN** they hold the same ring of level 5 and 500 adena less

### Requirement: A wrong request is refused, not punished

The server SHALL answer a deal it cannot make with a refusal and its reason and SHALL NOT punish the player for it. A packet that cannot be read is no deal: it counts against the limit of broken packets of the
connection, as any other.

#### Scenario: An item that is not in the list

- **WHEN** a client buys an item the list does not have
- **THEN** nothing moves, the player gets the window anew, and the log gets at most one line a minute for this player and reason

### Requirement: Every deal ends with a closed window

The server SHALL close the shop window of the client after every purchase, sale and refund, made or refused, and SHALL show a changed list and tell the reason of a refusal only after that. The client writes "Transaction completed." as the window closes, so the reason has to be the last line. The client locks the buttons of the window at a press until it closes.

#### Scenario: Bought after a refusal

- **WHEN** a purchase is refused because the player has walked away, and the player talks to the NPC again
- **THEN** the player can buy at once
