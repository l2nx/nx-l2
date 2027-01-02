# The games for many players on the script API

## Why

The six games of `custom/events` still extend the old class `Event` (l2nx/nx-l2#384): Capture the Flag, Team vs Team, Deathmatch, the elpies, the rabbits and the race. What they are is hard to see:

- The first three are one game three times. Who may sign up, the draw of the teams, the countdown, the dead who get up, the idle who are put out, the prize and the way home stand in 660, 948 and 1,367 lines, mostly word for word.
- Their state is static: a match that was cancelled hands what is left of it to the next one.
- A team match hears of every player who walks through the Coliseum for an event, also of those of another match.
- `RestartPoints` looks through the listeners of a dead player for a script of the class `Event`, to ask it to raise the player.
- The elpies, the rabbits and the race each keep a flag of their own for "it runs" and a timer that they have to cancel.

## What Changes

- One course for the three games of the arena, `ArenaEvents`, from the sign-up to the way home. `Deathmatch`, `TvT` and `CtF` are scripts that say what differs, in a table and a few methods (design §3 to §6).
- `Elpies`, `Rabbits` and `Race` are rewritten under their names as `Script` (design §7 to §9).
- Whatever begins by a schedule or by the word of a game master is known to `EventStarts`. The commands `//event_start`, `//event_stop` and `//event_bypass` ask it (design §2).
- An event on which a player is raises that player itself: `EventPlayers` knows how, and `RestartPoints` no longer looks for a script.
- The common code gets a few small methods (design §2).
- The class `Event` goes, with the last script that extends it.
- The rules of the events stand in design §11: who is on the list runs the race and runs it on foot, a chest opens once, an address has its places in each game, who leaves a match comes back outside.

Chances, numbers, places and times stay as they are; one line is new, for a racer who has left the way. Six failures of the old classes are repaired with the rewrite, since the new shape cannot have them: two matches at a time disturb each other, a cancelled match decides the next one, a team that gives up in the wait does not end the match, the rabbits never
end when their game master leaves, the arena begins without custom NPCs, and a team game that does not run can be stopped. These repairs and the small differences that a player or a game master can notice stand in design §11. The repairs of 1 January stay: the dead of an arena get up whoever
has killed them, and nobody is on two lists at a time.

## Impact

- **Code:** `chronicles/high-five/scripts` (`custom/events`, `AdminEvents`, `ScriptText`), `chronicles/high-five/server` (`event`, `playerevent`, `combat`, `reflection`, `world/movement`, `world/combat`,
  `world/casting`, `loot`, `managers`, `InstanceWorld`, `EventMonster`, `Party`; `mechanics.script.Event` goes).
- **Data:** seven zones of the Coliseum get an id. Five pages that never open and two texts that are never told go. The format of `config.xml` stays.
- **API, database, settings, other repositories:** none.

## Out of scope

- `Wedding`, the seventh script of the folder: the change `nx-l2-384-services-and-events` is about it.
- The Underground Coliseum, Kratei's Cube and the Block Checker: they are no scripts of this folder and are only asked who is on their lists.
- The slips of the old scripts that design §12 names: each gets an issue of its own.
