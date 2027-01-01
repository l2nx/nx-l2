# Design

Nine tasks. Each repair sits where the fault is and adds no type. No file is touched by two tasks, so faults that lie in one class go together in one
task. A test is red before the repair unless it is marked as green. File names without a folder are those of `chronicles/high-five`.

## 1. Seven Signs

### 1.5 The Seal of Strife without an owner

**Wrong.** At the beginning of the Seal Validation `giveCPMult(getSealOwner(SEAL_STRIFE))` runs also when nobody owns the seal
(`SevenSigns.java:1312`). Then it compares the cabal of each player online with "none", finds a difference and gives "The Vanquished of War" (maximum
CP less 10 %) to both cabals (`:1442-1449`, `:1462-1467`).

**Who gets there.** Every player of the Seven Signs who is online at this moment, after a week that ended in a tie or in which too few voted for the
seal (`SealRule.next`, the owner is `NONE`).

**Repair.** `giveCPMult` does nothing when the owner is `CABAL_NULL`.

**Why that is right.** The way through the login asks for it already: `giveSkillOfStrife(Player)` gives nothing while the seal has no owner (`:1456`).
`seven_signs/desc_7.htm` (section 6) names the change of CP as an effect of controlling the seal.

**Test.** `SevenSignsTest`, beside `giveCPMult_shouldGiveTheSkillOfItsCabal_evenToWhoLeavesBeforeItsTurn`: the seal belongs to nobody, and the
participant has no skill after its turn.

## 2. Underground Coliseum

### 2.1 The tower falls on a team that is dead to the last

**Wrong.** Whether anybody of a team still stands is asked in `UCTeam.onKill` alone, and only when its tower is gone (`UCTeam.java:186-203`). As long
as the tower stands, a dead player waits ten seconds for it. When the tower falls in this time, the timer finds none and returns (`:208-210`), and
`deleteTower` asks nothing (`:147-153`).

**What a player sees.** The last player of the blue team dies while the blue tower stands. The red team destroys the tower within ten seconds.
Everybody on the blue side is dead. No tower raises them, `RestartPoints` refuses every way back during a match, and the party cannot be left. No
further death can come, so nobody asks the question again. The red team waits alone in the arena until the ten minutes are over. Then the number of
kills decides, and the blue team can win.

**Repair.** The question becomes a method of its own in `UCTeam`: nobody of the party stands, so this team has lost and the other has won, and the
arena ends the match now (`setStatus`, `runTaskNow`, the lines of today). `onKill` calls it as today. `deleteTower` calls it after the tower is gone,
when neither team has won or lost yet. This condition is needed: `setStatus` takes the towers away too, after it has set the status.

**Why that is right.** `UCTeam` ends a match in the same state when the deaths come after the tower. The page of the managers says: "Until you destroy
your opponents' tower, it will continue to resurrect them" (`32513-1.htm`).

> 🤖 Machine decision, 2026-12-26: `deleteTower` asks, instead of the timer of each dead player. The match ends with the blow that fells the tower, and
> not up to ten seconds later. Not validated by a human.

**Test.** `UCTeamTest`, with a tower whose construction is mocked. `spawnTower` fills its HP and MP, so the mock needs vitals and a status
(`StandIns.withVitals`), and `NpcData.getInstance` has to answer with a template:

- the only player of the blue team is dead, and its tower falls: `FAIL` for blue and `WIN` for red in the same pass;
- somebody of the blue team stands, and the tower falls: nothing is decided. Green before. After the last death it is. Green before;
- the time is up and the kills decide while both towers stand and the losing team lies dead: one winner, and the status of both stays. Green before.

`onKill_shouldNameOneWinner_whenTheLastOfBothTeamsDieAtOnce` stays as it is.

**Noticed.** The last player who stands can also leave the game after the tower is gone, instead of dying. `Party.removePartyMember` does not ask the
team, so this match still goes on to its ten minutes. Not part of this repair.

### 2.2 Tarion and Candice

**Wrong.** The pages, the levels and the places of two managers do not fit the arena they register for:

| Manager | Levels in its page | Levels of the players the helper sends there | Arena of its links | Levels of this arena |
|---|---|---|---|---|
| Kun (32513) | 40-49 | 40-49 | 1 | 40-49 |
| Tarion (32514) | 70-79 | 70-79 | 2 | 50-59 |
| Leo (32515) | 60-69 | 60-69 | 3 | 60-69 |
| Candice (32516) | 50-59 | 50-59 | 4 | 70-79 |

