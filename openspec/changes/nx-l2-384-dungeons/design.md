# Design

## 1. What the dungeons are

| Dungeon | Who enters | A run | Once a day |
| --- | --- | --- | --- |
| Jinia's hideout, 4 templates (140, 141, 145, 146) | one player with an early step of Q10284, Q10285, Q10286 or Q10287, sent by Rafforty | a talk with Jinia | no |
| Kamaloka, Hall of the Abyss, 11 templates | a party of 2 to 6, its leader asks; everybody within 5 levels of the hall and 1,000 of the leader | one boss, 30 minutes | one run over **all** halls |
| Kamaloka, Labyrinth of the Abyss, 8 templates | a party of 2 to 9, the same | two rooms, a small boss and a boss, 45 minutes | one run over **all** labyrinths |
| Rim Kamaloka, 11 templates (46 to 56) | one player without a party, within 5 levels; 1,000 PC cafe points where those are on | 20 minutes of hunting, then a prize by grade | one run over **all** levels |

The client fixes the texts of the refusals, the names and the pages. The page of the Pathfinder Worker says itself: "You will not be allowed
to re-enter until you have recovered, no matter which one you enter".

**The model.** A dungeon is a template (what stands where, how long, which effects stay) and a row of its script (what the script decides). A
run is a state object of its `ReflectionScope`. A kind of dungeon (hall, labyrinth, Rim Kamaloka) is the list of its templates, and the run
of the day belongs to the kind.

Rejected:

- One XML file for all levels of a kind: a new format with a reader and a schema, while `instance.xsd` holds everything today.
- The rows as datapack: they are numbers only the script understands (which skill weakens the boss, which id follows which).
- Seven labyrinths sharing one template because their rooms are the same: the template id is the identity of the run and of its lock.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `EntryRule.noneLocked(int... templates)`, beside `meeting` | the member is kept from none of these templates until its reset; message `C1_MAY_NOT_RE_ENTER_YET`. Asked of `Reentries.lockedNow` | both kinds of Kamaloka, Rim Kamaloka |
| `ReflectionEntry`, type `WHITELIST` of `removeBuffs` | takes buffs, triggered effects, toggles and debuffs of the player and its summon; leaves the listed skills, dances and songs, and whatever lasts through death | Kamaloka |
| `ReflectionScope.hasRun(Player)` | whether the player was let into a reflection of this template that still exists | the level is asked again of who comes back |
| `ReflectionScope.lockAfter(WorldObject inside, Duration)` | `Reentries.lockAll` of this reflection that long from now, also when it has closed by then | Rim Kamaloka |
| `ReflectionScope.clear(int reflection)` | every NPC goes and none comes back; for a timer that may run while nobody is inside, like `spawnGroup(int, String)` | Rim Kamaloka |
| `Spawns.neverBringBack(Npc)` | its place stays empty after its death | the first room of a labyrinth |

`enterTogether` locks and asks only its own template, so a script of a kind passes **all** templates of the kind to `noneLocked`. Without it a
player of level 28 could play three halls on one day.

No template uses `WHITELIST` today. Its present code removes effects that last through death (a vitality potion among them) and keeps
debuffs and toggles; the type `ALL` keeps what lasts through death, and so does Kamaloka.

> 🤖 Machine decision, 2026-12-25: `WHITELIST` removes exactly what Kamaloka removes today, instead of a list of its own in the script. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: `hasRun`, `lockAfter`, `clear` and `neverBringBack` are new methods of the services, because a script may neither
> reach `InstanceManager` nor change a spawn (spec 015, D9). Not validated by a human.

Coming back needs nothing new: `enterTogether` answers `RETURNED` to whoever has a run of this template, leader or not, before it asks
`mayBegin` and the rules. So the script asks `hasRun` and the level first, and `mayBegin` sends away who leads no party.

## 3. The templates

Everything is in `instance.xsd` already. **`activityTime` counts minutes, `emptyDestroyTime` counts seconds.**

| Template | Minutes | Empty, seconds | Effects | Groups |
| --- | --- | --- | --- | --- |
| hall | 30 | 300 | `WHITELIST` | `boss` |
| labyrinth | 45 | 300 | `WHITELIST` | `firstRoom` (9, back after 25 s), `secondRoom` (5), `miniboss`, `boss`, `wayOut` (32496) |
| Rim Kamaloka | 30 (20 of hunting, 10 for the prize) | 300 | none | `kanabions` (4, from level 70 on 6; back after 30 s, `heading="-1"`: any), `rewarder` (32485) |

- The whitelist of Kamaloka: 4322 to 4331, 5632, 5637, 5950, the buffs of the newbie guide and the birthday cake.
- In Kamaloka nobody wanders: `allowRandomWalk="false"` on the template. The boss has `onKillDelay="100"`.
- The first room holds nine monsters of the second id of the level; the shaman among them is the choice of the script (§5).
- `allowSummon` and `reenter` stay as they are.
- The numbers and places come from the arrays of the present scripts, which stand until the script of the dungeon is rewritten.

