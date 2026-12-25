# Ten repairs of quests and places

## Why

A second reading of repaired issues found what was still open in them, and five faults beside them. All were read in the code, none was played:

- the crystal of Daimon and the food of Bumbalump cannot be had again after they were laid (l2nx/nx-l2#870, quests 604 and 625);
- the victory over the Dragonkin Remnants depends on the party of who strikes last (l2nx/nx-l2#877, quest 693), and in quest 726 not
  everybody inside has won (l2nx/nx-l2#877);
- one draw of a hundred gives no bone in quest 233 (l2nx/nx-l2#868), and a lost totem stops that quest (l2nx/nx-l2#930);
- of two trackers called in quest 275 the second counts for nothing (l2nx/nx-l2#932);
- a sponsor who has quest 118 or 123 open cannot pay for the apprentice (l2nx/nx-l2#929);
- who has a rest that buys nothing cannot quit quest 311 (l2nx/nx-l2#852);
- a stranger chases the werewolf of another player away in quest 227 (l2nx/nx-l2#931);
- four places still teleport a crowd in one pass of the world loop (l2nx/nx-l2#765);
- a confidant who leaves the clan stops the lord in quests 708, 709, 711 and 716 (l2nx/nx-l2#933).

## What Changes

- Quests 604 and 625: the giver gives the offering again when the boss may be called and the trophy is missing.
- Quests 693 and 726: everybody who was let in and is inside at the end has won.
- Quest 233: every draw gives a bone, and Somak gives the totems and the remains again.
- Quest 275: each tracker takes one parasite and gives its fangs.
- Quests 118 and 123: the smith speaks with a sponsor about the apprentice first.
- Quest 311: it can be quit with fewer than ten cores and 24 amulets.
- Quest 227: a stranger no longer chases the werewolf of another player away.
- The camps of two clan halls, both open seeds of Gracia and the rooms of the Tower of Naia: players are sent away in turns. The close of a
  seed no longer throws out who fights in an instance, as in the battle of quest 693.
- Quests 708, 709, 711 and 716: the lord chooses another confidant when the first has left the clan.

> 🤖 Machine decision, 2026-12-26: no delta spec, instead of one for each repair. No capability holds these rules yet, and the repairs make the
> code do what its pages, its data and spec 015 say. Not validated by a human.

## Impact

- **Code:** `chronicles/high-five/scripts` (`OfferingCourse`, `MountedTroop`, `ClanOathCourse`, `Confidants`, `EnergySeeds`, `TowerOfNaia` and the
  quests 227, 233, 275, 311 and 726) and `chronicles/high-five/server` (`ResidenceHallTeleportZone`, `SeedOfInfinity`), with their tests.
- **Order:** the repairs of 118 and 123 and of the confidants come after the task `lord-helpers` of `nx-l2-888-ward-and-quest-repairs`.
- **Players:** all repairs can be noticed but the one of the four places, where only the pause for the others goes and the battle
  of quest 693 goes on when the seed closes.
- **Data, API, database, settings, other repositories:** none.

## Out of scope

- The chances of quest 281, which l2nx/nx-l2#868 names: they follow spec 015 already (design §4).
- The script of the battles of quest 693 stays one of the old API.
- Teleports of a single party.
- The other places of l2nx/nx-l2#765: they follow.
- The other points of l2nx/nx-l2#852 and l2nx/nx-l2#870.