The helper is the page `32491-2.htm` with `UCHelper.LOCATIONS`: number 1 (levels 50-59) lies beside Candice, number 3 (levels 70-79) beside Tarion
(`spawns/Others/UndergroundColiseum.xml`).

**What a player sees.** A party of level 75 takes "Level 70-79 (Green)", arrives at Tarion, reads "This arena is reserved for characters who are level
70-79" and is refused: "The level of party member ... is outside the level category."

**Repair.** In `32514.htm` the three links `register`, `listTeams` and `bestTeam` name arena 4, in `32516.htm` arena 2. In `UndergroundColiseum.xml`
arena 2 has the curator 32516 and arena 4 the curator 32514: at the start of a match everybody has to stand near the curator of the arena
(`UCArena.startIfReady`), and the players wait where they registered.

> 🤖 Machine decision, 2026-12-26: the numbers of the arenas change, instead of the levels in the pages and at the helper. The two texts of the client
> agree with each other and with the places of the NPCs. Not validated by a human.

**Test.** A new `UndergroundColiseumPagesTest` in `managers/games` reads the files of the datapack: for each of the five arenas the page of its
curator names this arena, and no other, in `register`, `listTeams` and `bestTeam`. For the arenas 1 to 4 the page says "level <minLvl>-<maxLvl>" of
the arena. Red before for 2 and 4.

**Noticed.** The best teams that are stored stay with their arenas, whose levels do not change.

### 2.3 The longest series of an arena

**Wrong.** `UndergroundColiseumManager.updateBestTeam` puts every series of two wins and more in the place of the stored one
(`UndergroundColiseumManager.java:294-297`).

**What a player sees.** A team wins eight times in a row. An hour later another one wins twice. "View team with most wins" says: "The greatest team
has 2 consecutive wins" (`bestTeam.htm`).

**Repair.** The stored team changes only when the new series is longer. An equal one leaves the place to the team that was first.

**Test.** A new `UndergroundColiseumManagerTest`, without a database: after eight wins of one team and two of another the first one stays; nine wins
of the other take the place; eight wins of the other do not. The first series of an arena is stored. `UndergroundColiseumAggregateWriteTest` holds the
way to the database, stays as it is and stays green.

## 3. Lottery and Monster Race

### 3.2 The day of the draw

**Wrong.** The end of a new lottery is made from the day of the last draw, or from today for the first one (`LotteryManager.java:217-229`). On any day
but Sunday the code sets the day of the week to Sunday. In a calendar whose week begins with Sunday, as in the locales `en` and `en_US`, that is the
Sunday before. On a Sunday a week is added to the last draw, wherever that lies. And Sunday is the wrong day: the pages of all five ticket sellers
name Saturday.

**What a player sees.**

- A new server starts on a Wednesday. "Tickets on sale", "sales suspended" and the draw of the first lottery come at once, before anybody can buy a
  ticket. The second lottery begins a minute later.
- A server comes up after five weeks. It draws the lottery that is overdue, and then one more each minute until it has caught up with the calendar.
- A player buys a ticket and reads "The winners will be announced at 7:00 pm on Saturday". The draw is on Sunday.

**Repair.** The draw is the first Saturday after today, 19:00, by the wall clock (`ClockBridge.wallClock()`, `TemporalAdjusters.next(SATURDAY)`). The
locale has no part in it. A lottery under way keeps the end that is stored.

**Why that is right.** `html/default/30990-2.htm:9-10`: "Lottery Tickets are sold on a weekly basis, starting at 7:10 pm every Saturday until 6:50 pm
the following Saturday. The winning numbers are announced at 7:00 pm every Saturday." `30990-6.htm:3`, the page after each purchase: "The winners will
be announced at 7:00 pm on Saturday". `30991-2.htm` to `30994-2.htm` and `30991-6.htm` to `30994-6.htm` say the same. The hour of the draw and the end
of the sale ten minutes before it are in the code as the pages have them; only the day is not.

> 🤖 Machine decision, 2026-12-26: the day of the pages, instead of the Sunday of the code. All ten pages agree, and nothing but the code names Sunday.
> Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the Saturday after today also when a server starts on a Saturday. A lottery of a few hours would have hardly a
> ticket. Not validated by a human.