**No group is called `general`.** That one appears with the instance; any other name waits for the script. So a template can land before its
script: the old script places its own monsters, sets its own minutes, and nothing stands there twice.

> 🤖 Machine decision, 2026-12-25: named groups for all NPCs instead of `general` for those that come at once, so that templates and scripts are
> separate tasks. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: the entry point stays in the row of the script, not in `spawnPoints` of the template: the common entry takes a
> place, and would move the leader a second time for a template with `spawnPoints`. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: an empty run of Rim Kamaloka waits 5 minutes from its beginning on. Today it waits 5 seconds while the hunt lasts and
> 5 minutes after it; the old script names 5 minutes for both, its template counts seconds. Not validated by a human.

A test per kind reads the shipped files and holds every number of the table above, the id and the place of each NPC for all its templates.

## 4. Jinia's hideouts

One script `JiniaGuildHideout`, four rows: quest, last step before the end of the talk, template.

| Link | Quest | Steps let in | Template |
| --- | --- | --- | --- |
| `1` | Q10284 | 1 to 2 | 140 |
| `2` | Q10285 | 1 to 6 | 141 |
| `3` | Q10286 | 1 to 4 | 145 |
| `4` | Q10287 | 1 to 4 | 146 |

- Rafforty (32020) answers the links `1` to `4`. The eight pages that call `Script JiniaGuildHideout1` to `4` say `Script JiniaGuildHideout 1` to `4`.
- Who is at one of the steps enters its own run or a new one; at step 1 the quest goes on to step 2, with the entry. Anybody else gets
  no page and no run, as today.
- No party, no lock. The templates do not change.
- `quests/JiniaHideout`, the helper of the four quests, stays as it is.
- `RunsAfterALogoutTest` names the four classes: its test of the hideouts moves into the test of the new script.

Rejected: one script for each hideout with a common base, since a script is found by its class and four classes would remain.

## 5. Kamaloka

**The script** keeps its name; the pages and their links `0` to `18` stay. Each captain answers only the links of its own page.

> 🤖 Machine decision, 2026-12-25: a captain answers only the links of its page, instead of any of the 19. The script API ties a link to its NPC, and
> the pages offer nothing else. Not validated by a human.

- A row for each dungeon: template, level, entry point, boss, and for a labyrinth the first of its ids. The ids follow each other: shaman, first
  room, second room (22485 + 3n, 25706 for level 83), small boss (25616 + n, 25709), boss (29129 + 3n, 25710). The shaman's own id is never seen: it
  comes under that of the first room.
- A row for each kind: most players (6 or 9) and its templates, as literal lists `TEMPLATE_IDS_OF_THE_HALLS` and
  `TEMPLATE_IDS_OF_THE_LABYRINTHS`. `InstanceTermsTest` finds the script of a template by such a list.

**Entry.**

1. Who has a run of this template: the level is asked again, then back into it alone; the effects go again.
2. Else `mayBegin`: a party, its leader, not more players than the kind allows.
3. Else the rules: levels, near (1,000), `noneLocked` over the kind.
4. A new run: the groups appear, and whoever is put out later comes to where the leader stood (`setExit`; the run remembers the
   place for the way out).

**A labyrinth.**

- One monster of the first room, by chance, is the shaman. It looks like the others and does not come back. When it dies, the others do not
  come back either.
- The death of the shaman, an empty second room and the death of the small boss each put one skill on the boss: 5699, 5700, 5701, at
  level 1 to 7 by labyrinth (81 and 83 both 7).
- The Escape Device (32496) offers a party leader the way out (`32496.htm`) and tells the others that they are none (`32496-no.htm`). For a leader
  who belongs to the run it takes the members of the party who are inside to the exit. They stay members of the run.

**The end.** The death of the small boss or of the boss takes the run of the day, with the death itself (`died`, `Reentries::lockRunOf`). Five
minutes after the boss the run closes.

A kill is told seconds after the death, so a blow and a kill of one pass come in this order: death, blow, kill.

## 6. Rim Kamaloka

**The script** keeps its name; the pages and their links stay. A row for each level: template, level, entry point, id of the Kanabion (Doppler
and Voider follow it: 22452 + 3n), essences (item 13002, 2 to 17), and the item for each of the grades 1 to 5. The templates are a literal list
`TEMPLATE_IDS`.

**Entry.** One player without a party. Who has a run comes back into it, the level is asked again. A new one: no party, the level (with the
page `npc_rim_maker004.htm`), 1,000 PC cafe points where those are on (else `npc_rim_maker003.htm`), `noneLocked` over all levels. The points are
taken through `Points.PC_CAFE` once the run is made, never for a refusal or a return.

**The hunt.**

| Struck or killed | first blow over 40 % of its HP | killed | killed with an overhit |
| --- | --- | --- | --- |
| Kanabion | Doppler 5 % | Doppler 15 % | Doppler 30 %, Voider 10 % |
| Doppler | Doppler 5 %, Voider 5 % | Doppler 10 %, Voider 10 % | Doppler 30 %, Voider 30 % |
| Voider | Voider 5 % | Voider 20 % | Voider 50 % |

