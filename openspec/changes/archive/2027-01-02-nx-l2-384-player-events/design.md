# Design

## 1. What the scripts are

| Script | In plain words | Remembers |
| --- | --- | --- |
| `Deathmatch` | everybody against everybody in the Coliseum for three minutes, the one with the most kills wins | the match |
| `TvT` | two teams in the Coliseum for 20 minutes, the team with more kills wins | the match |
| `CtF` | the same with a flag in front of each base; who brings that of the enemy to their own scores | the match; the flag in the hand, on the player |
| `Elpies` | a hundred elpies run around a town for two minutes and drop things when they are killed | the elpies that still run |
| `Rabbits` | chests are hidden on Fantasy Isle for ten minutes; who is turned into a rabbit can find and open them | the chests, who was turned |
| `Race` | on foot and in the shape of a frog from Floran to a place nobody knows before; the first one wins | the list, the shape, the finish |

**Who begins one.** A game master with `//event_start <name>` or the button of `//event_menu`, or the schedule in the `config.xml` of its folder (an RRULE, five seconds after its time). No
`config.xml` we ship holds a schedule. Nothing begins one that runs already. A game master ends it with `//event_stop <name>`.

Each is a `Script` with `register(ScriptRegistration on)` and its services in the constructor. `main` goes, the header and the authors of the files stay. Every one has its package to itself,
so none moves.

**State.** What the last three remember outlives every NPC, so it lies on the life of the server, as in `TowerOfNaia`: `Life world = Lives.begin()`, one `ScriptState` with a small class.
Its `TimerScope course` holds the timers of the event that runs now, so "it runs" is `course.isRunning()` and the end is `course.cancelAll()`. The games of the arena have an `ArenaMatch`
instead (§3).

> 🤖 Machine decision, 2027-01-02: "it runs" is read from the timers of the event, instead of a flag beside them: a flag that stays behind would keep the event from ever beginning again. Not
> validated by a human.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `event.StartableEvent` | what begins by a word: `isRunning()`, `begin()`, `cancel()`, and `String obey(Player gameMaster, String order)`, the page the game master reads next, `null` by default | all six |
| `event.EventStarts` | a bean. `define(ScriptRegistration on, StartableEvent event)` takes the event in under the name of its script and reads the schedule of the `config.xml` in its folder (`ScriptEngine.getScriptFolder`; the folder of `TvT` and `CtF` has another name than the script) once the scripts are loaded; `false` when the server runs without custom NPCs, and then the script registers nothing else. `begin(name)`, `cancel(name)`, `obey(name, gameMaster, order)`, `names()` for the commands | all six, `AdminEvents` |
| `playerevent.EventPlayers` | `raiseBy(Player player, Runnable raise)`: how the event raises this player, until `leave`; `raise(Player dead)`: does it, `false` when the event has said nothing | the arena, `RestartPoints` |
| `reflection.Reflections` | `open(int templateId)`: an `InstanceWorld` nobody has asked for by entering. The making is shared with `ReflectionEntry` | the arena |
| `entity.instancezone.InstanceWorld` | `closeIn(Duration rest)`: closes after that, or with the last who leaves. `destroy()` is that with one second. `forgetPlayer(Player)`: who leaves the game comes back outside, and not where they stood | the arena |
| `world.movement.TeleportStarted` | is a `WorldFact`, so a script hears of it with `on.happened` | the race: who is carried off is out of it |
| `entity.groups.Party` | a party leaves its command channel before its only member goes | the eighth of a team, who is a party of one |
| `world.movement.Movements`, `world.combat.Death` | `hold`, `release`, `protect` and `unprotect` take a `Playable` in place of a `Player`; `SceneProtection` is asked by `Playable.isInvul`. A summon that followed its owner does so again once it is released, though `SummonAI.setIntentionIdle` ends that | a summon is held and protected with its owner |
| `world.casting.Casting` | `endKind(Creature target, AbnormalType kind)` beside `end` for a skill | the race: no racer keeps a skill that makes them faster |
| `entity.actor.instance.EventMonster` | the two switches go: one always leaves what it drops to its killer, and no skill may be aimed at one. The elpy is the only NPC of this type, and its script switched both on for each | `Elpies` |

Everything else exists:

- `Spawns` (`spawn`, `spawnNear`, `despawn`), `Movements` (`teleport`, `teleportNear` with its spread, `immobilize`), `NpcAi.pause`, `Scenes` (`hide`, `show`), `Casting` (`strike`, `end`, `endTransformation`, `levelOn`),
  `Items` (`give`, `grant`), `Drops.drop`, `Speech.announce`, `Pack`, `Timers`, and for what goes in turns `TimerScope.inTurn` and `ScriptRegistration.runInTurn`;
