# Design

Sixteen tasks, one for each behaviour. Each repair sits where the fault is and adds no type. Each has a test that is red before it, and is designed on the
code that the changes before it leave.

## 1. The territory war (#941)

### 1.1 Every territory of the war is cleaned up

**Wrong.** `TerritoryWarManager.end` looks for the castles that have an owner at that moment and cleans up only those. A territory whose clan was
dissolved in the war is not among them: the zones of its castle and fort stay active and belong to the war, its guards and its headquarters stay standing.
With fewer than two owned castles left nothing at all is cleaned up.

**Repair.** The war remembers who is in it. `startTerritoryWar` keeps its list of the territories that begin in a new field `atWar`, once it is sure that there
are two of them: a war that does not begin has nobody in the list. The second search for owned castles in `end` goes, and with it the question whether
there are two.

- **Doors, guards and zones** of the castle and the fort: `end` goes over `atWar` with the steps of today, and forgets the list. It is empty before the next war
  is planned, and asks for no owner, so a castle that has changed hands in the war is cleaned up like the others.
- **Headquarters and wards:** `end` goes over all nine territories with the steps of today. A clan that gets a castle without an owner in the war is in the war
  from then on (`getRegisteredTerritoryId`), may set up its outpost and hold a ward, and its territory is not in `atWar`. In a territory that has
  neither, these steps change nothing.

A war that was over by the time the server came up again (`endMissed`) has nobody in the list: after a start no guard stands, no zone is active and each ward
is where it belongs already.

> 🤖 Machine decision, 2026-12-26: the zones and guards of those that began, instead of all nine territories. A castle that had no owner was not in the war,
> and its fort may be in a siege of its own at that hour. Not validated by a human.

**Test.** `TerritoryWarManagerTest`: two territories begin a war, one loses its clan, the war ends: the zones of both castles and both forts are inactive and
have no siege, the guards and the headquarters of both are gone. Red before. The same when both have lost their clans. A castle without an owner at the
start gets one in the war: its zone is not touched, its headquarters are gone. The case for the headquarters that is there stays as it is.

**Noticed.** After the war nobody is in a siege zone or fights guards at the castle and the fort of such a territory.

### 1.2 A war that is moved closes the channel

**Wrong.** The channel of the territories opens 20 minutes before the war (`fighting = registered`). When the war is moved to a later date after that,
nobody closes it: it stays open until the end of the moved war.

**Repair.** `ScheduleStartTWTask` runs a second after each new date. When more than 20 minutes are left and the open channel is that of the coming war
(`fighting == registered`), it closes it. The channel of a war that has ended stays open for its ten minutes: `end` has put a new `registered` in place by then.

**Test.** `TerritoryWarManagerTest`: a war in 15 minutes opens the channel; moved to the next day, it is closed after a second. Red before. Moved from 15 to
10 minutes, it stays open. The cases for the ten minutes after a war stay.

**Rejected.** To close it in `planWar`: a war that is moved by some minutes would lose its channel for a second.

**Noticed.** The channel closes when a game master moves the war away, and opens 20 minutes before the new date. What asks for it, the disguise scrolls and the
transformations, cannot be used in between.

### 1.3 `//territory_war_end` without a war

**Wrong.** The command sets the start of the war to its length ago. While a war runs, that ends it. Without one the task of the start finds a war that is
over and plans nothing: the coming war has no timer any more.

**Repair.** In `AdminTerritoryWar` the command asks `isTWInProgress()` first. Without a war it changes nothing and tells the game master "No territory war is
in progress."

**Test.** New `AdminTerritoryWarTest`: without a war the date is not touched and the line is told, red before; with one the date is set as today.

**Rejected.** The question in `setTWStartTimeInMillis`: the start of the server hands it a date that has passed too, on purpose.

### 1.4 Who carries a ward and has no territory

**Wrong.** Ward Transport (847) at an outpost asks for the headquarters of the caster's territory. A clan that has lost its castle in the war has the
territory 0, and `getHQForTerritory(0)` fails.

