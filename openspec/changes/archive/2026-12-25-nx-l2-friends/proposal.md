# Friends and the block list for both clients

## Why

- Friends and the block list are fields of `Player` and packets of the High Five client. A client of protocol 557 sees neither.
- Each side of a friendship is stored with its own character. A server that dies between the two saves leaves a friendship only one of them knows about.
- The community board ends a friendship through the class of a packet.

## What Changes

- First delivery: friends are a component of the slice `friend`; inviting, answering, ending, listing, showing and talking are commands, and what the clients see are view events, for both protocols.
- A friendship begins and ends for both in one transaction, also when one of them is not in the game.
- The window of friends shows level and class of those who are away: one query for the whole list.
- Second delivery: the block list and the refusal of all messages move the same way.

## Impact

- **Code:** `friend` gets its state, commands and events; `Player` loses the friend list, later the block list. `PlayerPersistenceManager` changes two characters together.
- **Players:** a player of the 557 client has friends. The High Five client gets the same packets; the list at the entry comes a moment later when a friend is away.
- **Data, API, other repositories:** none.

## Out of scope

- The contact list: an address book of the mail.
- The memo and the details of a friend in the 557 client.