- without a service, as other converted scripts call them: `ZoneManager.getZoneById`, `World.getPlayer`, `World.findObject`, `Radar.mark`, `Postures.standUp`, `Shapes`, `Teams`, `Replication.emit`.

**The commands.** `MasterHandler` makes `AdminEvents`, as every handler of commands, by a constructor without arguments, so no service can be handed to it. `EventStarts` has a static way to itself
(`current()`), as `AccountValues` and `PlayerLifecycles` have for the same reason; it goes when the handlers are beans. An event that cannot begin says why: "is already started!" and "can't be
started because custom NPCs are disabled!", for all six in these words.

**The schedule.** The next start is planned before the event begins, so that one that fails or is refused comes again the next time. The wait may be longer than a day, so it is a timer of the
loop and no `TimerScope`.

> 🤖 Machine decision, 2027-01-02: a registry of its own for what a game master can begin, instead of a place for it in `Scripts`: only these six have such a word, and `Events` stays for
> events with a period. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: the event tells `EventPlayers` how it raises a player, instead of closing the ways back as Kratei's Cube does (`RestartPoints.close`): today who clicks "To Village"
> gets up at once and not after ten seconds, and the button has to stay for that. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: `hold` and `protect` for the end of a match, instead of three switches on the player and on the summon: both exist for scenes, and what else protects a player,
> as a game master, stays when they end. Not validated by a human.

## 3. The games of the arena: one course

`ArenaEvents` is a bean beside the three scripts, in `custom/events`, as `FlagWar` is for two clan halls. A script calls `define(on, rules, this)`:

- `rules` is an `ArenaRules`, a record with what differs in numbers and places (the table below);
- the script itself is the `ArenaGame`, what it does of its own: `begun(match)`, `died(match, dead, killer)`, `leaving(match, player)`, `over(match)`. All four do nothing by default, and `Deathmatch` has none of them.

`ArenaEvents.matchOf(player)` is the match a player is in, `null` for none. What else a script hears, as `CtF` of its headquarters and of the bases, it registers itself with `on.npc(..)` and `on.zone(..)` and asks `matchOf` who it is about.

`ArenaMatch` is one match, from the sign-up to the way home. It holds the list in the order of the sign-up, the kills of each, the side of each and the points of both sides, its reflection and its timers. It knows its
players as objects and not by handle, as the arenas of Kratei's Cube do: who leaves the game is taken out in the same pass. It also forms and ends the parties: nobody else makes parties out of a list, so `Parties` gets nothing for it.

Its reflection is an `InstanceWorld` and no `ReflectionScope`: the scope asks for somebody who stands inside, and the match has to end as well when everybody has left.

> 🤖 Machine decision, 2027-01-02: an `InstanceWorld` and the players themselves, instead of a scope and handles. Both lie in the match only and end with it. Not validated by a human.

`ArenaEvents` hears of a death by `CreatureDied` and of who leaves the game as a `PlayerLifecycle`. It finds the match by a component on the player, so a death outside of an arena costs one lookup.

> 🤖 Machine decision, 2027-01-02: one course with three small scripts, instead of three scripts on their own: the old classes differ in the rows of one table and in the flags. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: the course lies in the module of the scripts, instead of the slice `playerevent`: all it says are texts of scripts, and nobody else needs it. Not validated by a human.

### What differs

| | `Deathmatch` | `TvT` | `CtF` |
| --- | --- | --- | --- |
| Manager | 70011 | 70010 | 70012 |
| Reflection | 3049 | 3049 | 3050 |
| Name (`ScriptText`) | `NAME_OF_DEATHMATCH` | `NAME_OF_TVT` | `NAME_OF_CTF` |
| Sign-up | 1 min | 10 min | 10 min |
| Wait in the arena | 20 s, held and protected with their summon where they stand | 1 min, behind the doors of their base | as `TvT` |
| Fight | 3 min | 20 min | 20 min |
| Lowest level | 85 | 76 | 76 |
| Sides | none: `EventPlayers.enterSolo` | blue and red: `EventPlayers.enter` | as `TvT` |
| Place of who comes or gets up | one of three zones, a random point in it: 200138 to 200140 | blue (147447, 46722, -3416), red (151536, 46722, -3416) | a random point of the zone 200143 (blue) or 200144 (red) |
| The fight begins | `EVENT_FIGHT_BEGINS` | `EVENT_FIGHT_BEGINS` | `CTF_STARTED` |
| Clock on the screen | no | yes | yes |
| Line at the base of the enemy | - | 10 s | 7 s |
| Prize | 1,000,000 adena for the best | 100,000 for each of the winners in the arena | as `TvT` |
| At the end | all are put out, one by one; the reflection closes with the last of them, after a minute at the latest | the reflection is told to close after a second, which puts them out after some ten (§12) | as `TvT` |

