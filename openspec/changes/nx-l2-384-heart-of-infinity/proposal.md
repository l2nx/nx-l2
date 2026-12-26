# The Heart of Infinity on the script API

## Why

The attack on the Heart of Infinity and its defence are the last two scripts of the halls with tumors that extend the old `Quest` classes
(l2nx/nx-l2#384). They stand in the same hall, and each carries its own copy of it:

- 72 monsters, wards and coffins, six tumors and six bosses, number by number the same in both classes.
- The entry of a command channel, written out in both, although the Halls of Erosion have it in one place by now.
- What becomes of a tumor and the way through a destroyed one: again a copy of what `TumorHalls` does.
- Lists of destroyed tumors, a number of living ones and a text map beside them, all counting the same tumors.
- A sixth of the attack is a class of getters and setters for one run.

## What Changes

- `HeartInfinityAttack` and `HeartInfinityDefence` are rewritten under their names as `Script`, on the bean `TumorHalls` the Halls of Erosion brought.
- What stands in the hall moves into the two instance templates.
- `TumorHalls` gets three small additions, and `Speech` can fill in a name in a line of the shout channel (design §2).

Who may enter, what stands where, chances, times, numbers and lines stay as they are. What little is different, most of it for a game master, is in design §7.

## Impact

- **Code:** `chronicles/high-five/scripts` (`ai/areas/Gracia`), `chronicles/high-five/server` (`chat/Speech`).
- **Data:** the instance templates 121 and 122. No new file format.
- **API, database, other repositories:** none.

## Out of scope

- The Seed of Destruction and the energy seeds: each has a change of its own.
- `DestroyedTumors`, whose table has the rows of both Hearts already, and `Marches`: they are used as they are.
- Changes of the game: they have issues of their own.
