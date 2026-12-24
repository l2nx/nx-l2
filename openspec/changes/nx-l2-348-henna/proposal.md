# Hennas at a symbol maker, for both clients

## Why

- The slice `henna` keeps the hennas, but what a symbol maker shows and sells was in six packets of High Five. The client of 557 saw its hennas and could neither draw nor erase one.

## What Changes

- `henna/HennaMerchant` holds what a player sees, pays and gets. Both clients have the same six commands and are told the same events.
- The list of offers names as many rows as it has. A henna of another class is refused, not punished. The fee of an erasure is taken before anything changes.

## Impact

- **Specs:** new capability `game/character/henna`.
- **Code:** the slice `henna`; six packets of High Five are gone.
- **Players:** the client of 557 can draw and erase hennas.
- **Data:** none.

## Out of scope

- The henna windows only 557 has: joining, strengthening, a fourth slot.