Both team games have the peace zones 200141 (blue) and 200142 (red) as their bases, the doors 24190002 and 24190003 before them, and one manager in each: at (147450, 46913, -3400), heading 49000, and
(151545, 46528, -3400), heading 16000. The manager outside stands at (83425, 148585, -3406), heading 32938, in Giran.

The seven zones had no id: `colosseum_battle1` to `3` get 200138 to 200140, `colosseum_peace1` and `2` get 200141 and 200142, `blue_team_spawn` and `red_team_spawn` get 200143 and 200144.

> 🤖 Machine decision, 2027-01-02: ids for the seven zones, instead of a search by name: a script names its zones by id like every other, and a missing one stops the start. Not validated by a human.

### The sign-up

1. The manager appears in Giran for the time of the sign-up. Everybody online reads `EVENT_REGISTRATION_OPEN` with the minutes and `EVENT_REGISTER_IN_GIRAN`. The first of the two comes again with 5, 4, 3, 2 and 1 minutes left, where the sign-up lasts
   longer than that.
2. **A click** opens `manager-register.html`, or `manager-cancel.html` for who is on the list, each with the number of those who are.
3. **Participate:** the first of the refusals below that holds is told, and `registration-failed.html` opens. Then the address of the connection is counted, in each game for itself (`l2nx.players-per-address.event`, 0 for no limit): no place
   left opens `registration-ip.html`. Else the player is on the list, and `registration-success.html` opens.
4. **CancelParticipation:** only for who is on this list and not in the arena yet. The list, the place of the address and `EventPlayers` forget the player; `registration-canceled.html`.

**Who may not,** in this order, from `EventEntry`, which stays as it is: on this list already; below the lowest level; above 200; on the list of another event, of Kratei's Cube, of the Block Checker, or in a party that waits for the
Underground Coliseum; 24 are on the list (the board of the client has 25 lines); on a flying mount; transformed; more than 80 % of the bag full; a weight penalty; a cursed weapon or karma; a duel; an Olympiad match or its list; in a
reflection; on the ground of a siege; fishing.

It works the other way round as well, and nothing of it changes: while `EventPlayers.isRegistered` holds, the Olympiad, the Block Checker, Kratei's Cube and the Underground Coliseum take nobody, nobody can transform, watch a match, sell buffs,
play offline or leave the game by the menu, and a party takes in nobody from outside.

### The match

| When | What happens |
| --- | --- |
| the sign-up is over | who has lost the connection and only still stands in the world is off the list |
| fewer than 4 are on it | everybody reads `EVENT_LACKS_PARTICIPANTS`, the list is forgotten, it is over |
| else | a new reflection, all its doors closed. The list is shuffled. With sides the first one is drawn, and they take turns. Everybody is on the event, belongs to the reflection, leaves their party and gets the colour of their side. Each side of more than one forms parties of at most 7, with finders keepers, and of more than 7 a command channel over them; an eighth player is a party of one in it. The two managers appear, for 21 minutes. Then each player goes to their place, 50 beside it at most, one by one; behind the last of them the board is shown (`MatchScoresShown`, `BEGINS`) |
| 5 to 1 s before the fight, 10 to 1 s before its end | the number on the screen, for 4 s |
| the fight begins | the doors of the bases open, or the held are released. The line of the table, 5 s. With a clock: 20 minutes, counted down |
| the fight is over | the doors close. Nobody is idle any more and no death waits. Everybody is held and protected with their summon, the dead get up where they lie. The result, below |
| 3.5 s later | the board with `OVER`; the clock goes |
| 7 s later | everybody: off the event, no colour, out of their party, released. The reflection closes as the table says; its exit is in Giran (83425, 148585, -3406) |

The wait and the fight are counted from the moment the sign-up is over, as today: 24 players are in their places within a fraction of a second.

**A death** in the arena, whoever or whatever has caused it:

- The killer is the player who struck last, also through their summon, when they are of this match; nobody is their own killer. Without sides each kill counts; with sides only that of an enemy. The board is shown to all with each kill that counts.
- **The dead always get up:** after 10 seconds, or at once when the player picks a way back themselves (`EventPlayers.raise`). `PendingRevivals.begin`, then to a place as on arrival. Who dies again within these ten seconds gets up with the
  first ones. In a team game they have Ghost Walking (100000) then, until it ends or they leave the base.
- What a death costs elsewhere it does not cost here, as `EventPlayers.isOn` is asked for that.

**Who is idle** is asked to go on and put out later:

