# A castle that is given up, the territory war, two timers, the Fenril Hounds and a respawn that never comes are repaired

## Why

Bugs found while reading the code and the data. None of them was played:

- a clan that wins a second castle stays the owner of the territory of the first (l2nx/nx-l2#972);
- territory war and siege: a war is lost when the server comes up in its last second, messages are told twice, a war disturbs the siege of a fort or a
  castle, a revived flag stays standing, and the two commands for a date fail without a number (l2nx/nx-l2#973);
- the four Fenril Hounds stand nowhere, and the data name a second place for Blackdagger Wing (l2nx/nx-l2#974);
- the windows with NPC information promise the return of an NPC that comes once (l2nx/nx-l2#974).

## What Changes

- A castle that a clan gives up for another goes the way of every castle that loses its owner, its territory too.
- Territory war: a war that is over before it could begin plans the next one. Each message of the countdown to a war comes once. A castle or a
  fort in the middle of its own siege is left alone by a war. A clan flag that dies is gone.
- Castle siege: its countdown ends with it.
- `//territory_war_time` and `//setsiegetime` answer with their usage when the number is missing or wrong. `//setsiegetime month` goes across a new
  year. Both pages lose the button for day 0.
- The Fenril Hounds Kerinne, Freki, Uruz and Kinaz are raid bosses with a respawn of seven days. Blackdagger Wing comes from a dragon vortex alone.
- An NPC that a game master brings for once has no respawn delay.

> 🤖 Machine decision, 2026-12-26: no delta spec, instead of one for each area. No capability holds these rules yet, and the repairs add no
> rule: they make the server do what its own code and data say. Not validated by a human.

## Impact

- **Players:** four raid bosses in the Hall of Flames. The territory of a castle without an owner says so. The countdowns are right.
- **Game masters:** what the commands above do and say. `//spawn` refuses the four hounds, as every raid boss that has a place in the world.
- **Code:** `Castle`, `TerritoryWarManager`, `Siege`, `AdminSiege`, `AdminTerritoryWar`, `AdminSpawn`.
- **Data:** `RaidBossSpawns.xml` gets four rows, `spawns/Others/25_14.xml` loses four and `spawns/Others/23_21.xml` one. The pages
  `territorywartime.htm` and `castlesiegetime.htm` lose a button.
- **Database:** no change of the schema. The table of the raid bosses gets a row for each hound, as for the others.
- **Settings, API, other repositories:** none.
- **Order:** after `nx-l2-970-bug-repairs-7` and the changes it follows.

## Out of scope

- Who is a friend and who an enemy at a castle or a fort during a territory war. `SiegeSides` goes by the territories at all of them, also in the middle
  of a siege of their own, and `SiegeSidesTest` holds that.
- `SpawnData`, which leaves out raid bosses without a word. No row of the data depends on it any more, and a test holds that.
- An unknown castle in `//setsiegetime`.
- Raid points for the hounds. Their data name none.
- Everything else the classes named here do.
