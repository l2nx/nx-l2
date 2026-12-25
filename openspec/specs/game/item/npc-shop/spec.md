# game/item/npc-shop Specification

## Purpose

Buying from an NPC, selling to it and taking back what was sold: what a player sees, when a deal counts, what it costs.

Parent: `game/item`

## Requirements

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

## Decisions

- **The window is a component of the player** (`ShopWindow`): the list object, the terms, the tax in its prices. A deal names a list; it counts only when that is the list shown last. `NpcServices` keeps the
  NPC and forgets it on a teleport.
- **`ShopTerms` says who may buy:** anybody, the clan of a castle with one of two ranks, the clan of a hall with the function that makes items, the board, a game master. The pages of the NPCs ask the same
  value, so a page and its shop cannot differ. It is asked of the player as they are now, when the window opens and at each deal: a castle changes hands while its former lord stands at the merchant.
- **One check for every deal,** `Shops.windowForDeal`. A player who has walked away or lost the right loses the window; that is seen at the next deal, not at the moment itself. One who only casts, sits or
  exchanges is refused and keeps it. A list or a tax that has changed brings the window anew.
- **`Shops` is a bean** with an instance for the pages and scripts that are none. `shop` asks `communityboard` whether the board may sell, one layer up, as the packets did.
- **`ShopPrices` is the only place that knows a price,** for the window and for the deal. No client sends one. The formula is that of the old window, which rounds once; for the first mercenary tickets the old
  deal rounded twice and could differ by 1 adena.
- **The tickets of the mercenary managers are sold without tax:** the 20 % are in the prices of their lists (60,000 for an item of 50,000). The old window said so, the old deal added the taxes again.
- **No punishment.** What the window does not offer changes nothing on the server, so a refusal is enough. It is written to the log once a minute for a player and a reason, with the number of the others.
  A number the player has typed (too many, too expensive) is refused without a line. A body that cannot be read is no deal: it falls under the limit of broken packets every packet has.
- **The lines of a list are written for each player.** The adena of the player stands before them, so a frame cannot be shared, and the second window holds the player's own items. The worst case, measured in
  the test JVM on a machine with other builds running, the cost of the mocks taken off: a list of 228 products 87 µs, a bag of 250 items with attributes 138 µs, together 225 µs and 170 KB of garbage. The old
  packets took 144 µs and 58 KB. 100 such openings in one second are 2.3 % of the loop; the agreed limit for sharing the lines is 100 µs for the list. 557 writes both faster than High Five.
- **557:** the numbers and layouts come from servers of protocols near 557; no real client confirms them.

## Threat model

The attacker is a player with a changed client: they choose the list, the items, the counts, the positions and the moment. They do not choose the price, the tax or the merchant. Forged lists, counts that
overflow, repeated lines, a merchant left behind and a position twice are covered by tests. Out of scope: a game master, who may use any list.