- One draw for each cell. Who is called stands where the other one was, 20 higher, runs and attacks the player with a hate of 9,999. It
  vanishes when nobody has hit it for 10 seconds; a Kanabion of the template does not.
- The first blow is a mark on the NPC, not its HP: they are taken before a script hears of the blow. The blow that kills counts too.
- Killed ones are counted by kind for the grade.

**The end.** Ten minutes after the entry the run of the day is taken (`lockAfter`), whether the player is still inside or not. After 20 minutes the
monsters go (`clear`), the Pathfinder Worker comes (`rewarder`) and the run closes 10 minutes later.

**The grade** is a class of its own, `RimGrade`, without a world: below 10 Kanabions 0, else (Dopplers + 2 × Voiders) / Kanabions + 1 in whole
numbers, at most 5. Grade 0 pays nothing. The prize is paid once in a run: the essences and one item by level and grade.

**Pages.** The six pages `npc_rim_maker002_*` name the price; today the script cuts it out of the text when PC cafe points are off. They get a
place `%price%`, which the script fills.

**Not taken over:** the answer of the worker with a page named after the castle (there is no such page) and the pages `GradeS` to `GradeF`
(no link leads to a talk that shows them; the link of the worker pays at once). The six files go in the last group of tasks.

> 🤖 Machine decision, 2026-12-25: what no player can reach is not converted. Not validated by a human.

## 7. What players notice

- A refusal at the captain is heard by the whole party, as at every dungeon with the common entry; today only the leader reads it.
- A game master is not asked for the lock, the level and the distance.
- A run of before that everybody has left does not keep a player out of another dungeon.
- Effects are taken in portions, all before the first fight.
- With PC cafe points on, the whole remark about the price stands in the colour of the number.
- A run of Rim Kamaloka that its player leaves during the hunt stays open for 5 minutes.

The first three are the rules of the common entry (spec 015 §2), which this change does not touch.

## 8. How the old behaviour is kept

**Recorded** on the started server against the old scripts, green there and red for eight deliberate breaks (commit d4d4b49207):

| Dungeon | Recorded |
| --- | --- |
| hideouts | nobody without the quest; the first and the last step let in, the step after it does not; step 1 becomes 2 |
| Kamaloka | refusals: no party, no leader, too far, wrong level, too many; one run a day over the labyrinths, a hall still open; only the buffs of the newbie stay; a hall has a boss and nothing else and closes 5 minutes after it, both players where the leader stood; the first room fills again while the shaman lives |
| Rim Kamaloka | one run a day over the levels; refused with a party |

The scenes that stood before cover a whole labyrinth of level 39 and a whole run of Rim Kamaloka of level 40.

**Not recorded, so a test of the script pins it** with the values read from the old class before it is replaced: the summon loses its
effects too; the level is asked of who comes back; every grade at its borders; all 55 prizes; a called monster that nobody hits
vanishes after 10 seconds; every cell of the chances above.

- **A task needs no scene.** Its tests play the script with `ScriptPlay` and hold the recorded outcomes of the tables above. The old class is in its
  worktree and is read there.
- **The scenes follow in one task at the end** (group 5), because all of them lie in one file, `ReflectionScenes`, and they ask the old scripts by
  the old API: a converted script is asked through its link.
- **Each script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **The frozen list of old scripts** is not touched by a task: fewer violations than listed are allowed. The last group cleans it.

> 🤖 Machine decision, 2026-12-25: no delta specs. What a dungeon does stays, the differences of §7 are rules of the common entry that are written
> down in spec 015. The lasting rules of the three dungeons go to `docs/specs/017-game-rules.md` with the last group, where the terms of Kamaloka
> stand. Not validated by a human.

## 9. Cost on the world loop

- A run of Rim Kamaloka looks once a second at the monsters it has called, a handful; no timer for each blow.
- The entry moves the first member at once and the others in turns; effects and the removal of NPCs go through `MassWork`, as in every
  reflection.
- Nothing grows with the number of players online but `hasRun`, which walks over the open reflections once for a click at a captain, as the
  common entry does.

## 10. A finished run closes with its last player (l2nx/nx-l2#899)

`ReflectionScope.closeOnceEmpty` came with Kamaloka (§5). Five scripts that were converted before this change need it too: the quests of
Pailaka (128, 129, 144), quest 727 and `SufferingCourse`. Their old classes set, at the end of a run, the duration and the empty time 0, so
the run closed with the last player who left. The conversions kept only the duration (`endIn`): a finished run that everybody has left
stays open for the empty time of its template, up to 5 minutes, or for the rest of its duration.

- Each of the five calls `closeOnceEmpty` where it calls `endIn`.
- The old class of each script is read in the history of its file first. A script whose old class did not set the empty time to 0 stays as
  it is and is named in the report.
- Each script gets a test that fails without the call.

## Open questions

None.
