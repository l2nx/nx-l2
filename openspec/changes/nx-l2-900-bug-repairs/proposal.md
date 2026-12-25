# Ten small bugs are repaired

## Why

Ten bugs and one gap in the tests, each small and independent of the others. All were found by reading or in a live run:

- the game master command `//create_item` names the asked amount when the bag took less (l2nx/nx-l2#900);
- a player who dies at the end of a match in Kratei's Cube is moved back into the waiting room after it (l2nx/nx-l2#908), and the door timer
  of the arena goes on after the match (l2nx/nx-l2#909);
- the fire of a guard mage over an area hits the defenders who stand beside its target (l2nx/nx-l2#902);
- a load bot says yes to every question the server asks in words (l2nx/nx-l2#912);
- an NPC whose spawn point a script has moved comes back at the old place (l2nx/nx-l2#910);
- `FormulasTest` reads the datapack root while other tests may have moved it (l2nx/nx-l2#898, point 1);
- two seals of the Chamber of Delusion have one name (l2nx/nx-l2#893);
- the recipe of quest 503 cannot be handed to the dwarf who is to use it (l2nx/nx-l2#891, the line of quest 503);
- a character whose creation loses the answer of its commit stands in the list without its first items (l2nx/nx-l2#843);
- no unit test reaches what the death of a player costs (l2nx/nx-l2#630, the class `Death`).

## What Changes

- Game master: both texts of `//create_item` and its sister commands name what arrived in the bag.
- Kratei's Cube: the end of a match raises the fallen, ends their countdowns and closes the doors once.
- Sieges: no area skill of a guard harms a player its guard spares.
- Load bots: a bot agrees only to the question that names a command it has sent.
- Spawns: a moved spawn point counts from the next appearance on.
- Chamber of Delusion: instance 129 is called "Delusion Chamber (Southern Seal)".
- Quest 503: the recipe 14854 can be traded.
- Creation of a character: an insert whose answer was lost is made again until the database answers; nobody enters with the character before
  that.
- Tests: a read lock for `FormulasTest`, and the price of a death in `DeathTest`.

> 🤖 Machine decision, 2026-12-25: no delta spec, instead of one for each area. No capability holds these rules yet, and the repairs add no
> rule: they make the server do what its own code, data and pages say. Not validated by a human.

## Impact

- **Code:** `chronicles/high-five/server` (`KrateiArena`, `Skill`, `Spawn`, `PlayerPersistenceManager`), `chronicles/high-five/scripts`
  (`AdminCreateItem`), `tools/load/protocol-p267` (`GameWorld`), each with its test.
- **Data:** one name in `InstanceNames.xml`, one flag of the item 14854.
- **API, database schema, settings, other repositories:** none.

## Out of scope

- The line of quest 386 in l2nx/nx-l2#891 stays as it is: the number the issue doubts has no source. The line of quest 335 is not touched
  either.
- Point 2 of l2nx/nx-l2#898 (`CursedWeaponFallJdbcTest` runs without the setting it names).
- The other names of `InstanceNames.xml`: the list of the client is not in the repository, so that point of l2nx/nx-l2#893 stays open.
- The other classes of l2nx/nx-l2#630.
- The rewards of Kratei's Cube.