| Counted from | The warning (`EVENT_YOU_ARE_INACTIVE`, 10 s) | Put out | Ends with |
| --- | --- | --- | --- |
| team game: coming into the own base, getting up | 1 min, during the wait 2 | 2 min, during the wait 3 | leaving a base |
| `Deathmatch`: getting up | 1 min 20 s | 2 min 20 s | nothing but the next time they get up |

Who is put out goes to the exit, reads `EVENT_KICKED_INACTIVE`, is off the list and the event, and the clock and the board leave their screen. They stay in the party of their team, as today (§12). The others read `EVENT_INACTIVE_PLAYER_OUT`, 7 s, unless the team is empty now.

**The bases** of a team game are peace zones. A player or a summon of the other side who comes in goes back to the place of their own side, and the player reads `EVENT_ENEMY_HEADQUARTERS`. Only who is of this match, inside its reflection, is
looked at.

**An empty team.** When nobody of a side is left, by logout or by idling, before the fight is over, the other one reads `EVENT_ENEMY_GIVES_UP`, 7 s, the countdown ends, and the fight is over 10 seconds later; one that has not begun begins no more. This happens once in a match.

**The result.**

| | What is told and given |
| --- | --- |
| no sides | the prize for who has the most kills, of equals who signed up first; nobody is there any more: nobody gets it |
| one side has given up | `EVENT_BLUE_WINS_BY_FORFEIT` or `EVENT_RED_WINS_BY_FORFEIT`, 7 s |
| one side has more points | `EVENT_BLUE_WINS` or `EVENT_RED_WINS`, 7 s |
| equal | `EVENT_TIE`, 7 s, and the gesture 13 for everybody |

Each of the winners who is in the arena gets the prize, a firework and the gesture 3.

**The manager in a base:** `manager-buffheal.html` for who is in the match, nothing for anybody else. `BuffHeal` in combat opens `manager-combat.html`, else it gives the seven buffs for a fighter or a mage and fills HP, MP and CP (`EventBuffs`, as it is).

**A game master ends it** (`cancel`): the manager goes, everybody is off the event, without a colour and released; the clock and the board go; the reflection closes after the time of the table; everybody online reads `EVENT_CANCELED`.

### Who is in a special case

| Who | What happens |
| --- | --- |
| leaves the game while on the list | is off it; the place of the address is free again (`AntiFeedManager.onDisconnect`) |
| leaves the game in the arena | is off the match, `leaving` is told first; an empty team gives up |
| comes back | is on no event and outside of the arena, in Giran, and may sign up for the next one |
| has a servitor or a pet | it comes along, as with any teleport; it is held and protected with its owner; its kills are those of its owner; a base of the enemy sends it away alone |
| is transformed | cannot sign up, and cannot transform while on the list or in the arena |
| has effects | keeps them, on the way in and on the way out. Nothing is taken off and nothing is given back: HP, buffs and cooldowns stay as the fight has left them |
| was in a party | has left it for good; that of the team ends with the match |
| has died before the sign-up is over | comes as a dead one and gets up with the first click on a way back |
| is elsewhere when the sign-up is over, also in a dungeon | is taken from there; afterwards they stand in Giran |

> 🤖 Machine decision, 2027-01-02: the players go to their places one by one, instead of 24 in one pass, and the board comes behind the last of them. Not validated by a human.

## 4. Deathmatch

Nothing but its row of the table. `begun`, `died` and the others do nothing: the kills decide.

**Not taken over:** the manager in the arena, whose spawn stands in comments, so his two pages `manager-buffheal.html` and `manager-combat.html` never open and go; what happens when somebody leaves a zone, since the old class never asks
to hear of one; the title of the manager, which stands in his data.

## 5. TvT

Its row, and `died`: the kill of an enemy is one point for the side of the killer, and everybody in the arena reads `TEAM_SCORE` with both numbers, for 15 s at the bottom right.

## 6. CtF

Its row, and the flags. Blue has the headquarters 82016 at (148487, 46703, -3414), heading 297, and the flag 13531; red has 82017 at (150452, 46714, -3414), heading 34490, and 13534.

`CtF` hears of the clicks at the headquarters and of who comes into a base with hooks of its own (§3).

`FlagInHand` moves up from the package of `CtF` to `custom/events`, beside `EventBuffs`. Besides the flag it takes care of what belongs to it: `take` remembers what was in both hands and locks the bag, `giveBack` unlocks it and
puts both back; `isIn(Player)` says who carries one.

**The headquarters stands there exactly while the flag is at home.** So nothing has to be remembered: who carries a flag holds it in the hand (`FlagInHand.isIn`), and it is that of the other side.

