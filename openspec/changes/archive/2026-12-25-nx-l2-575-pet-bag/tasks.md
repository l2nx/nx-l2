## 1. The bag

- [x] 1.1 `WatchedBag` holds what the inventory of a player noted; the inventory uses it, its tests stay as they are.
- [x] 1.2 The bag of a pet notes its changes from the moment its owner is shown the pet; nothing else builds the packets.
- [x] 1.3 Four commands with a test for each refusal; both protocols send them.

## 2. Proof

- [x] 2.1 Crash test: a part of a stack given, the pet eats, the pet is sent away with items and called again; the server is killed at each commit.
- [x] 2.2 A bot of each protocol: a wolf gets food and a sword, eats, gives a part back, is sent away and called again, and the client shows what the bag holds.

## Not done when this was archived (2026-12-25)

The code is on `main`; these checks are still to be made.

- 2.3 A real 557 client shows the window of the bag.
