# Sending freight with the 557 client

## Why

- Whom to send items and what may be sent was in packets of High Five. The client of 557 could take freight out and not send any.

## What Changes

- `freight/Freights` shows the characters of the account and what may go to the chosen one, and checks what is sent. Both clients have the same two commands and are told the same events. The sending itself (`WorldFreight`) is as before.
- An open window of an enchant is closed, as at a warehouse, and no longer punished. Every refusal is told.

## Impact

- **Specs:** `game/item/warehouse`, sending is new in it.
- **Code:** the slice `freight`; two packets of High Five are gone.
- **Players:** the client of 557 can send freight.
- **Data:** none.
