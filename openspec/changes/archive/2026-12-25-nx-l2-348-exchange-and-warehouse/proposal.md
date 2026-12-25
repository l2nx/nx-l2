# The exchange and the warehouse leave `Player`

## Why

The hand-to-hand exchange and the open warehouse are fields and methods of `Player`, and what they do is spread over packets, dialogs and `TradeList`. Three things follow:

- Protocol 557 gets neither window: the code sends High Five packets, there are no events and no commands.
- Whether an exchange may go on is asked in some places and forgotten in others: the answer to a request checks less than the request (#480).
- The window of a warehouse is a copy of the moment it was opened, and a player whose copy is outdated is punished for it (#479).

## What Changes

- An exchange becomes one object that both players share, in a slice `exchange` with commands and view events.
- Everything that ends an exchange stands in one place, and it is asked while the exchange is open, not only at the confirmation. An exchange now also ends by death, teleport, walking
  apart, an opened private store or warehouse, and an offered item that is gone.
- The answer to a request is held to the same conditions as the request.
- Requests for an exchange get the limit that other questions to a player have.
- The open warehouse becomes a kind (own, clan, freight) in a slice `warehouse`; the four places that open a window go through one.
- The right to a clan warehouse is asked at every deposit and withdrawal. Whoever withdraws what is no longer there is told so and not punished.

## Impact

- **Code:** `Player` loses about 4 fields, 16 methods and 110 lines [G]; `TradeList` keeps only the list of a private store. The dialogs of the warehouse keepers and of the fort move to
  the new entry.
- **Players:** the bullets above; everything else looks as today on High Five.
- **Protocol 557:** can show both windows once its records exist.
- **Data, API, other repositories:** none.

## Out of scope

- **How items move.** Each slice has one method that moves them, with today's `transferItem`; the common operation of the inventory (#467) replaces its body.
- **The containers** (own warehouse, freight, refund), how they are loaded and saved: they belong to the inventory (#467).
- **Requests between players in general** (party, friends, duel, command channel): one mechanism for all of them, which moves later. The exchange only stops being mentioned in it.
- **Sending a package to another character.** It stays in `freight`.