**Test.** A new `LotteryManagerTest`, with mocks in place of the database. It registers `WorldLoopExtension.perTest()` with `@RegisterExtension`, as
`DoorsTest` does, and no `ClockBridgeExtension`: days pass in these tests, and so each one begins with a loop of its own on Monday, 5 January 2026,
12:00, and no timer of the one before is left.

- no lottery is stored: the first one ends on Saturday, 10 January, at 19:00, and tickets are on sale. The test sets `Locale.US` as the default and
  puts the former one back, with a `@ResourceLock` on `Resources.LOCALE`. Red before;
- the stored lottery should have ended five weeks ago: a minute after its draw the next one ends on 10 January, and no other is drawn before. Red
  before;
- the draw on Saturday, 10 January, at 19:00: the next one ends on 17 January at 19:00. Red before;
- the stored lottery ends on Sunday, 11 January, at 19:00: it keeps this end. Green before.

### 3.3 The results of the Monster Race

**Wrong.** `newRace` puts the new race into the history with the lanes 0 and 0 and the odds 0 (`MonsterRaceManager.java:394`), when the sale of its
tickets begins. The result is written into it 1115 seconds later (`:361-364`).

**What a player sees.** "View Past Results" (`RaceManager.java:325-334`) begins for more than 18 of 20 minutes with a race that has not been run: "1
Lane, 1 Lane, 0.00 Times".

**Repair.** The race comes into the history when it is over, with its result. `newRace` adds nothing. The setters of `HistoryInfo` have no caller left
and go.

`getHistoryInfo` goes by the place of a race in the list, and that stays right: the races come one after the other. For the race that runs it answers
`null` now, as its javadoc says.

**Test.** `MonsterRaceManagerTest`: three races are stored and `newRace` is called: `getRecentHistory` names 3, 2, 1, and `getHistoryInfo(4)` is
`null`. After the step 1115 of `Announcement` race 4 is the first of the list, with both lanes and its odds. `Announcement` becomes package-private
for the test, which sets `finalCountdown` and runs one step; no timer is left on the shared loop. The step 1115 reads the odds, so the test calls
`loadBets` and `calculateOdds` before it.

### 3.4 The number over the odds

**Wrong.** With the end of a race `raceNumber` goes up (`MonsterRaceManager.java:377`), and the odds stay until the sale for the next race ends. "View
Odds" shows them from the finish to the next sale under the number of the next race (`RaceManager.java:185`).

**Repair.** `ShowOdds` names the race before while the state is `RACE_END`.

> 🤖 Machine decision, 2026-12-26: the page subtracts one, instead of a race number that goes up later. "Calculate Winnings" leaves out the tickets of
> the race with this number, and after the finish they have to be shown. Not validated by a human.

**Test.** A new `RaceManagerTest`: race 7 is the next one and the state is `RACE_END`: the page names 6. In `WAITING` and `STARTING_RACE` it names 7.
Green before.

### 3.5 The end of the sale

**Wrong.** After 900 seconds the sale is over, and the visitors of the track read "Tickets are now available for Monster Race" together with "Ticket
sales are closed [...] Odds are posted" (`MonsterRaceManager.java:303-309`).

**Repair.** The first of the two messages goes.

**Test.** `MonsterRaceManagerTest`: the step 900 tells the track one message, `TICKETS_SALES_ARE_CLOSED_FOR_MONSTER_RACE_S1_ODDS_ARE_POSTED` with the
number of the race. `ZoneManager` is mocked and answers with a track, which hears the messages. The step calculates the odds, so `loadBets` comes
first.

## 4. Olympiad and heroes

### 4.1 The Olympiad Host in the stadium

**Wrong.** `OlympiadManagerLink` reads how many buffs a player has left, uses one of them, and then chooses the page by the number from before
(`OlympiadManagerLink.java:234`, `:264`, `:279-292`). It is above 0 at this place in any case. So the page `olympiad_nobuffs.htm` and
`target.decayMe()` are never reached.

**What a player sees.** After the first of five buffs the page still says "Select 5 buffs from below". After the fifth it offers all ten again, and
its links do nothing.

**Repair.** The page goes by what is left after the buff: `olympiad_5buffs.htm` while there is some, `olympiad_nobuffs.htm` for none. The host stays until
the fight begins, and the dead `decayMe` goes. The page for the full number cannot come here any more; `Npc.showChatWindow` shows it at the beginning. The question `buffCount > 0`
after the early return goes.