| When | What happens |
| --- | --- |
| the fight begins (`begun`) | both headquarters appear |
| a click on that of the enemy | farther than 70 on the ground, counted in whole units: `NPC_REQUEST_REFUSED` and `NPC_TOO_FAR`. Hands that can hold nothing, as in formal wear: `CTF_HANDS_NOT_FREE`. Else the player holds the flag, the headquarters vanishes, `flag_enemy.html` opens with both teams and the name, and everybody reads `FLAG_TAKEN`, 7 s |
| a click on the own one, by who carries a flag | too far as above. Else the gesture of 1034 at it, the flag goes home, `FLAG_CAPTURED` for everybody, 5 s, one point for the side, and `TEAM_SCORE` |
| a click on the own one, by anybody else of the side | `flag_friendly.html` |
| who carries a flag comes into the base of the enemy, or their summon does | the flag goes home. The enemies read `CTF_ENEMY_BRINGS_FLAG` after 1 s, for 4 s, and `CTF_FLAG_BACK` after 4 s, for 3 s |
| who carries a flag dies (`died`) | the flag goes home. Killed by one of the match: `CTF_CARRIER_KILLED` with both names, 7 s, for everybody. Else `CTF_FLAG_BACK`, 7 s, for the side that has its flag again |
| who carries a flag leaves the game (`leaving`) | the flag goes home, `CTF_CARRIER_LEFT`, 7 s, for everybody. Without a line for who is put out as idle |
| red kills a blue one | red reads `CTF_KILL_REPORT`, a whisper in the name of the killer |
| the fight is over, or a game master ends it (`over`) | the flags are out of the hands, both headquarters vanish |

**A flag goes home:** it is destroyed, the bag opens, what the player had in both hands is there again as far as it is still in the bag, and the headquarters stands at its place again. The flag was worn and never in the bag, so no save
writes it.

**Not taken over:** `flag_friendly_missing.html` and `flag_enemy_missing.html`, which open at a headquarters whose flag is away, and that one is not there then; `BLUE_FLAG_TAKEN` and `RED_FLAG_TAKEN`, for a second carrier of one side, whom
there cannot be for the same reason. The pages and the two texts go.

## 7. Elpies

- **It begins** at one of five places, drawn: Aden, Dion, Gludin, Hunters Village, Oren, with the ranges of `EventLocation`. A hundred elpies (900100), each at a random point in the range and 50 to 100 beside it along each axis (`spawnNear`), one
  by one. Everybody reads `ELPIES_INVADE` with the town and 2 minutes.
- **The kill of one** while it runs: two drops for the killer, each with a draw of its own.

| Out of 100 | First drop | Out of 100 | Second drop |
| --- | --- | --- | --- |
| 20 | 10 to 15 Quick Healing Potions (1540) | 20 | 50 to 100 D crystals (1458) |
| 20 | 5 to 10 Blessed Scrolls of Escape (1538) | 20 | 40 to 80 C crystals (1459) |
| 20 | 5 to 10 Blessed Scrolls of Resurrection (3936) | 20 | 30 to 60 B crystals (1460) |
| 15 | 5 to 10 of those for pets (6387) | 20 | 20 to 30 A crystals (1461) |
| 10 | 5 to 10 Powerful Healing Potions (22025) | 20 | 10 to 20 S crystals (1462) |
| 5 each | one Giant's Codex (6622), Revita-Pop (20034) or Energy Ginseng (20004) | | |

- **The last one has fallen** and none has still to come: `ELPIES_ALL_KILLED`, and it is over. **After 2 minutes:** `EVENT_TIME_UP`, and it is over.
- **Over,** also by a game master: who still runs vanishes, in turns, nobody comes any more, and everybody reads `EVENT_OVER`.

A `Pack` holds those that run. A kill counts for the end only once all hundred have come: the number still to come stands beside the pack.

## 8. Rabbits

- **It begins:** Snowden (900101) at (-59227, -56939, -2039), heading 64106, and 76 chests (900102), one by one, each at a random x from -60653 to -58772, y -55830, z -2030. A chest is hidden (`scenes.hide`), does nothing (`ai.pause`) and stays where it is
  (`movements.immobilize`). Everybody reads `RABBITS_CHESTS` with 10 minutes.
- **Snowden:** `900101.htm`, `900101-1.htm` by its link. `transform`: a shape or a stance of the player ends, and the Rabbit (2428) is laid on them (`casting.strike`). The event remembers who was turned.
- **A chest:** a click opens `900102.htm`.

| The chest | What happens |
| --- | --- |
| is hidden and sees Magic Eye (629), the player within its range on the ground | it is there for everybody |
| is there and is the target of Rabbit Tornado (630) | one drop, and it vanishes: a chest opens once |
| is struck by anything else | the player gets the Raid Curse (4515) |

