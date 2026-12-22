# A deal with a private store goes whole or not at all

## Why

- A purchase is cut to what is left without a word, and a sale to a store that buys leaves out what cannot go. The customer confirmed something else.
- When an item of a store is gone, its list locks itself: the sign stays, nobody can buy anything, and nobody is told why.
- The lists are fields of `Player` and outlive the store; the deal is 300 lines in a holder class of the network package.

## What Changes

- A deal is refused as a whole when the list has changed or room, weight or adena are short. The customer gets the reason and the list as it is now.
- The list is compared with the inventory of its owner before it is shown and before each deal. What is gone leaves the list, the rest stays on sale, and a store without anything closes.
- Selling a store something it does not ask for is refused and logged, no longer punished.
- A store opens with the whole confirmed list or stays closed with the reason. Rows used to disappear without a word, and too high a price was punished as cheating.
- An owner whose store has closed stands up, also when it is sold out or closes while they sit down (#490).
- The lists, the purchase and the sale move into the slice `trade`. `TradeList` disappears.

## Impact

- **Code:** `trade`, on the item transfers of the inventory (#467); two fields and four methods leave `Player`.
- **Players:** the bullets above. Prices and limits stay, and the windows look the same.
- **Data, API, other repositories:** none; offline stores keep their rows.

## Out of scope

- Private workshops and the sale of buffs, which are deals of their own already.
- The windows for protocol 557: this change gives them their events, the packets come later.