> 🤖 Machine decision, 2027-01-01: the host stays instead of leaving after the last buff. It serves whoever comes to it, so it cannot know that it is done;
> the start of the fight takes both hosts away. Not validated by a human.

**Why that is right.** `Npc.java:971-978` chooses between the same three pages by what is left. The page says "All buffs have been provided. May you
achieve victory." Each side of a stadium has its own host (two in each `instances/Olympiad/*.xml`), and `OlympiadStadiumZone.spawnBuffers` brings them
again for the next match.

**Test.** A new `OlympiadManagerLinkTest` in the scripts, with a mocked host and a mocked `SkillData`:

- a player with 5 buffs takes one: the page is `olympiad_5buffs.htm`, and the host stays;
- a player with one buff takes it: the page is `olympiad_nobuffs.htm`, and the host stays;
- a player with none: no page and no buff. Green before.

`OlympiadMatches.enterArena(player, id, side, buffs)` sets the number of buffs. The list of the buffs is static, and each entry keeps the first skill it
has read, so the class uses one mocked skill for all tests, or another buff in each.

### 4.2 A hero who has changed the clan

**Wrong.** For a player who has been a hero before, `computeNewHeroes` takes the stored entry (`Hero.java:636-642`). `updateHeroes` asks for clan,
crest and alliance only for who is new among the heroes of all time (`:661-665`).

**What a player sees.** A hero of an earlier cycle changes the clan and becomes a hero again. The list of the heroes names the former clan with its
crest until the server restarts.

**Repair.** `updateHeroes` calls `processHeros` for each hero of the new period. Who is new joins the heroes of all time, as today.
`claim` calls `updateHeroes` too (`Hero.java:853`): each time a hero takes the status, all heroes of the period get the clan they have at that moment.
That is wanted, for it is what a restart would show.

**Why that is right.** `load` does it for each hero, so a restart shows the right clan today.

**Test.** `HeroTest`: a stored hero of an earlier period (`played` false) in clan A; the clan is B when `computeNewHeroes` chooses the player again:
name and crest are those of B. Without a clan: no name is left.

### 4.3 The matches of a hero

**Wrong.** The repository gives the matches oldest first, and `keepFights` keeps them so (`Hero.java:334`). The page shows them from the first on
(`:543`), and its buttons are those of the diary: "Prev" goes to the next page and "Next" to the one before (`:570-587`).

**What a player sees.** The page opens with the oldest twenty matches of the period. "Prev" leads to later ones and "Next" back to earlier ones. In
the diary beside it, page 1 is the latest and "Prev" leads back in time.

**Repair.** `keepFights` goes through the rows from the last to the first. The numbers of victories, losses and draws do not depend on it.

> 🤖 Machine decision, 2026-12-26: the list is turned round when it is kept, instead of at each view as in the diary. Nothing is added to it later. The
> query stays oldest first, which its own test holds. Not validated by a human.

**Test.** `HeroTest`: a hero with 21 matches: page 1 begins with the latest one, has "Prev" and no "Next", and page 2 holds the oldest one alone. The
mock of `OlympiadFightRepository`, which `createHero` makes for itself today, becomes a field of the test.

### 4.4 The number of participants

**Wrong.** The page for the choice of a match says "currently %olympiad_opponent% people participating" (`noble_desc2a.htm`). `getCountOpponents` adds
the players of both individual lists and the number of teams (`OlympiadManager.java:689`).

**What a player sees.** Two teams of three wait: "2 people participating".

**Repair.** The members of the teams are counted.

**Test.** `OlympiadManagerTest`: a team of three and one player for a class match: 4.

### 4.5 The button "Back" of a leader

**Wrong.** When a leader registers a team and a member has no points, the leader gets the page `noble_nopoints1.htm`. The number of the NPC in its
button is that of the last NPC the member has spoken to (`OlympiadManager.java:647`), or 0. The dialog two lines above has that of the leader.

**What a player sees.** "Back" does nothing.

**Repair.** The button takes the last NPC of the reader. For an individual match both are the same player.

**Test.** `OlympiadManagerTest`: the leader has last spoken to NPC 10, a member with no points to NPC 20: the page of the leader names 10.

## Open questions

None.
