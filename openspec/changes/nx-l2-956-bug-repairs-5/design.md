# Design

Sixteen tasks, one for each behaviour. Each repair sits where the fault is and adds no type. Each has a test that is red before it, and is designed on the
code that the changes before it leave.

## 1. Commands of a game master (#956)

### 1.1 `//delete_item` and `//use_item` without an argument

**Wrong.** Both cut the argument out of the command at a fixed place. Without one that fails, and so does a word that is no number. The game master
reads "Exception during execution".

**Repair.** In `AdminCreateItem` both answer with their usage when the argument is missing or is no number, and do nothing else:
"Usage: //delete_item <objectId> [count]" and "Usage: //use_item <objectId>".

**Test.** `AdminCreateItemTest`: each command without an argument, with a space only and with a word: the usage, no failure, the bag as it was. Red before.

### 1.2 `//summon` with a count below 1

**Wrong.** For an NPC the command says "This is only a temporary spawn", and then a condition around the call does nothing for a count of 0 or below.
For an item it says nothing at all.

**Repair.** `AdminSummon` answers a number or a count below 1 with its usage, before it says anything else. The condition around the call goes.

What is left of it is the number 1000000, which stands for the NPC 0: it opens the page of the spawns, as `//spawn 0` does.

**Test.** New `AdminSummonTest`: an NPC and an item with the counts 0 and -1: the usage alone, and no other command is called. Red before. With the count 2
the command of today is called for both.

### 1.3 `//list_spawns` and `//list_positions` with more than one space

**Wrong.** `AdminSpawn` splits the command at each single space. Two spaces before an id make an empty word, the id becomes the last of three words
and is taken for the number of a place.

**Repair.** It splits at any number of spaces, as `//spawn` does.

**Test.** `AdminSpawnTest`: `//list_spawns  20001` and `//list_positions  20001` list the places, and with a number behind the id they lead there. Red
before.

**Noticed.** The buttons "goSpawn" and "goPosition" of the main menu with an empty field look for the NPC 1 instead of one without a name. There is
none, and the answer is the same.

### 1.4 `//spawn` of several raid bosses

**Wrong.** The manager of the raid bosses brings one of each kind. The command hands it a spawn of five, one comes, and the answer is "Created".

**Repair.** In `spawnMonster` a raid boss with a count above 1 is refused, beside the refusal of one that is there already: "There can be only one
<name>: the count must be 1."

> 🤖 Machine decision, 2026-12-26: a refusal, instead of one boss and an answer that says so. A count above 50 is refused in the same way. Not
> validated by a human.

**Test.** `AdminSpawnTest`: a raid boss with the count 5 is not handed to its manager, and the line is told. Red before. With the count 1, and without
one, it comes as today.

## 2. The territory war (#957)

Designed on the code that `nx-l2-941-bug-repairs-4` (§1) leaves in `TerritoryWarManager`.

### 2.1 One flag for each clan

**Wrong.** Each finished cast of Ward Transport by a clan leader puts up a flag. `clanFlags` remembers one for each clan, the last. The end of the war
does not know the older one, and it stands until the restart. When one of the two is destroyed the entry goes, and then the other is unknown too.

**Repair.** `addClanFlag` deletes the flag it takes the place of. A clan has one flag at most, so the entry and the flag always go together.

The outpost is not touched: it is kept with the territory (`setHQForClan`), and the clan restarts there. No restart point and no registration
hangs on the flag of this skill.

> 🤖 Machine decision, 2026-12-26: the new flag takes the place of the older one, instead of a list of all. The table of the headquarters keeps one
> flag for each clan, and the skill for the outpost calls a second flag impossible. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the older flag goes, instead of a refusal of the new one. A cast of three minutes keeps its result, and the flag
> stands where the leader is now. Not validated by a human.

**Test.** `TerritoryWarManagerTest`: a second flag of a clan: the first one is deleted, the second is that of the clan, the end of the war deletes it.
Red before. The flag of another clan and the outpost of the clan stay.

**Noticed.** The older flag of a clan disappears when the next one stands.

### 2.2 The ward of a castle without an owner

