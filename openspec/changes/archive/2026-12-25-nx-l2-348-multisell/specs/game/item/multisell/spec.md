## Purpose

Exchanging items and points for others by a list an NPC, the community board or a game master opens.

Parent: `game/item`

## ADDED Requirements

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
