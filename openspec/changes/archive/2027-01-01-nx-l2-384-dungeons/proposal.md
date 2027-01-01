# Jinia's hideouts, Kamaloka and Rim Kamaloka on the script API

## Why

Six dungeon scripts still extend the old `Quest` classes (l2nx/nx-l2#384): the four hideouts of Jinia's guild, Kamaloka (both halls in one
class) and Rim Kamaloka. What they are lies in the wrong places:

- Kamaloka is 19 dungeons written as one index into eleven parallel arrays; Rim Kamaloka is 11 written the same way. To see one dungeon a
  reader has to count to the same position in every array.
- Their instance templates hold almost nothing, and the script overrules part of what they do hold: a template says 45 minutes, the dungeon
  lasts 30.
- "One run a day, whichever level" is decided by comparing the display names of instances.
- The four hideouts are the same class four times.

## What Changes

- The common entry of a reflection gets what these dungeons need: a rule over several templates, removing effects by the list of the
  template, and three small abilities of a reflection and a spawn (design §2).
- What a dungeon **is** (minutes, monsters, places, effects that stay) goes into its instance template. What the script **decides** stays a
  small table in the script, one row for each dungeon.
- One script `JiniaGuildHideout` with four rows replaces four classes.
- `Kamaloka` and `RimKamaloka` are rewritten under their names; the grade of a run in Rim Kamaloka becomes a function without a world.
- Five scripts converted earlier (Pailaka, quest 727, the Hall of Suffering) close a finished run with its last player again
  (l2nx/nx-l2#899, design §10).

The rules players know stay: who may enter, what a run costs, how long it lasts, what it pays. The few things they can notice are listed in
design §7.

## Impact

- **Code:** `chronicles/high-five/scripts` (`instances/JiniaGuildHideout*`, `instances/Kamaloka`, `instances/RimKamaloka`),
  `chronicles/high-five/server` (`reflection`, `world/spawn`).
- **Data:** 30 instance templates of Kamaloka and Rim Kamaloka, eight quest pages, six pages of the Pathfinder Worker. No new file format and no change of
  `instance.xsd`.
- **API, database, other repositories:** none.

## Out of scope

- The other instanced zones of l2nx/nx-l2#384: each has a design of its own.
- The quests Q10284 to Q10287 around the hideouts: they are on the script API already.
- A leader board of Rim Kamaloka: its page exists, no link leads to it.
- New numbers for the game: chances, times and prizes stay as they are.