**Wrong.** `startTerritoryWar` puts the wards of the territories that begin on the list of the war. With `wards-stand-between-wars=true` the wards of the
others stand in the world too, and the war does not know them.

**Repair.** The wards get a loop of their own over all nine territories. One with an owner is spawned first when it does not stand, as today. Every ward
that stands is put on the list.

`Hostility.attacksWard` asks whether a territory war is on, instead of whether the zone of the castle is active: the zone of a castle without an owner
stays inactive in the war.

With the shipped setting the wards of a castle without an owner do not stand, and nothing changes.

> 🤖 Machine decision, 2026-12-26: on the list, instead of a ward that has no part in the war. The issue asks for it, and a ward that stands on the
> field looks like the others. Not validated by a human.

**Test.** `TerritoryWarManagerTest`: a castle without an owner whose ward stands: the ward is on the list of the war, and stands again after its end
when the setting says so. Red before. One that does not stand is not on it. `HostilityTest`: a ward can be attacked in the war when the zone of its
castle is inactive, and not without a war.

**Noticed.** With that setting only: the ward counts in the war like the others and is on its map. When wards go home at the start, a foreign ward
that such a castle holds goes home too.

### 2.3 No war, no end

**Wrong.** With fewer than two owned castles `startTerritoryWar` returns at once. `ScheduleStartTWTask` plans the countdown and the end all the same.
Participants read how long the war still lasts, and everybody reads that it has ended. When the war is moved meanwhile, that end comes first.

**Repair.** The task plans the end and the points for being online only when a war runs. Without one it does at once, and silently, what the end did
besides:

- the channel of the territories closes;
- the registrations are void, and the next war is planned. Both steps are the ones of `end`, which now shares them.

`setNextTWDate` has to answer with a later date then. It keeps the milliseconds of the present moment, and the clock stands still within a pass: asked
in the very second of the usual hour it answers with now. It sets the milliseconds to 0 and adds the two weeks to every date that is not after now.

A war that the server takes up after a restart had begun, with two castles or more. `startTerritoryWar` asks for two of them only when a war begins
(`goesOn == null`): one that goes on runs with those that are left, and ends at its hour, as it does without a restart.

> 🤖 Machine decision, 2026-12-26: a war that goes on is not counted again, instead of ending with the restart. Without a restart it runs on too
> when a clan is dissolved. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the next war is planned in the hour of the one that does not begin, instead of two hours later. Nothing lies between
> them. Not validated by a human.

**Test.** `TerritoryWarManagerTest`: one owned castle, the hour of the war comes: no message about an end, then or after the length of a war; the
channel is closed, the registrations are gone, and the next war is planned for two weeks later, also when the hour of the war is the usual one to the
millisecond. Red before. With two castles the countdown and the end are as today. A war of before a restart with one castle left runs, and ends at its
hour.

**Noticed.** Who has registered is a fighter of no territory in these two hours, the next registration opens two hours earlier, and a fortress can be
registered for meanwhile (`FortSiege.addAttacker` asks for the channel).

### 2.4 `//territory_war_time` during a war

**Wrong.** `planWar` moves the beginning, whatever runs. The end is reckoned from the beginning, so the war that runs ends at the new date plus its length.

**Repair.** `planWar` keeps the date, and moves the beginning only when no war runs. The end of the war takes the kept date up already
(`setNextTWDate`).

The command sets the month, the day, the hour and the minute one after another, each on the date that is there. During a war it now has to read the date of
the next one, or each step would undo the one before. `TerritoryWarManager.getPlannedStart()` answers with the planned date, or with the beginning when
none is planned. `AdminTerritoryWar` reads it in its three places: the date to change, the comparison and the page.

Whoever asks for the running war (`getTWStartTimeInMillis`: sieges of fortresses, the windows of the client) gets its beginning as before.

**Test.** `TerritoryWarManagerTest`: a war runs and another date is planned: the beginning stays, the war ends at its time, and the next one is at the
planned date. Red before. The rows to be stored (`warRows`) hold both, the one under way and the planned one.
`AdminTerritoryWarTest`: during a war a day and then an hour are set: the second step keeps the first. Without a war it is as today.

