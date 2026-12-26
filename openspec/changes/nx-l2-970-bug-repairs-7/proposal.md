# The territory war, raid bosses of a game master, two countdowns, Transmog and Baylor are repaired

## Why

Bugs found while reading the code. None of them was played:

- territory war: broken gates of a fort stay broken, a missed war keeps its registrations, a dead outpost stays the headquarters, two commands
  refuse or fail without a word, and the countdown is a minute short; the countdown of a castle siege always says "2 hours" (l2nx/nx-l2#970);
- a raid boss that a game master brings comes back within minutes, or a second time in another place (l2nx/nx-l2#971);
- `//create_coin` can say nothing, Transmog puts looks on arrows and takes a lure off, and Baylor breaks off his own cast (l2nx/nx-l2#971).

## What Changes

- Territory war: its end repairs and shuts the gates of the forts too. A war the server has slept through takes its registrations with it. A dead
  outpost is no headquarters.
- Both countdowns say the time that is left, rounded up to whole minutes.
- `//territory_war_start` says that a war needs two castles with an owner. `//territory_war_time month` goes across a new year.
  During a war `//territory_war_time` refuses a date that is not later than the end of that war.
- A raid boss that a game master brings is a temporary one: its manager does not hear of it, and it comes once. `//spawn_misc` leaves out the raid
  bosses that are in the world already.
- `//create_coin` answers to a name it does not know.
- Transmog: a look goes on weapons and armor only, and the item stays on while its look changes.
- Baylor ends his Berserk before his next move.

> 🤖 Machine decision, 2026-12-26: no delta spec, instead of one for each area. No capability holds these rules yet, and the repairs add no
> rule: they make the server do what its own code and data say. Not validated by a human.

## Impact

- **Players:** the forts are whole after a territory war. The countdowns are right. A clan that registered for a war that never took place registers
  again. With Transmog on, a change of a look no longer takes the item off.
- **Game masters:** what the commands above do and say.
- **Code:** `TerritoryWarManager`, `Siege`, `AdminTerritoryWar`, `AdminSpawn`, `AdminCreateItem`, `CollectedLooks`, `BaylorsLair`.
- **Database schema, settings, data, API, other repositories:** none.
- **Order:** each repair comes after the changes that touch the same file: `nx-l2-888-ward-and-quest-repairs`, `nx-l2-940-bug-repairs-3`,
  `nx-l2-941-bug-repairs-4`, `nx-l2-956-bug-repairs-5` and `nx-l2-963-bug-repairs-6`; besides, `nx-l2-895-code-quality-rules` (`AdminSpawn`),
  `nx-l2-900-bug-repairs` and `nx-l2-915-bug-repairs-2` (`AdminCreateItem`), `nx-l2-384-town-scripts` (`CollectedLooks`) and
  `nx-l2-384-dungeons-3` (`BaylorsLair`).

## Out of scope

- The doors of a castle whose catapult had fallen, after a restart in a war (l2nx/nx-l2#970, point 2): repaired by `nx-l2-956-bug-repairs-5`. A castle
  without an owner is no longer in the war that goes on, and its doors stay shut. `TerritoryWarManagerTest` holds the case.
- `//circlespawn` and fake players (l2nx/nx-l2#971, point 4): while they are switched off the server loads no template of a fake player, and the
  command says "NPC not found.". `nx-l2-17-extra-functions-go` takes them out altogether.
- An outpost that a game master deletes instead of killing it.
- The month of `//setsiegetime`, which ends at the new year too.
- Everything else the classes named here do.
