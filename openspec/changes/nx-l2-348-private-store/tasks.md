# Tasks

## 1. The deal

- [x] 1.1 Recorded bytes of a purchase, a package, a sale and a refusal on the old code.
- [x] 1.2 `StoreList` in `trade` with the comparison against the inventory; every reader of `TradeList` uses it, offline stores too.
- [x] 1.3 `BuyFromStore` and `SellToStore` on `ItemTransfers`, with the limit for transactions; a test for each refusal and its side.
- [x] 1.4 An item that leaves another way while the store is open leaves the list: test.
- [x] 1.5 Random purchases and sales of three players lose and make nothing: test.
- [x] 1.6 `TradeList` and `RequestTrade` are gone; the limits of `Player` go down.

## 2. Windows

- [ ] 2.1 View events for the lists and the sign, with the packets of today; the packets that set a list become commands.
- [ ] 2.2 A list opens whole or not at all: a test for each refusal, and that the last list stays.
- [ ] 2.3 The owner stands up when the store closes (#490): test for both ways into it.
- [ ] 2.4 The saved rows of an offline store come from the slice.

## 3. Proof

- [ ] 3.1 The crash test before and after.
- [ ] 3.2 Bots: purchase, sale, package, outdated list, full inventory, an offline store after a restart.

## 4. Docs

- [ ] 4.1 `trade` in `wiring-layout.md`; the capability in `docs/CLAUDE.md`.