**Repair.** In `TerritoryWarSuperClass.onSkillSee` a caster without a territory reads `INVALID_TARGET`, and nothing else happens. The ward stays with its
carrier.

> 🤖 Machine decision, 2026-12-26: the message `INVALID_TARGET`, instead of a new text. It is the one the data of the skill give for a target that is no
> outpost (`msgId="109"`), and for this carrier no outpost is one. Not validated by a human.

**Test.** `TerritoryWarSuperClassTest`: a caster of the territory 0 finishes 847 at an outpost: the message, no failure, the ward still with the caster. Red
before.

**Rejected.** `getHQForTerritory` answers `null` for a territory that does not exist: the player would still hear nothing.

## 2. The drop of the kindred of Fafurion (#942)

The Dark Water Dragons stand on the Isle of Prayer, in the open world. What the kindred leaves, a Water Dragon Scale, is what the Crystal Caverns need.

**Wrong.** `DarkWaterDragon` keeps the handle of the killer only. When that player is not in the game two minutes later, nothing is dropped.

**Repair.** Each blow at the dragon remembers the party of who strikes (`Parties.partyOf`, the attack hook). The kill is told only seconds after the death, and
the killer may have left the party by then; the last blow that is told is the one that kills. `Rescue` keeps the handles of the killer and of everybody in that
party, the killer first. The drop is made for the first of them who is in the game. A killer alone who has left gets nothing, as today. The time between the
death and the kill stays.

> 🤖 Machine decision, 2026-12-26: the party of the last blow, instead of the party after the two minutes. The killer who has left is in no party any
> more that could be asked. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the first who is in the game, wherever they are, instead of the nearest one. It is asked of the killer in the same
> way today, and the drop lies at the kindred for the whole party. Not validated by a human.

**Test.** `DarkWaterDragonTest`: the killer has left, the party before the kill is told, a member of it has the drop, once. Red before.
The killer is there: the killer has it. The killer was alone and has left: no drop, and the kindred goes.

## 3. Kratei's Cube (#948, #944, #949)

Designed on the code that `nx-l2-940-bug-repairs-3` (§3) leaves in `KrateiArena`: `registered` for the next match, `players` for the running one, an end in
portions.

### 3.1 One player, one arena

**Wrong.** `addRegisterPlayer` asks its own two lists only. Who gains a level into the range of the next arena is put on a second list, and
`KrateiCube` knows the last arena only.

**Repair.** `addRegisterPlayer` refuses everybody for whom `KrateiCube.arenaOf` names an arena, whichever it is. That takes the place of the look into its own
lists: a player has the entry from the registration until the match ends or the player leaves. The Entrance Manager answers with the page of today, "You are
already registered." (`32503-04.htm`).

**Test.** `KrateiArenaTest`: a player of one arena is refused by another one, while registered and while playing, and leaving the game takes them off the
only list. Red before.

**Noticed.** Who has gained a level cancels the registration first, and then registers for the next arena.

### 3.2 The registration ends when the arena is full

**Wrong.** `maxPlayers`, 25 in the data of each arena, is read and never asked for.

**Repair.** `addRegisterPlayer` refuses when `maxPlayers` are registered for the next match. Who plays the running one does not count. The Entrance Manager
tells who is refused and is in no arena `YOU_CANNOT_REGISTER_BECAUSE_CAPACITY_HAS_BEEN_EXCEEDED`; who is in one reads `32503-04.htm` as before. A place that
becomes free can be taken again. `getMaxPlayers`, which nobody calls, goes.

> 🤖 Machine decision, 2026-12-26: the message of the client, instead of a new page. The client has no page for it, and Handy's Block Checker says the same
> in the same case. Not validated by a human.

**Test.** `KrateiArenaTest`: with a greatest number of two the third is refused; after a cancellation the third is taken; players of the running match do not
count. New `KrateisCubeManagerTest` beside the Entrance Manager: the message for a full arena, the page for who is registered already. Red before.

### 3.3 The start goes in portions

