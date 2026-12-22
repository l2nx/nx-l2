# Design: deals with a private store

1. **The list belongs to the store.** Rows (an item or a template, count, price), title and "sold as a whole" are a component of the slice `trade`. The last list stays when the store
   closes, because the owner's window shows it again.
2. **A purchase and a sale are one class each,** `BuyFromStore` and `SellToStore`. Each compares the request with the list, builds the transfers and hands them over in one call. Rejected: one class
   for both directions; who gives, who pays and whose limit counts are different in every line.
3. **Whole or not at all** (decision D18 of the programme). Rejected: row by row, with a report of what was left out. The customer confirms a sum, not a set of attempts.
4. **No locked lists.** The lock hid that an item was gone. The comparison with the inventory before showing and before a deal finds it however the item left, so nobody who takes an item has to
   know about stores.
5. **A list has an edition, and a customer the one they have seen.** Handle, count and price do not say what an item is worth: its owner can close the store, lose the enchant and open again. Rejected:
   to keep what the item looked like in each row, since the row is new too when the store opens again.
6. **The reason names the side.** Too little adena or room of the owner is told to the customer openly: a refusal of the whole deal cannot be understood otherwise.
7. **A foreign template is no proof of cheating.** It moves nothing. The log keeps a warning.
8. **The window of the owner obeys the rule of a deal:** the whole list or none, with a reason instead of a punishment. A list that is refused leaves the last one as it was.
9. **Closing a store raises its owner,** in `PrivateStores.close` and nowhere else. Sitting down takes 2.5 seconds, and what is asked for meanwhile is done right after it (`SitAnimation`), for every
   player and not only for owners. Rejected: to shorten the animation, which the client plays anyway.
10. **A duel stands in the way of a store through `StoreObstacle`.** Duels already know the stores, so the stores cannot know the duels.
11. **Two deliveries:** the deal on today's windows, then windows, signs and events.

| Commands                                       | View events                                               |
| ---------------------------------------------- | --------------------------------------------------------- |
| `BuyFromStore`, `SellToStore`                  | `SellListShown`, `BuyListShown` for a customer            |
| `OpenSellStore`, `OpenBuyStore`, `EditBuyList` | `SellListEditorShown`, `BuyListEditorShown` for the owner |
| `WriteSign`, `CloseStore`                      | `StoreSignShown` over the head of the owner               |

## What is standard

`ItemTransfers`, components, commands and view events of spec 003, the limit for transactions. Nothing new is built.

## Threat model

A customer or an owner with a changed client who sends any packet at any time, and both together. They want an item without its price, a price without its item, or a customer who pays another
price than the window showed. One command at a time runs on the world loop, and a deal is saved in one commit. Out of scope: a price the customer has read and accepted.

## Open questions

None.