- **The drop,** out of 100: 19 for 1540, 20 for 1538, 20 for 3936, 15 for 6387, 10 for 22025, 5 each for 6622, 20034 and 20004, with the counts of §7, and 1 for nothing.
- **After 10 minutes** `EVENT_TIME_UP`, and it is over. **Over,** also by a game master: all NPCs vanish, in turns, who was turned and is still a Rabbit (shape 105) is themselves again, in turns, and everybody reads `EVENT_OVER`.

**Not taken over:** the end with the last chest. The old class counts Snowden with the chests, so none is ever the last. Its text `RABBITS_NO_CHESTS` stays for the repair (§12).

## 9. Race

- **It begins:** the NPC Start (900103) at (18429, 145861, -3090), heading 35000. Everybody reads `RACE_REGISTRATION` with 5 minutes.
- **After 5 minutes** nobody of the list is in the game: `EVENT_LACKS_PARTICIPANTS`, and it is over. Else everybody reads `RACE_STARTED`, one of four finishes is drawn, and the NPC Finish (900104) appears there.

| Finish | Place |
| --- | --- |
| `RACE_FINISH_AT_CATACOMB` | (39177, 144345, -3650) |
| `RACE_FINISH_AT_BRIDGE` | (22294, 155892, -2950) |
| `RACE_FINISH_AT_VILLAGE` | (16537, 169937, -3500) |
| `RACE_FINISH_AT_FORT` | (7644, 150898, -2890) |

- **Each of the list,** one by one: within 500 of Start, on the ground, they read the line of the finish in the battlefield chat, get the shape and the mark on the radar. Farther away they read `RACE_TOO_FAR` and are off the list.
- **The shape:** another shape or stance ends, who sits gets up, what makes faster ends (`AbnormalType.SPEED_UP`, the skills 268 and 298), and the skill of the shape is laid on the player, 6201 unless a game master has chosen another.
- **On the way:** a racer runs it. Who is carried off by a teleport, whatever has caused it, is out of the race: the shape ends, off the list, `RACE_LEFT_THE_WAY`. Before the start nobody is asked where they are.
- **After 10 more minutes** `RACE_NOBODY_WINS`, and it is over.
- **Over,** also by a game master: each who is still on the way, one by one, is themselves again and goes beside the place of Start (`teleportNear`, with the reflection of the player in the place). Who fights then stays there. Before the start nobody is moved. The NPCs vanish, everybody reads `EVENT_OVER`.

**The links:**

| Who | A click | The link | What happens |
| --- | --- | --- | --- |
| Start | `900103-0.htm`, on the list `900103-1.htm`; during the race `900103-started-0.htm` or `-1` | `signup` | on the list, `900103-signup.htm`; there already: `900103-onlist.htm`; during the race the list is closed: `900103-started-0.htm` |
| | | `quit` | the shape ends, off the list, `900103-quit.htm` |
| | | `transform`, `untransform` | the shape again, or its end; the shape for a racer during the race only, else `900103-started-0.htm` |
| | | `showfinish` | the mark on the radar |
| Finish | `900104-0.htm`, on the list `900104-1.htm` | `finish` | not on the list: `900104-0.htm`. With the shape on: the prize, `900104-winner.htm`, everybody reads `RACE_WINNER`, and it is over. Else `900104-notrans.htm` |

**The prize,** one of thirteen with the same chance: 2 of 6622, 9625, 9626 or 9627; 5 of 9546 to 9551; 3 of 9574; 2 of 9575; 1 of 9576.

**The word of a game master** (`obey`): `skill<number>` chooses the shape and answers `RACE_SKILL_CHOSEN`, for a number without a skill (`SkillHolder.getSkill()` is `null`) `RACE_SKILL_ERROR`, during a race `RACE_ALREADY_STARTED`; `tele0` leads to the start, any other number to the
last finish, or to the start before the first race. Then `admin_menu.htm` opens. The shape and the finish outlive the race, as today.

**Who signs up and leaves the game** before the start is off the list, and may sign up again. The list holds handles, and that somebody is on it lies on the player (`ScriptState`), which ends with their stay in the game.

**Who leaves the game on the way** and comes back while the race runs goes on with it. The race keeps the handles of those it has sent off, until they quit, are carried off or are brought back; who is away when it ends is out of it. The time of the shape stands still while they are away.
Who comes back without it takes it again at Start, as any racer whose shape has run out.

**Not taken over:** the quest state of who talks to an NPC, and `900104.htm`, the page of a Finish outside of a race: it stands there only during one. The page goes.

## 10. Repairs of 1 January that stay