**Wrong.** `gather` teleports everybody of an arena into the waiting room in one pass, and `startEvent` everybody into the arena, with ten effects each. One
timer does it for all three arenas.

**Repair.** Each of the two ways is a piece of `MassWork` for each player, of the kind `CROWD`, in the order of registration. Pieces of a kind keep
their order, so the waiting room always comes before the arena.

- **Into the waiting room:** the teleport of today. Who becomes a player and the countdown stay in the pass of `gather`.
- **Into the arena:** the teleport, the effects, the points, the scores and the closed restart points, as today. The scores are the one object of today, made
  in the pass of `startEvent`: nobody has a point yet.
- **Who has left the match** before their turn (`isPlaying`) is not moved. A scroll of escape, the Match Manager and the end of the game take them off the list.
- **The match begins with the last piece of the arena,** for everybody at once: the doors, the watchers, the three timers and `activeNow`, which are the rest of
  `startEvent`. Until then the doors are closed, as the end of a match leaves them, and the Match Manager lets nobody in, as today before a start.
- **Points count while the match runs:** `addPoints` asks for `activeNow` too. The monsters of the arena stand there all the time.

The pieces belong to nobody: a piece of a player is done before their death, as with the way out at the end of a match.

> 🤖 Machine decision, 2026-12-26: a piece for each player and way, instead of the arenas one after the other. A full arena would still be one pass. Not
> validated by a human.

> 🤖 Machine decision, 2026-12-26: doors, watchers, timers and points begin when the last one is in, instead of in the pass of the timer. All players of an
> arena then have the same match, however long the crowd takes. Not validated by a human.

**Test.** `KrateiArenaTest`, with `BusyMassWork`:

- while another crowd has the time nobody is moved in the pass of `gather` and of `startEvent`, and in their turn all are, in the order of registration. Red
  before;
- who leaves the match while waiting is not moved;
- while one still waits no door opens, the arena is not open for those who come back and a kill brings no point; after the last one all three are as today, and
  the match lasts 20 minutes from then.

The cases that give points before the start (`fight`) start the match first, and leave no timer of it to the case that counts the timers.

**Cost.** Two pieces for each player at the start and one for each arena. With time to spare all of it is done in the same pass as before.

**Noticed.** Nothing, but for a fraction of a second in which the last ones still stand outside and the doors are closed.

## 4. Recipes (#945)

### 4.1 One recipe for the Pata (60%)

**Wrong.** The recipes 138 and 436 name the same item, 5008, and are equal but for one line: 436 can bring two Patas. `getRecipeByItemId` answers with
138, so 436 can never be learned.

**Repair.** 138 goes from `Recipes.xml`. The item says itself which one is meant: `recipe_id` is 436.

A character who has learned 138 no longer finds it in the book, and nothing else changes for them: `RecipeBooks` loads the row,
leaves out what the datapack does not have and does not count it, and a shortcut to it does nothing. The item can be used again.

> 🤖 Machine decision, 2026-12-26: no migration of learned recipes from 138 to 436. There is no server yet whose players would lose one. Not
> validated by a human.

**Test.** `RecipeItemsTest`: no item is named by two recipes. Red before, for 5008 alone.

**Noticed.** The recipe can bring two Patas, as the one with 100% does.

### 4.2 A recipe nobody knows says so

**Wrong.** Sixteen items have the handler `Recipes` and no entry in `Recipes.xml`. The handler finds nothing and is silent.

- 10382 to 10396 are recipes of Icarus weapons. Their `recipe_id` is 872, the Dynasty Blade: a value that only fills the place. No data say what they need.
- 3038, "Blueprint: Summon Mechanic Golem", is no recipe. It is what an Artisan brings to learn a skill, and no other blueprint of that kind has a handler.

**Repair.** The handler `Recipes` tells the new text `RECIPE_UNKNOWN` when there is no recipe for the item, and uses nothing up: "Nobody knows this recipe yet. It
was not used." The item 3038 loses the handler.

