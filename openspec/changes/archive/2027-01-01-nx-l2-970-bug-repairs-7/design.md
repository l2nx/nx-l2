# Design

Thirteen tasks, one for each behaviour. Each repair sits where the fault is and adds no type. Each has a test that is red before it, and is designed
on the code that the changes before it leave.

## 1. The territory war and the castle siege (#970)

Designed on the `TerritoryWarManager` that `nx-l2-963-bug-repairs-6` (§2) leaves.

### 1.1 The gates of a fort

**Wrong.** The beginning of a war shuts and repairs the gates of castle and fort. The end does so for the castle only (`Castle.spawnDoor`). A gate of a
fort that was broken in the war stays broken until the next siege of that fort or a restart.

**Repair.** `end` calls `fort.resetDoors()` for every fort that was in the war, as the beginning does, but for a fort whose own siege is in progress
(`fort.getSiege().isInProgress()`): the end of that siege repairs its gates. `FortSiege` takes no registration from two hours before a war until ten
minutes after it. The two meet all the same when a game master begins one of them by a command, or when the settings make a siege of a fort longer.

**Test.** `TerritoryWarManagerTest`: at the end of a war the gates of the forts of both territories are reset, those of a territory that was not in
the war are not. Red before. Those of a fort in its own siege are not reset by the end.

**Cost.** At most the gates of nine forts, once in a war, as at its beginning.

### 1.2 The registrations of a missed war

**Wrong.** A server that is down for the whole length of a planned war plans the next one at its start (`takeUp`) and keeps the registrations. These
clans and mercenaries are in a war for which they never registered.

**Repair.** When the planned war lies in the past and its time is over, `takeUp` calls `planTheNextWar`, which begins with no registrations. The end of
a war and a war that does not begin do the same. A war that is still ahead keeps its registrations and its date.

**Test.** `TerritoryWarManagerTest`: a war of two hours was planned for three hours ago: no clan and no mercenary is registered, and the next war is
ahead. Red before. One that is planned for tomorrow keeps both.

### 1.3 A dead outpost

**Wrong.** An outpost cannot be hurt in the fight, but `//kill` ends it. `SiegeFlag.die` tells the war, and `removeClanFlag` knows the entries of flags
only. The territory keeps the dead outpost: the clan restarts at its place, cannot build another, and a restart of the server in the war stands it up
again.

**Repair.** `removeClanFlag` also empties the headquarters of the territory whose outpost is the one that has died. It looks for the outpost itself, not
for the castle of the clan: a clan can lose its castle in the war. The dead outpost also leaves the world at once, as a dead flag of a castle siege does:
a game master cannot revive one that the war no longer knows.

**Test.** `SiegeFlagTest`: a clan has a flag and an outpost. The outpost dies: the clan has no headquarters, `headquartersRows` names only the flag, and
the flag stays. Red before. The flag dies: the outpost stays.

### 1.4 The countdown of a war

**Wrong.** The messages of the last hour cut the time to whole minutes. The first one comes a second after the beginning, so a war of 60 minutes opens
with "59 minutes". The later ones come at 10 and 5 minutes, and one that comes a moment late says 9 and 4.

The timers count game time and the war ends by the wall clock, each cut to whole milliseconds. So a step can also find a millisecond more than it was
planned for. It is taken for the step before then, and tells the time twice.

**Repair.** `ScheduleEndTWTask` rounds the time that is left to the nearest second before it asks for the step. The three messages for minutes round up
from there, as the message above an hour does. The last one says the seconds.

> 🤖 Machine decision, 2026-12-26: the nearest second first, instead of rounding up alone. With a millisecond too much, 10 minutes would be told as
> 11. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the last hour is told as "60 minutes", instead of "1 hour". The step of the last hour has the message for minutes
> today. Not validated by a human.

**Test.** `TerritoryWarManagerTest`: the first message of a war of 60 minutes says 60. A war whose timers come a moment late says 60, 10 and 5 minutes
and 10 seconds, and so does one whose beginning is moved by a millisecond after its first message, each once. Red before.

### 1.5 The countdown of a castle siege

**Wrong.** `Siege.ScheduleEndSiegeTask` has the same steps. With more than an hour left it says "2 hours", whatever the length in the settings and
however much is left after a restart. Below an hour it cuts as the war did.

**Repair.** The same rule as in the war. The time that is left is rounded to the nearest second first. With more than an hour left it is then rounded up
to whole minutes: whole hours take the message for hours, anything else the one for minutes. The three messages for minutes round up. The steps stay.

