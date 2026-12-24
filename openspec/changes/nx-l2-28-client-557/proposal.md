# A 557 player loses nothing of the first day

## Why

- Every view event reaches both clients, and every command but one can come from both. What is still a packet of High Five, 85 kinds of the server and 67 of the client, reaches a 557 player in neither direction: the adapter drops it and counts it.
- So a 557 player cannot finish the tutorial, name a pet, crystallize an item, open the community board, write a petition or fight a duel, and sees others at a wrong place after a charge.

## What Changes

- Each of these packets becomes a view event or a command of its slice. A High Five client gets the same bytes as before, a 557 client its own frame.
- One table for both clients: an event or a command, its bytes in protocol 267 and in 557 (`BothClientsTest`).
- Level, SP and karma go to the player with its whole state, no longer in a packet of their own before it.
- What a player needs on the first day comes first (tasks, sections 1 to 7), then what needs a date: sieges, the Olympiad, territories, manors, events.

## Impact

- **Code:** the slices the packets belong to, a new slice `petition`, both adapters, `libs/protocol-p557`.
- **Players with the High Five client:** the same, but for the numbers above, which arrive with the next update of the own state.
- **A refusal is always told,** where it was silent before: a name for a pet that is not there, trying on with karma, an item that cannot be crystallized. The client waits for an answer.
- **The lists of a siege** leave out a clan that is dissolved: it broke the count of the attackers, and the list of the defenders was not sent.
- **Trying on** goes by the rule of what a race may wear: a Kamael sees the weapons of its race on itself, others do not. A forged list is punished like any other that does not exist.
- **The other matches of the Olympiad** open for a viewer who asks for them in the arena. The request had no handler.
- **The words of a hero** are stored without the spaces around them, and only then their length counts.
- **The crops a player may sell** are listed by their id. The order used to be that of a hash table.
- **The level of a pet** reaches its owner and those who have it as their target see its new health; the other viewers were told level and health too, which no client shows.
- **Players with the other client:** what section 1 of the tasks lists.
- **Data:** none.

## Out of scope

- Systems High Five does not have.
- The sorted lists of a warehouse: an addition that is off by default, and the 557 client sorts by itself.