| Repair | Where it is now |
| --- | --- |
| the dead of `Deathmatch`, `TvT` and `CtF` get up whoever has killed them, also nobody or a stranger | the death asks for the killer only to count; the ten seconds begin in any case (§3) |
| nobody waits for two things at once | `EventEntry` stays as it is, and the other lists ask `EventPlayers` as today |
| a party in a duel has lost as soon as nobody of it stands, also when the last one leaves it | nothing here touches a duel: who is in one cannot sign up, and the arena takes a player out of a party by the same call as today (`leaveParty`) |
| a cancel on an old page takes no place the player has in another event | `CancelParticipation` asks the list of this match |
| a match that runs is not begun anew | `EventStarts` asks `isRunning` |
| who comes back into the game before the start can sign up for the race again | §9 |
| an elpy killed while others have still to come does not end the event | §7 |

Each has a case in the tests (§13).

## 11. What players and game masters notice

**Repairs.** Failures of the old classes that the new shape does not have; to keep them, the new classes would have to fail on purpose. Each is a repair that a player or a game master notices:

- **Two matches at a time** leave the players of each other alone. Before, a team match also looked at the players of another one in its bases: it failed, or took them into its own reflection.
- **After a cancelled match** of Capture the Flag the next one is decided by its points. Before, a team that had given up before the cancel was remembered, and blue won.
- **A team that gives up in the last seconds of the wait** ends the match. Before, the fight was announced all the same, with a clock of 20 minutes, shortly before the result or even after it.
- **The rabbits end after ten minutes** also when the game master who began them has left the game. Before, the end left with them: Snowden stayed, and the event could not begin again.
- **Without custom NPCs** the three games of the arena are refused like the others. Before, they failed, or began without their manager.
- **`//event_stop`** for a team game that does not run says so. Before, it failed, or told everybody that the event was cancelled.

**The rules of the events** (tasks, group 6):

- **Who leaves the game during a match** comes back in Giran, not in the arena.
- **Each game of the arena counts the players of an address for itself.**
- **Only the kill of somebody else counts.**
- **The players of a Deathmatch go home one by one,** in portions of a pass.
- **A party whose only member goes leaves its command channel,** so a team of 8 parts like any other.
- **Only who is on the list takes the shape and finishes the race.** The list closes with the start.
- **A racer runs the way:** who is carried off by a teleport is out of the race, and reads so.
- **A racer who comes back** into the game while the race runs goes on with it.
- **After the race** those who are still on the way come back to the start. Who fights stays there, and before the start nobody is moved.
- **A chest of the rabbits opens once.**

> 🤖 Machine decision, 2027-01-02: whoever is carried off is out of the race, one rule for every teleport. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: who fights when the race ends stays where they are, instead of a wait for the end of the fight. Not validated by a human.

Small differences:

- **At the end of a fight** who runs, strikes or casts stops at once and loses the target. Before, a step or a cast begun before went on.
- **Who is put out of a Deathmatch** as idle, and everybody when it or the wait of a team game is cancelled, no longer keeps the board on the screen.
- **A flag and the manager in a base** say nothing to who is not in the match, a game master for example. Before, they offered them the page of the sign-up.
- **A team gives up once.** Before, each player of the other team who left after that made everybody read the line again and wait ten seconds anew.
- **A game master** who begins an event that runs already, or one that needs custom NPCs, reads the reason in the same words for all six. Before, some of them gave no reason.
- **The sign-up page** opens once with the number, not first without it.
- **Inner names of links** no longer stand in the chat when a link has nothing to do, as in every converted script.
- **The race** is called off when nobody of the list is in the game any more. Before, it was run without anybody.

> 🤖 Machine decision, 2027-01-02: these failures are repaired with the rewrite, instead of in commits of their own. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: what never happens in the old classes and what no page leads to is not converted. Not validated by a human.

## 12. Slips that stay

The conversion keeps them, and each gets an issue of its own:

- The chests of the rabbits stand in one row, at y -55830: the two ends of the range are the wrong way round. They are 76, where the script names 75.
- The event of the rabbits does not end with the last chest, and nobody reads that none is left.
- The Revita-Pop (20034) among the prizes of the race is never drawn.
- The shapes of the race last for 520 (6201), 460 (6202) and 215 seconds (6203), the race for 600.
- In a Deathmatch everybody who has got up more than 2 minutes and 20 seconds before the end is put out as idle, however much they fight.
- After a team game the players stand in the arena for some ten seconds more, without teams and free to fight.
- Only red reads the report of a kill in Capture the Flag.
- After a cancelled team game the parties of the teams go on, and who is put out as idle stays in the party of their team until its members leave it.

## 13. How the old behaviour is kept

