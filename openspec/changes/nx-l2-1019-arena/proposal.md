# Olympiad, heroes, Seven Signs, Underground Coliseum, lottery and Monster Race are repaired

## Why

Bugs found while reading the code, the pages and the data. None of them was played:

- a match of the Underground Coliseum goes on against a team that is dead to the last (l2nx/nx-l2#1021);
- two managers of the Coliseum register for the arena of the other level range (l2nx/nx-l2#1020);
- the page with the most wins of an arena shows the latest series (l2nx/nx-l2#1019);
- without an owner of the Seal of Strife both cabals get the penalty of the vanquished (l2nx/nx-l2#1029);
- a lottery can begin with a draw in the past, and it is drawn on Sunday, though the ticket sellers say Saturday
  (l2nx/nx-l2#1024);
- the pages and calls of the Monster Race speak of the wrong race (l2nx/nx-l2#1028);
- the Olympiad Host in the stadium offers buffs that are used up (l2nx/nx-l2#1026);
- the Monument of Heroes shows a former clan (l2nx/nx-l2#1023) and the oldest matches first
  (l2nx/nx-l2#1022);
- a team of three counts as one participant of the Olympiad (l2nx/nx-l2#1027), and a page has a button "Back" that does
  nothing (l2nx/nx-l2#1025).

## What Changes

- Seal of Strife without an owner: nobody gets a skill.
- Underground Coliseum: a match ends when the tower of a team falls and nobody of the team stands. Tarion registers for levels 70 to 79, Candice for
  50 to 59. An arena remembers its longest series.
- Lottery: the draw is the next Saturday at 19:00. A lottery under way keeps its day.
- Monster Race: the results list races that have been run. The odds after the finish have the number of their race. The end of the sale is not called
  a sale.
- Olympiad: the host says that all buffs are given, and leaves. Each member of a team counts. The button "Back" works.
- Monument of Heroes: a hero is shown with the clan, the crest and the alliance of the day of the choice, and all heroes with those of the day when one
  of them takes the status. The matches begin with the latest one.

> 🤖 Machine decision, 2026-12-26: no delta spec, instead of one for each area. No capability holds these rules yet, and the repairs add none: they
> make the server do what its own code and pages say. Not validated by a human.

## Impact

- **Players:** see above.
- **Game masters:** nothing.
- **Code:** `SevenSigns`, `UCTeam`, `UndergroundColiseumManager`, `LotteryManager`, `MonsterRaceManager`, `RaceManager`, `Hero`,
  `OlympiadManager` (the registrations); the script `OlympiadManagerLink`.
- **Data:** the pages `32514.htm` and `32516.htm` of the Coliseum, and the curators of two arenas in `UndergroundColiseum.xml`.
- **Settings:** none.
- **Database, API, other repositories:** none. A best team that is stored already stays until a longer series comes.
- **Order:** none.

## Out of scope

- Who hears that a party has been challenged to a duel.
- The page about missing Olympiad points, which speaks to the leader as if the points were the leader's own. It needs a text.
- Everything else the classes named here do.