A date before the end of the running war is refused by the command, which says when that war ends. Kept, it would be over at the end and be dropped
without a word.

**Noticed.** The page shows the date of the next war while one runs.

## 3. Transmog (#958)

### 3.1 "Hair All"

**Wrong.** `Inventory.unEquipItemInBodySlot` empties the slot of the hair twice for `HAIRALL`: first by name, then by `getPaperdollIndex`, which is
the same slot. It answers with the second result, which is nothing. Transmog believes that nothing is worn, and the item stays off.

**Repair.** The first of the two goes.

**Test.** `InventoryTest`: an item on all of the hair is taken off by its part of the body and returned. Red before.

**Noticed.** With Transmog on, "Hair All" gives and takes a look, and the item stays on.

### 3.2 A look whose item is gone

**Wrong.** `CollectedLooks.remove` takes the price and the look, and then asks the datapack for the name. For an item the datapack no longer has that
fails, and the worn item is not put on again.

**Repair.** The name of such a look is the number of its item, and it has no icon (`null`). Everything else is as for any other look.

> 🤖 Machine decision, 2026-12-26: the look is taken off for the price, instead of free of charge. The player gets what they pay for. Not validated by a
> human.

**Test.** `CollectedLooksTest`: a worn item has the look of an unknown item: `REMOVED` with its number, the price is paid, the item is on and has its own
look. Red before.

### 3.3 Each look is on a page

**Wrong.** Two slips of `Transmog`:

- Each page after the first starts one look early. The looks that are left at the end fall off when their number is a multiple of 16, from 32 on.
- The looks of formal wear (`ALLDRESS`, 6408, 14773, 20098 and 20099) are collected, and no link leads to them.

**Repair.** A page starts at 16 times the pages before it. `ALLDRESS` joins `PARTS`, and `900009-01.html` gets the link "Formal wear." at its end. Giving
and taking work for this part already: it is worn on the chest.

The page without looks (`900009-02.html`) gets the link `remove` as well: who has only a look whose item is gone (§3.2) reads this page and could not
take the look off otherwise. The script remembers the part of the body before it opens the page, so the link acts on this part. It closes the window of
the board then, which may still show another part.

> 🤖 Machine decision, 2026-12-26: a link, instead of no collection of these looks. The issue wants each collected look to be chosen. Not validated by a
> human.

**Test.** `TransmogTest`: the second page of 17, 32 and 33 looks begins with the 17th, the third of 33 with the 33rd, and every look is on exactly one
page. Red before: the table pins the early start today. The new part opens its board, and the page has a link for each part. With only a look whose item
is gone, the page without looks opens and its link takes the look off.

**Noticed.** No look is shown twice.

## 4. An item that comes by mail (#959)

**Who listens.** Transmog, and the exchange of adena of the bank, which leaves with `nx-l2-17-extra-functions-go`. For Transmog only weapons and armor
matter:

- **A stack:** they do not stack.
- **An item without an actor:** the actor is missing only for what goes to a warehouse, and for the rest of a stack that is put back.
- **A committed transaction:** matters for the mail, which brings its items into the bag this way. The look of such a piece is never collected. What an
  item auction or the freight brings lands in the warehouse or in the freight first, and is told when the player takes it out.

Trade, private stores and warehouses hand an item over with an actor and through `addItem`. They do not come by `addCommitted`, so nothing is told twice.

**Repair.** `PlayerInventory` overrides `addCommitted`: after the item is in, the event is told as in the two `addItem`, by one private method for all
three. The comment of `PlayerHooks.itemReceived` names what is left out: an item that joins a stack already held, by a transfer or a committed
transaction, and an item added without an actor.

> 🤖 Machine decision, 2026-12-26: the one way that matters is told and the rest stays a rule of the hook, instead of all three. Nobody listens for the
> other two. Not validated by a human.

**Test.** `PlayerInventoryTest`: a committed item is told to the listeners once. Red before. An item with an actor is told once, as today. What is
restored from the database at the entry into the game is not told.

**Cost.** One look for a listener for each committed item.

