# game/item/multisell Specification

## Purpose

Exchanging items and points for others by a list an NPC, the community board or a game master opens.

Parent: `game/item`

## Requirements

### Requirement: The item that is shown is the item that goes

The server SHALL take exactly the item whose enchant, augmentation and attributes the window shows, or nothing.

#### Scenario: Two swords of the same enchant

- **WHEN** a player holds two swords of enchant level 4, the window shows the augmented one, and the player exchanges it
- **THEN** the augmented one goes, the product has its augmentation, and the other sword stays

#### Scenario: The shown item has changed

- **WHEN** the augmentation of the shown sword is removed before the exchange
- **THEN** nothing moves, and the window comes anew

### Requirement: A plain item goes before a valuable one

Where the window shows no item of the player, the server SHALL take the least enchanted first, of equals the one without an augmentation, then the one without attributes, and never a worn one.

#### Scenario: Three equal swords

- **WHEN** a line asks for a sword and the player holds an augmented, a fiery and a plain one of the same enchant
- **THEN** the plain one goes

### Requirement: Nobody pays for nothing

The server SHALL refuse a deal before anything is taken when the bag, the weight, the adena or the maximum of the points leaves no room. Points that fit partly SHALL be filled up, and the rest is lost.

#### Scenario: Full of fame

- **WHEN** a player with the maximum of fame exchanges a Medal of Glory for fame
- **THEN** the medal stays, and the player is told that no more points fit

### Requirement: A deal goes whole or not at all

The server SHALL commit the items, the points of the character, the reputation of the clan and the tax of the castle together, or change nothing.

#### Scenario: Fame for an item

- **WHEN** a player without a free slot buys an item with fame
- **THEN** no fame is taken

### Requirement: A deal needs its window

The server SHALL refuse a deal for a list that is not the one shown last, or when the NPC that showed it is out of reach, in another instance or gone. A changed tax rate or list SHALL bring the window anew.

#### Scenario: The NPC is left behind

- **WHEN** a player walks away, tries to exchange, and comes back
- **THEN** nothing moves until the NPC shows the list again

### Requirement: What does not stack is dealt one by one

The server SHALL refuse more than one of a line whose product does not stack, and more than the configured amount of any, before it plans a transfer.

#### Scenario: Ten thousand swords

- **WHEN** a client asks for 10,000 of a line that gives a sword
- **THEN** nothing moves, and the player is told that it is too many

### Requirement: The lists of a castle and a fortress are for the clan that owns it

The server SHALL ask at each deal whether the player belongs to the clan that owns the castle or the fortress, and at the blacksmith of a castle whether they have the rank or are a game master.

#### Scenario: The castle is taken

- **WHEN** a member of the clan has the list of the blacksmith open, another clan takes the castle, and the member exchanges
- **THEN** nothing moves, and the player is told to talk to the NPC again

## Decisions

- **The window is a component of the player** (`MultisellWindow`): the list object of the loader, the terms, the tax rate, the lines as shown. A deal counts only against it; a reload of the lists or a new tax rate
  brings the window anew. A new owner of the castle with the same rate changes no price: the deal goes on, and the tax goes to the one who owns the castle now.
- **A line is dealt as it is shown.** `MultisellOffer` is both. In "my items" (`exc_multisell`) of a list that keeps the enchant the price names one item of the player. That item goes, or nothing: when it is gone,
  worn, or has another enchant, augmentation or attributes by now, the window comes anew. The product gets its augmentation and attributes. None of the 11,110 such entries has a second weapon or armor in its price.
- **Elsewhere the plainest item goes first:** by enchant, then without augmentation, then without attributes. Worn items never go.
- **Points** are asked before anything is taken, and paid after the transfer of the items, in the same move. What fits partly is filled up to the maximum and the rest is lost; what does not fit at all refuses the deal.
- **The right to the lists of a residence** is a value of `ShopTerms` too: the blacksmith of a castle (rank for the manor), its court magician and the support unit captain of a fortress (every member of the clan that
  owns it). Their pages asked it, the links behind them did not. Now the link calls the script, and the script opens the list with its terms. The blacksmith also served the leader of the clan that holds the nearest
  fortress; all nine blacksmiths stand in castles (`data/spawns/Castles`), so he no longer does. A game master needs no rank at the blacksmith; the other two ask for the clan of game masters too, as before.
- **NPC service `MULTISELL`:** the NPC in reach, in the same instance, the player standing and in no other deal, as for a shop. Before, five lists for any NPC could be used from anywhere once open. A game master
  has to be near too, but may open any list.
- **The bag is walked once** for "my items": the longest list has 3,805 entries. Measured on a CI runner, 80 different items: 3,290 µs before, 1,310 now. The longest list opened whole, 380 entries: 285 µs before, 377
  now, and 378 KB of garbage instead of 221. Preparing the lists when they are loaded was planned and dropped: it helps only lists opened whole, needs a second way for taxed ones and keeps 25,016 lines in memory.
- **557:** window and request come from servers of protocols near 557; no real client confirms them.

## Threat model

The attacker is a player with a changed client: they choose list, line, amount and the moment, and change the shown item in between. They do not choose the price, the item or the NPC. Out of scope: a game master.
