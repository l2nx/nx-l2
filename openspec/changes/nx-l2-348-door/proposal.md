# Opening a door is the matter of a slice of its own

## Why

- `Door` opens and closes itself, its group and the door that hangs on it, and runs two kinds of timers. It can become a thing without a will only when somebody else does that.

## What Changes

- `door/Doors` opens and closes doors: alone, with their group, with the door that hangs on them, by themselves after a time and by the clock.
- `Door` keeps whether it is open. The scripts and the sieges call `Doors`.

## Impact

- **Code:** the slice `door`; about a hundred calls in scripts, instances and sieges.
- **Players, data:** none.

## Out of scope

- The door on `WorldObject`: it waits for the components of HP and defence.