> 🤖 Machine decision, 2026-12-26: a text of the server, instead of a client message. The client has none for a recipe that does not exist; the
> disguise scrolls say it in the same way. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the blueprint becomes an item without a handler like the others, instead of a recipe that is unknown. Nobody could
> ever make it known. Not validated by a human.

**Test.** New `RecipesTest`: an item without a recipe tells the text and stays in the bag. Red before. `RecipeItemsTest`: whatever has the handler is named by a
recipe or is an item of the type `RECIPE`. Red before, for 3038 alone. `ScriptTextTest` and `LanguageFilesTest` hold the four languages.

## 5. A run that has closed takes nobody in (#946)

**Wrong.** `ReflectionEntry.enterTogether` brings the group in one after the other with `Parting.sendAway`, which asks before each teleport whether the
member may still enter (`run::isAllowed`). The list of who may enter outlives the run, so the answer is yes also when the run is closed.

**Repair.** The question before each teleport becomes: the run is still there (`InstanceManager.getWorld` of its number) and the member may enter it.
`destroyInstance` takes the run off that map at once, while the instance itself waits for its last NPC. The number of a run is never given again. Who is
refused is shown again where they stand, by `Parting` as it is.

The comment at `enterTogether` says that the place is asked for "also after the run has closed": that half goes, and the half of the case in
`ReflectionScopeTest` that plays it (`enterTogether_shouldAskTheStateOfTheRunForEachMember_alsoWhenItHasClosedBeforeTheTurnOfOne`).

**Test.** `ReflectionEntryTest`: the run closes after the second member, the third is not teleported. Red before. The cases for a group keep what they say;
their stage remembers a run that is added. The stages of the scripts that let a group in do so already.

**Rejected.** To clear the list when the run closes: the reentry lock of who was let in is set from it after that too (`lockAfter`).

**Cost.** One look into a map for each member, twice.

## 6. Nobody is taken back into a run they have left (#953)

**Wrong.** Two scripts teleport a player with `Movements.teleport`, "within the reflection the creature is in", from a timer. Who has left meanwhile is in
the open world, and lands at the coordinates of the dungeon there.

**Repair.** The timer asks `ReflectionScope.isInside(player)`, which is there, and does nothing for who is no longer inside.

- `SSQDisciplesNecropolisPast`, 27 seconds after the last film.
- `PailakaSongOfIceAndFire`, one second after the zone of the temple is left.

> 🤖 Machine decision, 2026-12-26: the template is asked for, instead of the number of the run. Who has begun a new run of the same dungeon within these
> seconds stands at its entrance, and that is where the timer leads. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: a condition in both scripts, instead of a new method of `ReflectionScope`. It is one call of what is there. Not validated by
> a human.

**Test.** `SSQDisciplesNecropolisPastTest` and `PailakaSongOfIceAndFireTest`: the player leaves before the time is over and is not moved. Red before.

## 7. No setting makes a script wait longer than a day (#951)

**Wrong.** `TimerScope` refuses a timer of more than a day. Four waits come from settings without an upper bound: the gathering of Antharas, the calls of the
undead in the Hall of Erosion, and the Soul Devourers of the Heart of Infinity, where the delay is added for each dead tumor. The gathering of Valakas is
the same setting for a script that still has the old timers.

**Repair.** `@DurationMax` beside the `@DurationMin` that is there. The check of the settings at the start of the server, and at a `//reload`, refuses more and
names the setting.

| Setting | Default | At most |
| --- | --- | --- |
| `l2nx.raid-boss.antharas.gathering` | 20m | a day |
| `l2nx.raid-boss.valakas.gathering` | 30m | a day |
| `l2nx.gracia.erosion-defence.undead-interval` | 60s | a day |
| `l2nx.gracia.heart-defence.devourer-interval` | 60s | 12 hours |
| `l2nx.gracia.heart-defence.devourer-delay` | 10s | 2 hours |

The hall has six tumors, and one that revives is no longer counted: 12 hours and six times 2 are a day, which `TimerScope` still
takes. The bounds stand in the `@param` lines too, and the page of the settings is written anew from them (`writeSettingsReference`).