> 🤖 Machine decision, 2026-12-26: a siege of 90 minutes ends "in 90 minutes", instead of in one hour or two. The countdown of the territory war was
> decided so. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: a few lines of its own in `Siege`, instead of a countdown that both share. The two have other messages and other
> listeners, and share only the rounding. Not validated by a human.

**Test.** `SiegeTest`: the message with 2 hours, 3 hours, 90 and 83 minutes left, each less a second; with 60, 10 and 5 minutes and with 10 seconds, each
less a moment. All but the first red before. With a millisecond more than an hour, 10 and 5 minutes and 10 seconds the same messages.

## 2. The commands of the territory war (#970)

Designed on the `AdminTerritoryWar` that `nx-l2-963-bug-repairs-6` (§1.4) leaves.

### 2.1 `//territory_war_start` without two castles

**Wrong.** The command sets the beginning to now. A second later `startTerritoryWar` finds fewer than two castles with an owner and begins nothing. The
next war is planned and the registrations go. The game master reads nothing.

**Repair.** `AdminTerritoryWar` asks for the territories that have an owner (`getAllTerritories`) first. With fewer than two it says "A territory war
needs two castles that have an owner." and changes nothing. During a war it says that one is on, as today, whatever the castles.

> 🤖 Machine decision, 2026-12-26: only the command asks, instead of the manager too. A war that comes to its planned hour without two castles still
> plans the next one with no registrations: that is no fault of the issue. Not validated by a human.

**Test.** `AdminTerritoryWarTest`: with no and with one owner the line, and the beginning stays. Red before. With two the beginning is now.

### 2.2 `//territory_war_time month`

**Wrong.** The argument is a number of months to move by; the page has the buttons -1 and 1. The command adds it to the number of the month and refuses
what is not in the same year.

**Repair.** The date moves by the months (`Calendar.add`). The command takes -11 to 11, all that could be taken before, and names these limits when it
refuses. A date in the past is refused as today. While a war runs, `month`, `day`, `hour` and `min` also refuse a date that is not later than its end,
and the message names that end.

> 🤖 Machine decision, 2026-12-26: `Calendar.add`, instead of a wider limit for the number of the month. It has no code of its own for the end of a
> month: 31 January and one month is the last day of February, where it was a day in March. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: a date up to the end of the running war is refused, instead of being taken and dropped: the end of the war
> (`setNextTWDate`) replaces it with the usual date without a word. Whoever changes the hour first may have to set the day before it. Not validated by a
> human.

**Test.** `AdminTerritoryWarTest`: a war on 10 December and `month 1`: 10 January of the next year; one on 10 January, while it is December, and
`month -1`: 10 December. Red before. `month 12` is refused and plans nothing. During a war a date before its end and one at its end are refused, and the
message names the end; a date after it is planned.

## 3. Other commands of a game master (#971)

### 3.1 What a raid boss of a game master is

**Wrong.** `//spawn` hands a raid boss to `RaidBossSpawnManager.addNewSpawn`. Two faults come from it:

- its respawn is given as 43200 and 129600. These are seconds, and the setters take milliseconds: it is back after 43 to 130 seconds;
- the manager keeps one state for each number. When a dungeon or a script brings a boss of the same number, its death counts as that of the entered
  one, and another appears at the place of the command.