**Noticed.** With Transmog on, a new look from a piece that came by mail.

## 5. The last film of the Necropolis (#960)

Designed on the script that `nx-l2-941-bug-repairs-4` (§6) leaves.

**Wrong.** Each device plans the film for a second later, with a timer that belongs to the player, and only then counts the seals. A logout in that second
ends the timer. No device is left to plan another, and `battleOver` is never set, so the gatekeeper begins the battle again. Four devices lit within the
second plan four films, and each of them finds four seals.

**Repair.** The seals are counted when a device is lit. With the fourth one the run remembers that all are lit (`allTurnedOn`, which takes the place of
`battleOver`), and plans the film once.

- **The timer of the film** belongs to the run (`necropolis.timers`) and comes every second. It looks for the player of the run (`members`) who is
  inside and is not being teleported. For such a player it ends, shows the film, stops the battle and plans the way back. Otherwise it comes again.
- **The gatekeeper** begins no battle once all devices are lit. One that runs goes on until the film, as today.
- The question whether a way back is planned already goes: there is one film.

> 🤖 Machine decision, 2026-12-26: the run looks for its player each second, instead of a hook for the entry into the game. The player may come back by a
> new login or by the Promise of Mammon, and one timer covers both. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the film waits for the end of a teleport, instead of beginning while the client loads the place. Not validated by a
> human.

**Test.** `SSQDisciplesNecropolisPastTest`, red before:

- the player logs out within the second and comes back: the film once, the battle does not go on, and 27 seconds later the way back;
- before the film a talk with the gatekeeper begins no battle for who has come back;
- four devices at once: one film;
- while the player is being teleported there is no film, a second after it there is.

The cases for one to three devices and for the times of the film stay.

**Cost.** One timer a second for a run whose player is away, until the run closes.

**Noticed.** Who goes out within that second sees the film when they are back inside, and not outside.

## 6. Two dungeons (#961)

### 6.1 Dark Cloud Mansion: a column counts whenever it dies

**Wrong.** A shadow column opens the wall behind its row only when that wall is the next. One that dies before is forgotten, and a wall may stay shut for
good.

**Repair.** The run remembers for each row whether one of its columns has died. A kill marks its row, and then opens the walls from the next one on, as
long as their rows are marked. The kill that opens the last wall ends the room as today, and a later one does nothing.

As long as the rows fall one after the other, each wall opens with the first kill of its row, as today.

**Test.** `DarkCloudMansionTest`: a column of the second row dies first: nothing opens. Then one of the first row dies: both walls open, in their
order. Red before. With the last two rows in this order the room ends once, and a column that dies after it changes nothing.
The case `columnOfALaterRow_shouldOpenNothing` pins today's answer and becomes the first of these.

**Noticed.** No wall stays shut.

### 6.2 Nornil's Garden: one herb jar

**Wrong.** The herb jar 18478 stands four times at -110421, 87232, -12976 with the same heading.

**Repair.** Three of the four lines go. No data say that they were meant for other places.

**Test.** `NornilsGardenTemplateTest`: no two NPCs of the template that stand there from the beginning share their number and their place. Red before,
for this jar alone.

**Noticed.** One jar, which comes back after a minute as before.

## 7. The Seed of Infinity (#962)

The seed closes at the end of its day.

**Wrong.** The timer of the open day runs on the clock of the world loop, and the end of the day is a moment of the wall clock. When the wall clock is some
milliseconds behind after 24 hours, the seed still counts as open. The timer does nothing and does not come again.

**Repair.** The timer becomes a method of its own, which `open` calls. When it comes and the seed is at another stage, it ends. When the seed is still
open, it plans itself again for the time that is left, as `keepTheCycle` does. Otherwise it closes the seed and begins stage 4, as today.

A seed that was closed and opened again meanwhile has two such timers. The first one that finds the day over ends it, and the other finds another stage.

**Test.** `SeedOfInfinityTest`: the timer comes 5 milliseconds before the end of the day: the seed is open. After these it is closed and at stage 4.
Red before.

**Noticed.** Nothing but the end of the day.

## Open questions

None.