> 🤖 Machine decision, 2026-12-26: a bound for each of the two settings of the devourers, instead of a check of their sum. It needs no code, and the
> message names one setting. A server that wants 20 hours between two devourers cannot have them; a run of the hall is far shorter. Not validated by a human.

**Test.** `GameSettingsTest.Limits`: 25 hours for each of the first three, 13 for the interval and 3 for the delay are refused by name. Red before.
`SettingsReferenceTest` holds the page.

**Rejected.** `TimerScope` waits longer: a timer of days is lost with each restart, and that is why it refuses them.

**Noticed.** Nothing with a setting that works today.

## 8. A deleted trap has no timer (#952)

**Wrong.** `unSummon` and `triggerTrap` cancel `trapTask`, `deleteMe` does not. An instance that closes deletes its NPCs with `deleteMe`.

**Repair.** The four lines that cancel the task become one private method of `Trap`, `stopLookingAround`. `triggerTrap`, `unSummon` and now `deleteMe` call it.

**Test.** `TrapTest`: a trap with a skill is made and deleted: the loop has as many timers as before it. Red before.

**Noticed.** Nothing.

## 9. The fight with Latana ends (#954)

Designed on the converted script (`nx-l2-384-dungeons-2`, §9). What it remembers of the fight stays: "begun", "angry", the timers of the fight and those of
her pose.

**With her death.** `kill` is told seconds after the death, so it comes too late for this. `died` is told with the death itself: if the fight has begun, it cancels
the timers of the fight and of the pose. For that both belong to the fight:

- the end of an opening film, which gives her the pose once more, becomes a timer of the fight instead of one of its own;
- so does the stun that follows its mark by 2.01 seconds. A mark that lies there goes at its time.

A dead Latana sees nobody, so no sight begins the rounds again.

A blow that kills is told after `died`. `answerTheBlow` does nothing for a Latana who is dead: it already did not make her angry, and now it begins no fight
either. Her last film and the supporter come with `kill` as before.

**When the player has left.** Each round asks first whether the player is still in the reflection of Latana. If not, the timers of the fight end. The stun asks the
same. Who comes back is seen by her again and the rounds go on after 3 seconds: that is the way of a new login, and it is there. A blow at her brings them back
in the same way, since she sees nobody farther away than 300.

**The camera.** Its end belongs to the camera alone and is set when the film begins, at the time of today: the length of the film and the seconds it stays.
The pictures belong to the camera and the player as before.

> 🤖 Machine decision, 2026-12-26: a round finds out that the player has left, instead of a new hook for leaving a reflection. No other script needs one,
> and until the first round nothing of the fight reaches a player outside but the film. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the camera of a film nobody watches goes at the end of the film, instead of at once. No second owner has to be told, and
> nobody is there to see it. Not validated by a human.

**Test.** `PailakaInjuredDragonTest`:

- she dies in the middle of the rounds, during an opening film and between a mark and its stun: no pose, no cast and no mark after it, before `kill` is told
  too. Red before;
- the player is in the open world at the time of a round: no mark, no cast, no pose, and nothing later. Red before. Between a mark and its stun: no stun. Back
  inside and seen, or with a blow from out of her sight, the rounds go on after 3 seconds;
- a logout in the middle of each film: the camera goes at the end of it. Red before. The case of a new login expects that too;
- the tables of the pictures and of the rounds stay as they are.

**Noticed.** Her body lies still. Who has left sees no more marks.

## 10. An unknown place of a teleport list (#955)

**Wrong.** `TeleportHolder.getLocation` promises `null` for a place the list does not have, and throws. The warning in `doTeleport` never runs.

**Repair.** `getLocation` answers `null` for a number below 0 or beyond the list.

**Test.** `TeleportHolderTest`: the places -1 and 1 of a list with one place: no failure, no teleport, the bag as it was. Red before.

**Noticed.** Nothing. The log has the warning with the player, the place and the list.

## Open questions

None.
