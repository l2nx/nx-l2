# What a siege makes of a door is a rule of the siege

## Why

- `Door` knows castles, forts, clan halls and the Seal of Strife. It cannot stop being a creature while these rules sit in what it overrides.
- The slice `siege` has no code yet; the old one lives in `mechanics.siege`.

## What Changes

- `siege/Gates` answers four questions about a door: whose enemy it is, who can hurt a wall, what the Seal of Strife makes of its defence, and who is told when it is destroyed.
- `Door`, `DoorStat` and `DoorShown` ask it.

## Impact

- **Code:** the first class of the slice `siege`. The rest of the sieges follows with its own changes.
- **Players, data:** none.

## Out of scope

- Who may attack a door: that is a matter of hostility and stays there.
- The door on `WorldObject`: it waits for the components of HP and defence.
