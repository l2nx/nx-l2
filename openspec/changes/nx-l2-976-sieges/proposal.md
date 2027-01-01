# Sieges, fortresses, clan halls and the manor: eleven faults are repaired

## Why

Bugs found while reading the code and the data. None of them was played:

- the leader of a clan that reaches level 4, or gets one of level 4 handed over, cannot build a headquarters before the next login
  (l2nx/nx-l2#994);
- a territory war takes the sides away from a castle or fort siege under way, and the end of a fort siege can switch off a war there
  (l2nx/nx-l2#976);
- a territory ward that a servitor breaks goes to nobody (l2nx/nx-l2#980);
- the envoys of the castles come back to a captured fortress a minute after they have left, and some NPCs stand twice (l2nx/nx-l2#988);
- the mercenary managers of Aden and Rune show the limits of the small castles (l2nx/nx-l2#991);
- a clan that leads the sale of a clan hall is not told of a raised bid (l2nx/nx-l2#992);
- a click on a sale that is over opens a page of placeholders (l2nx/nx-l2#987);
- Rainbow Springs takes the War Decrees of a clan that is being dissolved and does not register it
  (l2nx/nx-l2#993);
- a seed never takes on a monster of a far lower level (l2nx/nx-l2#989);
- the party reads the number and the name of a harvest the wrong way round (l2nx/nx-l2#990).

## What Changes

- The leader of a clan has the siege skills from the lowest level at which a clan may take part in any siege. They come and go at once, with the
  level of the clan and with the lead.
- In a castle or a fort with a siege of its own the sides are those of the siege, also during a territory war.
- The end of a fort siege leaves the zone alone when a territory war has taken it meanwhile. Who stays inside gains the fame of the war, or none when they are
  not in it.
- The owner of a servitor gets the ward the servitor has broken.
- When a fortress has decided about its contract, the envoys leave for good, until the next capture. NPCs that stand already are not brought again.
- The mercenary managers of Aden and Rune open their own pages.
- Whoever led the sale of a clan hall is told of every higher bid of another clan.
- For a sale that is over the auctioneer tells that there is no such sale, and opens no page.
- Rainbow Springs refuses a clan that is being dissolved before it takes anything. Who is no leader reads that the leader has to come.
- A seed takes with a chance of at least one percent.
- The message about a harvest names the number and the item in their places.

> 🤖 Machine decision, 2026-12-26: no delta spec, instead of one for each area. The repairs add no rule: they make the server do what its own code, pages and
> messages say. The living spec of clan members (`game/clan/member`) names when the siege skills come, not from which level, and stays as it is. No capability
> holds the other rules yet. Not validated by a human.

## Impact

- **Players:** see above. Nobody loses anything by the change.
- **Game masters:** `//pledge setlevel` gives the leader the siege skills from level 4 on, not from level 5.
- **Code:** `SiegeManager`, `ClanLeadership`, `ClanGrowth`, `ClanMember`, `SiegeSides`, `FortSiege`, `SiegeZone`, `TerritoryWard` (the NPC), `Fort`,
  `ClanHallAuction`, `Auctioneer`; the scripts `RainbowSpringsChateau`, `CastleMercenaryManager`, `Sow`, `Harvesting`.
- **Data, settings, database, API, other repositories:** none.
- **Order:** after `nx-l2-972-bug-repairs-8`, whose §2.3 keeps a territory war out of a castle or fort in its own siege.

## Out of scope

- The gates of a castle or fort in its own siege during a territory war: `Hostility.attacksDoor` still judges them by the territories (#976).
- The line about circlets of `//setcastle` (#976), and the siege guard that stops at its heal (#980).
- When the registration for Bandit Stronghold and the Beast Farm opens, and fame for clan halls.
- Everything else the classes named here do.