The recorder of the runbook plays quests only. For the tasks the outcomes are read from the old class **before** it is replaced, and the test of each script pins them. Where the tables above and the old class disagree the class is right,
but for §11, and the task says so.

| Test | Pins |
| --- | --- |
| `EventStartsTest` | a schedule begins the event and is planned again, also when the event fails or is refused; a start more than a day away; running already; without custom NPCs; an unknown name |
| `AdminEventsTest` | start, stop and an order by their names; the menu names all of them |
| `RestartPointsTest` | who is on an event gets up by it at a click, whichever point; one whose event has said nothing chooses as anybody |
| `ReflectionsTest`, `InstanceWorldTest`, `MovementsTest`, `DeathTest`, `CastingTest` | a closing time; a summon held and protected, which follows again afterwards, and a game master who stays invulnerable; the end of a kind of effect |
| `FlagInHandTest` | what it pins today; both hands filled, one, a weapon that is gone; the bag locked and open |
| `EventEntryTest`, `EventBuffsTest` | what they pin today, asked of the two classes themselves |
| `ArenaEventsTest` | the course with a game of the test, one without sides and one with: the calls with 10 and with 1 minute; 3 and 4 players, and 4 of whom one has lost the connection; the parties and the command channel of a team of 1, 2, 7, 8 and 12; the address; the cancel, also of who is on another list; logout on the list, in the wait, in the fight and after it; an odd number; the places; each second of both countdowns; **a death by nobody, by a stranger, by an enemy, by a summon, by one of the own side**; a click before the ten seconds and a second death within them; each row of the idle at its second, and none once the fight is over; the bases, for a summon as well; the place of who leaves the game; the addresses of two games; a death by the own hand; the way home one by one; an empty team in the wait, in the fight and while the other leaves too; every result; two matches at once; the cancel in each phase; the next match begins fresh |
| `ArenaZonesTest` | the seven zones of the shipped files by id, each of its kind and around the places of the table |
| `DeathmatchTest`, `TvTTest`, `CtFTest` | the row of the table, played by clicks, deaths and time; in `CtF` every row of §6, 70 and 71, the flag home from each way it can be lost |
| `ElpiesTest` | every border of both draws; the last one while others have still to come and afterwards; the end by time and by a game master; nobody comes after the end |
| `RabbitsTest` | each row of §8, every border of the draw; a chest that opens once; a second turn; who is something else by the end; who has left the game |
| `RaceTest` | 500 and 501; each finish and each shape of the menu; sitting, in a stance, under Song of Wind; the list after a logout, and closed during the race; who leaves the game on the way and comes back, with and without the shape, after they have quit, and after the race; who is taken elsewhere, before the start and on the way; who fights when it ends; the last prize that can be drawn; each order of a game master, before, during and after a race |

- **The old tests** of the folder reach into static fields and ask handlers by hand. `CancelledRegistrationTest`, `EventListenersTest` and `ScheduledStartTest` go once their cases are in the new ones.
- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`.
- **Each script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **Scenes on the started server** (`ScriptScenes`), all of which measure the passes of the loop: none takes 50 ms. 24 players with a servitor each play a Team vs Team from the sign-up to Giran, with a death, and a second one that is cancelled; the same
  24 play a Deathmatch. One scene each begins the elpies, the rabbits and the race and ends them, the race with 80 racers in one place; measured by hand with 300, the longest pass was 38 ms.

> 🤖 Machine decision, 2027-01-02: no delta specs: no capability holds these events, and no rule of theirs changes. Not validated by a human.

## 14. Cost on the world loop

| What | At most at once | Besides |
| --- | --- | --- |
| a match | 24 players, moved one by one, also out of a Deathmatch; held, released and paid in one pass, as today | the countdown, two timers for who is idle and one for who is dead. A kill that counts shows the board to 24 |
| a death anywhere in the world | one lookup of a component | - |
| somebody who comes into the Coliseum in the open world | one lookup | - |
| `Elpies`, `Rabbits` | one NPC; 100 and 77 come and go in turns | one timer; who was turned into a rabbit is turned back in turns |
| `Race` | one racer: the list has no limit, so start and end go in turns | one timer |
| a teleport of anybody in the world | one look at who is on the way | - |
| a line for everybody online | as today, some ten of them in a sign-up of ten minutes | - |

Nothing else grows with the players online.

## 15. What goes

- `mechanics.script.Event`, with the schedule it reads and its four methods for the commands; `EventListeners`.
- In `RestartPoints` the search for a script among the listeners of the dead.
- The static fields of all six, the names of the timers, the methods `IS_STARTED` and the like.
- Five pages: `manager-buffheal.html` and `manager-combat.html` of `Deathmatch`, two of `CtF`, `900104.htm`. Two texts in four languages.

## Open questions

None.
