# Tasks

## 1. Exchange: new files

- [x] 1.1 `exchange`: `Exchange`, `Exchanges`, the commands and view events of the design, a test for each command and each refusal.
- [x] 1.2 The one question "may it go on?", with a test for every reason of the three requirements about the end of an exchange.
- [x] 1.3 The property test: random offers, confirmations and interruptions of two players; the sum of items and adena stays, and nobody gets what was not shown before the confirmation.

## 2. Exchange: into the game (after train 29)

- [x] 2.1 #480 as a commit of its own, with its test.
- [x] 2.2 The four packets become commands, `P267` gets its mappers; the packets sent are the ones of today: golden tests. Four messages (requested,
  denied, busy with another, reported) name the other player as the rest of the exchange does: by the name it shows. After a finished exchange both
  clients are shown their whole inventory (`showLater`, #467), as today: a test that both are told.
- [x] 2.3 Fields and methods leave `Player`; every reader asks `Exchanges`. `TradeList` loses partner and confirmation; a private store still locks its list.
- [x] 2.4 `RequestKind` requests no longer ask about an open exchange.

## 3. Warehouse

- [x] 3.1 `warehouse`: the component, one entry for the four places that open a window, the commands and the event, a test for each refusal.
- [x] 3.2 #479 as a commit of its own, with its test.
- [x] 3.3 A member dismissed with an open window can neither deposit nor withdraw: test.
- [x] 3.4 The packets become commands, the dialogs and the fort use the entry; fields and methods leave `Player`.

## 5. Docs

- [x] 5.1 The module table and the edge `exchange`/`trade` in `wiring-layout.md`, in the commits that create the slices.
- [x] 5.2 The lines of the changes in the capability map of `docs/CLAUDE.md` point at the living specs.

## Not done when this was archived (2026-12-25)

The code is on `main`; these checks are still to be made.

- 4.1 The crash test before and after each of the two parts.
- 4.2 The real client: an exchange, the own and the clan warehouse, freight, a fort.
