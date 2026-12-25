## Why

What a player drops lies there until somebody takes it, and every restart of the server deletes it without a word. A player who laid something down for a friend loses it, and on a server that never restarts the ground only fills up.

Issue: [#786](https://github.com/l2nx/nx-l2/issues/786). Decision of the owner, 2026-12-24.

## What Changes

- What a player lays down survives a restart and lies there for a week, a setting.
- The limits of what players may leave on the ground count over a new login and a restart too.
- The drops of monsters stay as they are: gone after ten minutes, and with a restart unless `l2nx.loot.ground.monster-loot-saved` is on.
- One setting, the lifetime of what a player drops, replaces two that asked whether the ten minutes hold for players too.
- A meter tells how many things of players and of monsters lie on the ground.

## Impact

- `ground_items` knows which character laid a thing down, instead of whether it is protected. The baseline is edited in place, so a database of a stand is made anew.
- `General.ini`: `AutoDestroyPlayerDroppedItemAfter` is new, `DestroyPlayerDroppedItem` and `DestroyEquipableItem` are gone.
- `docs/specs/003-engine-core/persistence.md` §4.2, `docs/public/{en,ru}/operations.md`.

## Out of scope

- Who may take a thing of a monster, and for how long: it does not change.
- What is dropped inside an instance comes back in the common world, as before.
