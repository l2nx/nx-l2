## Why

The exchange by a list (multisell) lived in a High Five client packet and in static methods of the XML loader, its window was a High Five packet built by hand. A 557 client could not open one. The deal could take
another item than the one shown, and took the price for points that did not fit.

## What Changes

- Slice `shop` holds the rules: `Multisells` opens, remembers and admits; `ExchangeByList` is the command, `MultisellShown` the event; both protocols cut it into their pages.
- `Points` says how fame, clan reputation and PC cafe points are paid and given.
- **Players:** exactly the item shown goes; where no enchant is shown, a plain item goes before an augmented one or one with attributes; points that do not fit at all cost nothing; a worn item no longer hides
  its twin in the bag; a deal needs the NPC near, and a refusal has a reason; who has lost the
  castle, the fortress or the rank no longer exchanges with its NPCs.
- For High Five every byte of the window stays.

Out of scope: multisells with a chance, which High Five does not have.

## Impact

- Slices `shop`, `npcservice`; `MultisellData` only loads; the scripts and the links of the pages call `Multisells`.
- `MultiSellChoose`, `MultisellWindows`, `PreparedListContainer`, `PreparedEntry` and `ItemInfo` of the multisell are gone.
