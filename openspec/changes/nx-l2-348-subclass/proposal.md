# Subclasses are a slice of their own

## Why

- Everything about subclasses is spread over the village master, which holds the pages and the rules, and `Player`, which holds the state and makes the change.
- A replacement removes the old subclass before it knows whether the new one can be added, and what other parts keep for the old class is not always forgotten.

## What Changes

- The slice `subclass` has the rules, the pages, the classes of a character and the three actions: add, change, replace.
- What a class is left with, its effects and cooldowns, is kept by `SkillSaves` next to the learned skills.
- Each action decides first and changes afterwards. A refused one leaves the character as it was.
- What belongs to a replaced class goes with it, in the same action.

## Impact

- **Code:** `Player` and `VillageMaster` lose their part of it. The scripts of class transfers call what they called before.
- **Players:** the menu no longer takes anybody off the waiting list of the Olympiad, only the action does. A new subclass starts without the recipes, items and cooldowns of the one it replaces.
- **Data, API, other repositories:** none.

## Out of scope

- The certificates of a replaced subclass: they stay as they are until it is known what the original game does.
- Class transfers by quests: only the step itself is in the slice.