**Who else calls `addNewSpawn`.** Only the load of the manager, for the 188 bosses of `RaidBossSpawns.xml`. `//spawn` refuses all of these, for the
manager knows them. What is left for the command are the other 156 raid bosses: those of dungeons and scripts, some that stand nowhere, and five of the
ordinary spawn files (25721, 29030, 29033, 29036, 29037), whose rows bring nobody: `SpawnData` leaves out raid bosses (l2nx/nx-l2#974). The manager stores none of them over a restart
(`stateRows`), and nothing else does.

**Repair.** A raid boss that a game master brings is a temporary one, and nobody remembers it. In `AdminSpawn`:

- `//spawn` brings it as it brings every other NPC (`bring`). The branch with `addNewSpawn` and the two delays goes;
- `bring` ends the respawn of a raid boss and sets its delay to 0, so that the windows with NPC information promise no return. So it comes once with `//spawnat` and `//circlespawn` too, where it was back after a minute.

The refusals stay: a boss the manager knows, and more than one of a kind with one command.

> 🤖 Machine decision, 2026-12-26: a temporary boss, instead of one that its manager keeps with the right delays. The manager would still take the death
> of each boss of a dungeon for that of its own. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: it comes once, whatever respawn the command names, instead of coming back after it. `//spawn` passes over this number
> for a raid boss today, and 60 seconds is what it takes when none is named. Not validated by a human.

**Test.** `AdminSpawnTest`: a raid boss the manager does not know, by each of the three commands, also with a respawn named: it comes, its respawn is
ended after it has come, and the manager is not told. Red before. An ordinary NPC goes on respawning.

**Noticed.** Two `//spawn` one after the other bring two of such a boss, as `//spawnat` does today. It comes with its full health. Its death gives what
it gives today, drop and raid points. After it nothing is planned and nothing is written: `updateStatus` passes over a boss the manager does not know.
As with every NPC of these commands, the place stays in the list of spawns until a restart.

### 3.2 `//spawn_misc`

**Wrong.** The room leaves out grand bosses. It brings a second one of each of the 188 raid bosses the manager knows, and the death of one in the room
counts for the one in the world.

**Repair.** The room leaves out every NPC that `RaidBossSpawnManager.isDefined` knows, alive or waiting for its respawn. No place is kept free for it, as
for a grand boss.

> 🤖 Machine decision, 2026-12-26: the bosses that are known, instead of all raid bosses. The room is there to show the NPCs, and the death of one of
> the other 156 counts for no boss outside it. Not validated by a human.

**Test.** `AdminSpawnTest`: a boss the manager knows does not come, and the next NPC takes its place. Red before. One it does not know comes.

### 3.3 `//create_coin` with a name nobody knows

**Wrong.** With a count the command does nothing when it does not know the name. Without one it says "This item doesn't exist.".

**Repair.** The question for the number goes, and `createItem` gives the same answer with a count.

**Test.** `AdminCreateItemTest`: an unknown name with a count: the line, and no item. Red before.

## 4. Transmog (#971)

Designed on the `CollectedLooks` that `nx-l2-963-bug-repairs-6` (§3.1) leaves. Transmog is off by default.

### 4.1 Looks go on weapons and armor

**Wrong.** `give` asks for the part of the item only. Arrows, bolts and lures are worn in the left hand, as a shield is. A shield look is paid for
and set on the stack.

**Repair.** For an `EtcItem` in the slot `give` answers `NOTHING_WORN`: "No item equipped in this slot.". Nothing is paid. `collect` leaves such items
out by the same question. `remove` stays: a stack that has got a look must be able to lose it.

**Test.** `CollectedLooksTest`: a shield look with arrows, with bolts and with a lure in the left hand: `NOTHING_WORN`, no look, nothing paid. Red
before. On a shield it is given.

### 4.2 The lure stays

**Wrong.** `give` and `remove` take the item off and put it on again. A lure goes with its rod (`PlayerInventory.moveWhatGoesWith`). Nobody puts it
back, for the player chooses it. That happens also when the price is not paid.

**Repair.** The item stays on. `give` and `remove` read it from the slot and change its look, and `putOn` goes. A look that has changed is told with
`broadcastUserInfo`, as `takeOff` and the change of a lure do: it reaches the player and those around. Until now the player was told because the item went
off and on.

> 🤖 Machine decision, 2026-12-26: no item is taken off at all, instead of a lure that is put back. A look changes nothing of what an item gives, and the
> cause of the fault goes for every weapon. Not validated by a human.

**Test.** `CollectedLooksTest`: a rod with a lure gets a look, loses one, and is asked for one without the price: the lure stays on. Red before. The
cases that ask for `broadcastInfo` ask for `broadcastUserInfo`; without a change nothing is told.

**Noticed.** A bow keeps the arrows that are on. What hangs on putting an item on, such as the reuse of a skill it gives, no longer begins with a change
of its look.

## 5. Baylor's Berserk (#971)

Designed on the script that `nx-l2-963-bug-repairs-6` (§5) leaves.

**Wrong.** Baylor makes a move every five seconds. The cast of Berserk (5224) can take longer than that, for it depends on his attack speed. He is not
yet under it at the next move, so he may choose another cast, which takes the place of the running one.

**Repair.** `act` makes no move while he casts Berserk, as it makes none while he casts Invincible.

> 🤖 Machine decision, 2026-12-26: Berserk alone, instead of every cast. His AI casts by itself between the moves, and a move that waits for all of that
> would change the fight. Not validated by a human.

**Test.** `BaylorsLairTest`: while the cast of Berserk runs, no move at 299 of 1,000 HP with the draws 51 and 32, nor at 149. After its end the next move
comes. Red before.

## Open questions

None.
