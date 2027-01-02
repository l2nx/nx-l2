# Design

## 1. What the script is

The tutorial leads a new character from the first page to the Newbie Guide of a village: it explains how to move and to look around, sends the newcomer to a Newbie Helper, who wants a Blue Gemstone from a Gremlin and writes a recommendation, and the master who gets it pays with
shots. Beside this way it reminds of picking up, resting and dying, and at some levels up to 81 it tells what the character can do now. Whoever enters the game while the territory war is on and fights in it sees the mark of that war.

| Part | For whom | Remembers |
| --- | --- | --- |
| the lessons of the window (§4) | below level 6 | the step, with the character |
| helpers, Gremlin and masters (§5) | whoever has not been to a master yet | the step |
| what happens to a newcomer: an item, a wound, a rest (§6) | below level 6 | what was told already, with the character |
| the hints and letters by level (§7) | everybody | nothing |
| the pages about the second class transfer and the pets (§8) | who opens them | nothing |

What happens when, in one place:

| When | What the tutorial does |
| --- | --- |
| a character enters the game below level 6 | goes on where the newcomer was (§4) |
| a character enters from level 6 on | the mark of a letter that is still open, the mark of the territory war (§7) |
| a level is gained or lost | the hint and the letter of the level that was reached, of each when several come in one pass (§7) |
| a class is changed | nothing; the pages by class are those of the class a character begins with, so later they stay shut |
| a player dies | the server does nothing. The client is asked to report it, and the page about the penalty follows only then (§6) |
| a player leaves | the timers end. What is stored stays |

With `l2nx.tutorial.skipped` the script registers nothing: the fourteen NPCs answer with their ordinary pages.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `html.TutorialLinkFollowed(Player player, String link)` | a `WorldFact`: the player has clicked a link the open page of the tutorial window offers, as the page writes it (`link tutorial_close_7`, `26`). `FollowTutorialLinkHandler` tells it | §4, §8 |
| `quest.TutorialEventReported(Player player, int event)` | a `WorldFact`: the client reports one of the events it was asked for (`TutorialEventsAwaited`); the client names the number. `ReportTutorialEventHandler` tells it | §6, §7 |
| `movement.PlayerSatDown(Player player)` | a `WorldFact`, told by `Postures.sitDown` where it raises `ON_PLAYER_SIT` today | §6 |
| `loot.ItemPickedUp(Player player, int itemId)` | a `WorldFact`, told by `GroundItem.pickUp` where it raises `ON_PLAYER_ITEM_PICKUP` today | §6 |
| `script.SwingWatch` | a service beside `Timers`: `begin(Script, Player, Runnable)` and `end(Script, Player)`. In between the script hears each swing somebody begins at this player, before it is known whether it hits, and refuses none; it is not told of skills. One listener for `ON_CREATURE_ATTACKED` on the player, run under `ScriptGuard`; a second `begin` of the same script replaces the first, and with the player object it is gone | §6 |

`on.players().levelChanged` hands over the level the change has brought: the script is told a pass later, when the player may have got another one. `ClassMaster`, the other script that uses it, asks only what the player can do now.

The comment of `WorldFact` says "a change of the whole world"; it gets the half sentence that it may also be about one player, as `BeastTamed` is already.

> 🤖 Machine decision, 2027-01-02: facts, instead of new hooks or the texts with a prefix: a script hears them with `on.happened`, which is there, and a second script may hear them too. All four are rare beside a swing. `ON_PLAYER_SIT` and `ON_PLAYER_ITEM_PICKUP` have no other listener, so they go. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: the swing is heard only of a newcomer who still waits for the hint about the wound, as today, instead of a hook for every player: a swing at a player is the hottest path of a siege, and a hook for all players would make an event, two looks for listeners and a guarded call of each. So a
> swing at anybody else costs what it costs today, the question whether somebody listens. A service, since a script changes nothing on a player by itself and keeps no field that a registration sets. Not validated by a human.

Everything else exists:

- `on.npc(..).firstTalk`, `.link`, `.kill`; `on.players().entered`, `.levelChanged`, `.markPressed`; `on.happened`, `on.requirePage`; `Talk.open`, `Click.open`, `PageClick.player`;
- `Items` (`has`, `count`, `give`, `take`, `takeAll`), `Quests` (`of`, `rewardExperience`), `Movements.teleportNear`, `Drops.drop`, `Timers`, `TimerScope.isRunning`, `ScriptState`, `CharacterValue`;
- `TerritoryWars.isOn` and, from the change `nx-l2-384-territory-war-quests`, `territoryOf`;
- without a service, as other converted scripts call them: `Radar.mark`, `Radar.unmark`, `GameSettings.TUTORIAL`, `DialogWindows.show` and `closeTutorial`, `HtmlDialog.tutorial` with `setFile`, and `Player.tell` with `TutorialMarkShown`, `TutorialEventsAwaited`, `VoicePlayed`, `SoundPlayed`.

A page in the tutorial window is opened by three lines in the script (`HtmlDialog.tutorial`, `setFile`, `DialogWindows.show`): nobody else opens one. Each page a table names is asked for at the start with `on.requirePage`.

## 3. The classes and what is remembered

Four files in `quests/Q00255_Tutorial`, each with the header of the old class:

| File | What |
| --- | --- |
| `Q00255_Tutorial` | the script: registration, the entry, the lessons, the talks, what happens to a newcomer |
| `Village` | a record with seven rows: a helper, a master and what differs between them (§5) |
| `Beginner` | a record with eleven rows, one for each class a character begins with: pages, voice and places (§4, §7) |
| `LevelHint` | a record with the rows of §7 |

The name stays: the pages name the script in their links, and the client knows the tutorial by the number 255. Page names stand whole in the tables, so that `PageLinksOfTheDatapackTest` finds them.

**The step** is `CharacterValue.named("Tutorial", "step")`, with the numbers of today:

| Step | Name | The newcomer |
| --- | --- | --- |
| -2 | `FIRST_PAGE_WAITS` | has entered for the first time |
| -3 | `FIRST_PAGE_SHOWN` | has the first page before them |
| -4 | `LESSONS_LEFT` | has closed the lessons |
| -5 | `LESSONS_TAKEN` | has gone on with a lesson or knows the way to the helper |
| 0 | `SENT_TO_THE_GREMLINS` | has talked to the helper; also who never had a first page |
| 1 | `SENT_AGAIN` | has been reminded of it |
| 2 | `GREMLIN_SLAIN` | has slain one |
| 3 | `RECOMMENDED` | carries the recommendation |
| 4 | `WELCOMED` | has been to the master |
| 5 | `WITH_THE_GUIDE` | has had the gift of the Newbie Guide |

A character begins with step 0, and the first entry below level 6 makes -2 of it. From then on 0 means that the helper has been there, and no lesson takes the newcomer back before the helper: who does not wait for the 30 seconds of §5 can go to the Gremlins at once.

**What an entry below level 6 brings** is `named("Tutorial", "reminder")`: 0 the first page, 1 the way to the helper, 2 the masters, 4 the map, 5 nothing.

**What was not told yet** is `named("Tutorial", "waitsFor")`: one bit for each event of §6 and §7, as the client knows them. A bit goes when its hint was shown.

**For one stay in the game** a `ScriptState` on the player keeps two `TimerScope`s, one for the lessons and one for the helper, and whether the player was just advised to rest.

**What the client is told.** `await(player, more)` tells it `waitsFor` with the bits of `more` (`TutorialEventsAwaited`), and takes the advice to rest back. It also begins the `SwingWatch` for who is below level 6 and still has the bit of the wound, and ends it for everybody else. Each entry below level 6 and each hint by level calls it.

> 🤖 Machine decision, 2027-01-02: the tutorial is no quest of the log any more, instead of one the server treats apart by its number: nobody takes it, it has no step, nobody can give it up, and the two places that ask for 255 stop doing so (§11). What changes by it is in §10. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: what the old class stored is not read, instead of being carried over, as in earlier conversions: the baseline is edited in place before 1.0 (spec 006). Who is below level 6 begins anew; a recommendation in the bag is still taken. From level 6 on only the way
> to the helper is open once more. Not validated by a human.

## 4. The lessons

**The entry below level 6**, by the reminder:

| Reminder | What happens |
| --- | --- |
| 0 | `waitsFor` is set to 0x7F6FFF00: every bit from 256 on but those for the gemstone and for the rest. The reminder is 1, a step of 0 becomes -2, and 5 seconds later the first page comes |
| 1 | mark 1 and the voice `tutorial_voice_006` |
| 2 | mark 2 |
| 4 | mark 12 |
| 5 | nothing |

Then `await(player, 0)`. Each mark in this design comes with the sound `ItemSound.quest_tutorial`, "the sound of a mark"; where it does not, the text says so.

**The timer of the lessons** does what the step says. While one runs, no other begins (`isRunning`). Who is dead at that moment hears nothing, and the step stays.

| Step | What happens |
| --- | --- |
| -2 | voice and first page of the class, none for a class that is not in the table below; the Tutorial Guide (5588) for who has none; the step is -3, and the timer runs for 30 s again |
| -3 | `tutorial_voice_002` |
| -4 | `tutorial_voice_008`, the step is -5 |
| else | nothing |

**The links of the window** (`link tutorial_close_` and the number):

| Number | What happens |
| --- | --- |
| 0, 12 | the window closes |
| 1 | the window closes, `tutorial_voice_006`, mark 1, the timer for 30 s; a step below 0 becomes -4 |
| 2 | `tutorial_voice_003`, `tutorial-02.html`, `await(1)`; a step below 0 becomes -5 |
| 3 | `tutorial-03.html`, `await(2)` |
| 5 | `tutorial-05.html`, `await(8)` |
| 7, 8, 10 | `tutorial-100.html`, `-101.html`, `-103.html`, `await(0)`: the question whether to leave this lesson |

**By class** (`Beginner`); pages and voices begin with `tutorial-` and `tutorial_voice_`, pages end with `.html`:

| Class | First page, voice | Place of the helper | Mark 2 | Who teaches | Mark 13 | Mark 25 |
| --- | --- | --- | --- | --- | --- | --- |
| `FIGHTER` | `human-fighter-001`, `001a` | (-71424, 258336, -3109) | `human-fighter-008` | (-83020, 242553, -3718) | `21` | `newbie-002a` |
| `MAGE` | `human-mage-001`, `001b` | (-91036, 248044, -3568) | `human-mage-008` | (-84981, 244764, -3726) | `21a` | `newbie-002b` |
| `ELVEN_FIGHTER` | `elven-fighter-001`, `001c` | (46112, 41200, -3504) | `elf-008` | (45061, 52468, -2796) | `21b` | `newbie-002c` |
| `ELVEN_MAGE` | `elven-mage-001`, `001d` | as above | `elf-008` | (45701, 52459, -2796) | `21c` | `newbie-002c` |
| `DARK_FIGHTER` | `delf-fighter-001`, `001e` | (28384, 11056, -4233) | `delf-008` | (10447, 14620, -4242) | `21g` | `newbie-002e` |
| `DARK_MAGE` | `delf-mage-001`, `001f` | as above | `delf-008` | (45701, 52459, -2796) | `21h` | `newbie-002d` |
| `ORC_FIGHTER` | `orc-fighter-001`, `001g` | (-56736, -113680, -672) | `orc-008` | (-46389, -113905, -21) | `21d` | `newbie-002f` |
| `ORC_MAGE` | `orc-mage-001`, `001h` | as above | `orc-008` | (-46225, -113312, -21) | `21e` | `newbie-002f` |
| `DWARVEN_FIGHTER` | `dwarven-fighter-001`, `001i` | (108567, -173994, -406) | `dwarven-fighter-008` | (115271, -182692, -1445) | `21f` | `newbie-002g` |
| `MALE_SOLDIER` | `kamael-001`, `001k` | (-125872, 38016, 1251) | `kamael-008` | (-118132, 42788, 723) | `21i` | `newbie-002i` |
| `FEMALE_SOLDIER` | as above | as above | `kamael-008` | as above | `21j` | `newbie-002i` |

A Dark Mystic gets the place in the Elven Village, as today.

**The marks of the newcomer.** The client names the number of a mark, so a mark works whether it was shown or not, as today:

| Mark | What a click does |
| --- | --- |
| 1 | `tutorial_voice_007`, a step below 0 becomes -5, the reminder is 2. For every class of the table above also `tutorial-human-fighter-007.html` and an arrow to the helper of the class (`Radar.mark`; both classes of Elves get the place of the Human mages here, as today) |
| 2 | the page of the class, the reminder is 2 |
| 3 | `tutorial-09.html`; `waitsFor` gets the bit of the gemstone, `await(0)` |
| 5 | `tutorial-11.html`, and for a class of the table above an arrow to its helper |
| 7 | `tutorial-15.html`, the reminder is 5 |
| 8, 10, 12, 23 | `tutorial-18.html`, `-19.html`, `-15.html`, `-24.html` |

## 5. Helper, Gremlin and master

The seven villages (`Village`); "f / m" is the page for a fighter and for a mage by the class of the player:

| Helper | Helps | First page | Again | For the gemstone | While it is not handed over | Afterwards | Recommendation |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 30009 | `FIGHTER` | `30009-001` | `30009-002` | `30009-003` | `30009-004` | `30009-005` | 1067 |
| 30019 | `MAGE` | `30019-001` | `30019-002` | `30019-003` | `30019-004` | `30009-005` | 1068 |
| 30400 | Elves | `30009-001` / `30019-001` | `30009-002` / `30019-002` | `30400-003f` / `-003m` | `30400-004` | `30009-005` | 1069 |
| 30131 | Dark Elves | `30009-001` / `30019-001` | `30009-002` / `30019-002` | `30131-003f` / `-003m` | `30131-004` | `30009-005` | 1070 |
| 30575 | Orcs | `30009-001` / `30575-001` | `30009-002` / `30575-002` | `30575-003f` / `-003m` | `30575-004` | `30009-005` | 1496 |
| 30530 | Dwarves | `30009-001` | `30009-002` | `30530-003` | `30530-004` | `30009-005` | 1498 |
| 32134 | Kamael | `32134-001` | `32134-002` | `32134-003` | `32134-004` | `32134-005` | 9881 |

**A click at a helper,** by the step:

| Step | What happens |
| --- | --- |
| up to 0, somebody this helper does not help | `30009-006.html` |
| up to 0, one of theirs | the arrow goes (`Radar.unmark`), the step is 0, `await(<gemstone>)`, the timer of the helper for 30 s, the first page |
| 1 or 2, without a Blue Gemstone (6353) | the page "again", by the class of the player |
| 1 or 2, with one | all gemstones go, the recommendation comes, the step is 3, the reminder 4, the timer of the helper for 30 s, the shots, the page for the gemstone |
| 3; above | the page "while it is not handed over"; the page "afterwards" |

All seven ask in this one order. From step 1 on a helper serves every people.

**The shots of the helper:** 200 Soulshots for Beginners (5789) for who has none of them, with `tutorial_voice_026`. A mage, but for an Orc Mystic, gets 100 Spiritshots (5790) instead, when they have neither kind, with `tutorial_voice_027`. The helpers of the Orcs and the Kamael give Soulshots to everybody.

**The timer of the helper** (as the one of the lessons: one at a time, nothing for who is dead):

| Step | Voice |
| --- | --- |
| 0 | `tutorial_voice_009a` for a fighter, `009b` for a mage, `009c` for an Orc Mystic; the step is 1 |
| 3 | the one that names the master: `010a` (30009), `010b` (30019), `010c` (30400), `010d` (30131), `010e` (30575), `010f` (30530), `010g` (32134) |

**A Gremlin** (18342) slain by a player or their servitor, at step 0 to 2. At step 0 or 1: the sound `tutorial_voice_011`, mark 3 without the sound of a mark, and the step is 2. In any case, as long as the player has no gemstone: one falls to the ground for them (`drops.drop`), with the sound of a mark. It always falls.

**The masters:**

| Master | Takes | Pages | Shots for a mage | Pays | Link 42 shows |
| --- | --- | --- | --- | --- | --- |
| 30008 Roien | 1067 | `30008-00N` | 100 Spiritshots | up to step 3 | (-84081, 243277, -3723) |
| 30017 Gallint | 1068 | `30017-00N` | 200 Spiritshots | by the bag | (-84081, 243277, -3723) |
| 30370 Nerupa | 1069 | `30370-00N` | 200 Spiritshots | by the bag | (45475, 48359, -3060) |
| 30129 Mitraell | 1070 | `30129-00N` | 200 Spiritshots | by the bag | (17024, 13296, -3744) |
| 30573 Vulkus | 1496 | `30573-00N` | 200 Soulshots | by the bag | (-45032, -113598, -192) |
| 30528 Laferon | 1498 | `30528-00N` | 100 Spiritshots | by the bag | (115632, -177996, -905) |
| 32133 Perwan | 9881 | `32133-00N` | 200 Soulshots | up to step 3 | no such link |

- **A click:** with the recommendation page 1, above step 3 page 4, else page 3.
- **Link `31`,** only with the recommendation: the payment, the recommendation goes (Perwan takes all), a step up to 3 becomes 4, page 2, and after 60 s the reminder below. With Perwan also an arrow to the guide of his village, (-119692, 44504, 380).
- **The payment:** a fighter and an Orc Mystic get 200 Soulshots, a mage what the row says, and everybody 50 SP (`quests.rewardExperience`) and `tutorial_voice_026`, with Spiritshots `027`. "By the bag" means: with 200 Soulshots for Beginners at most, and for Spiritshots also with 100 of these at most. Who is
  not paid hands the recommendation over all the same.
- **Link `41`:** to Kamael Village, near (-120050, 44500, 360) (`movements.teleportNear`), an arrow to its guide there, page 5. Roien shows no arrow, as today.
- **Link `42`:** the arrow of the row and page 6.
- **The reminder,** a timer of the NPC and the player: mark 7 and `tutorial_voice_025`, above step 3 and for who is not dead. Gallint reminds nobody, as today.

> 🤖 Machine decision, 2027-01-02: one rule for the shots, instead of the small differences between the fourteen methods. They show only when a newcomer brings a gemstone or a recommendation of another people than their own, or has been to the Newbie Guide first; each is listed in §10. Not validated by a human.

## 6. What happens to a newcomer

Each row below level 6, but the death. The number is the bit in `waitsFor`, and the number the client reports:

| Number | What | Who tells it | What the player gets |
| --- | --- | --- | --- |
| 1 | has moved | the client | `tutorial_voice_004`, `tutorial-03.html`, the sound of a mark, `await(2)` |
| 2 | has turned the view | the client | `tutorial_voice_005`, `tutorial-05.html`, the sound of a mark, `await(8)` |
| 8 | has set the view back | the client | `tutorial-human-fighter-007.html`, the sound of a mark, an arrow to the helper of the class, `tutorial_voice_007`; the reminder is 2, a step below 0 becomes -5 |
| 256 | has 30 % HP or less | a swing at the player (`SwingWatch`), while the bit is there; the client | `tutorial_voice_017`, mark 10; the bit goes, `await(<rest>)`, and the advice to rest is noted |
| 512 | has died, at any level | the client | mark 8, `tutorial_voice_016`; the bit goes |
| 1048576 | has picked up a Blue Gemstone | `ItemPickedUp`, while the bit is there; the client | mark 5, `tutorial_voice_013`; the bit goes |
| 2097152 | has picked up adena | `ItemPickedUp`, while the bit is there; the client | mark 23, `tutorial_voice_012`; the bit goes |
| 8388608 | sits down | `PlayerSatDown`, while the advice to rest is noted; the client | `tutorial_voice_018`, `tutorial-21z.html`; the bit goes, `await(0)` |

- **The bit of the gemstone** is there only after a click at mark 3, so who picks the gemstone up without having looked at the mark gets no mark 5 from the server, as today.
- **The advice to rest** ends with the next `await`, so it is for the first rest after the wound.
- **The client reports** what it was asked for, and the server answers each number once it comes, whether it asked for it or not, as today. A number of §7 shows that hint. Every other number does nothing.

> 🤖 Machine decision, 2027-01-02: both sources stay, the server's own for the last four rows but the death and the report of the client, instead of one of them: no recording shows which of these events the client of High Five reports by itself. Where both tell of one event, both are answered, as
> today. Not validated by a human.

## 7. By level

**A hint,** when a player gets to the level, up or down, the hint of each level when several come in one pass: for whom it is meant gets voice and mark, and its bit goes; then, for whom it is meant or not, `await` with the number of the next one. A hint whose number the client reports is the same.
Two exceptions, as today: at level 39 only a Kamael is told anything, the next number included, while the report of 16384 goes on to the next number for everybody.

| Level | Number | For | Voice | Mark | Besides | Next |
| --- | --- | --- | --- | --- | --- | --- |
| 5 | 1024 | no mage | `014` | 9 | an arrow to who teaches the class (§4) | 134217728 |
| 6 | 134217728 | everybody | `020` | 24 | | 2048 |
| 7 | 2048 | mages | `019` | 11 | an arrow to who teaches the class (§4) | 268435456 |
| 9 | 268435456 | `FIGHTER` | `021` | 25 | | 536870912 |
| 10 | 536870912 | `FIGHTER`, `ORC_FIGHTER`, `ORC_MAGE`, and who has changed the class | `030` | 27 | | 1073741824 |
| 10 | 536870912 | the other classes of §4 | `021` | 25 | | 1073741824 |
| 12 | 1073741824 | `ORC_FIGHTER`, `ORC_MAGE` | `021` | 25 | | 67108864 |
| 15 | 67108864 | everybody | | 17 | | 4096 |
| 18 | 4096 | everybody | | 13 | | 16777216 |
| 35 | 16777216 | all but Kamael | `023` | 15 | | 32 |
| 36 | 32 | quest 128 is not completed | | 30 | | 16384 |
| 39 | 16384 | Kamael after the first class transfer, before the second | `028` | 15 | | 64 |
| 61 | 64 | quest 129 is not completed | | 31 | | 128 |
| 73 | 128 | quest 144 is not completed | | 32 | | 33554432 |
| - | 33554432 | quest 234 is not completed | `024` | 16 | | 32768 |
| - | 32768 | quest 234 is completed | | 29 | | none: no `await` |

The last two have no level: they come only when the client reports them.

**A letter,** at the same moment, unless its quest is completed: the page in the window, the sound of a mark and an arrow.

| Level | Quest | Page | Arrow |
| --- | --- | --- | --- |
| 18 | `Q10276_MutatedKaneusGludio` | `tw-gludio.html` | (-13900, 123822, -3112) |
| 28 | `Q10277_MutatedKaneusDion` | `tw-dion.html` | (18199, 146081, -3080) |
| 38 | `Q10278_MutatedKaneusHeine` | `tw-heine.html` | (108384, 221563, -3592) |
| 48 | `Q10279_MutatedKaneusOren` | `tw-oren.html` | (81023, 56456, -1552) |
| 58 | `Q10280_MutatedKaneusSchuttgart` | `tw-schuttgart.html` | (85868, -142164, -1342) |
| 68 | `Q10281_MutatedKaneusRune` | `tw-rune.html` | (42596, -47988, -800) |
| 79 | `Q00192_SevenSignsSeriesOfDoubt` | `tutorial-ss-79.html` | (81655, 54736, -1509) |
| 81 | `Q10292_SevenSignsGirlOfDoubt` | `tutorial-ss-81.html` | (146995, 23755, -1984) |

At level 18 the hint comes before the letter.

**The entry from level 6 on:**

- exactly at the level of a letter, while its quest is started: mark 33, at level 79 mark 34. The letter of level 81 has none, as today;
- while the territory war is on (`wars.isOn()`), for who fights in it (`wars.territoryOf`): the mark 636 plus the territory, which is the number of its quest (717 to 725), with the sound `ItemSound.quest_middle` in place of the sound of a mark.

**The marks:**

| Mark | Page |
| --- | --- |
| 9 | for no mage: `tutorial-fighter-017.html`, for a Dwarf `tutorial-fighter-dwarf-017.html`, an Orc `tutorial-fighter-orc-017.html`, a Kamael `tutorial-kamael-017.html` |
| 11 | Human `tutorial-mage-020.html`, Elf and Dark Elf `tutorial-mage-elf-020.html`, Orc `tutorial-mage-orc-020.html` |
| 13, 25 | by class, §4 |
| 15 | `tutorial-28.html`; a Trooper `tutorial-28a.html`, a Warder `tutorial-28b.html`, another Kamael nothing |
| 16, 17 | `tutorial-30.html`, `tutorial-27.html` |
| 24 | `tutorial-newbie-003a.html` to `-003f.html`: Human, Elf, Dark Elf, Orc, Dwarf, Kamael |
| 27 | `tutorial-newbie-002h.html` for `FIGHTER`, `ORC_FIGHTER` and `ORC_MAGE` |
| 29, 30, 31, 32 | `tutorial-32.html`, `-33.html`, `-34.html`, `-35.html` |
| 33, 34 | the letter of the level the player has at that moment: 18 to 68; 79 |

A click at a mark of the territory war does nothing on the server, as today.

## 8. The pages about class transfer and pets

Mark 15 opens the first of them, and their links are numbers. Pages begin with `tutorial-`:

| Link | Page |
| --- | --- |
| `1` to `25` | `22wg`, `22w`, `22ap`, `22ad`, `22bt`, `22bh`, `22cs`, `22cn`, `22cw`, `22db`, `22dp`, `22et`, `22es`, `22fp`, `22fs`, `22gs`, `22ge`, `22ko`, `22kw`, `22ns`, `22nb`, `22oa`, `22op`, `22ps`, `22pp` |
| `26` | by class: Warrior `22a`, Knight `22`, Rogue `22b`, Wizard `22c`, Cleric `22d`, Elven Knight `22e`, Elven Scout `22f`, Elven Wizard `22g`, Oracle `22h`, Orc Raider `22i`, Orc Monk `22j`, Orc Shaman `22k`, Scavenger `22l`, Artisan `22m`, Palus Knight `22n`, Assassin `22o`, Dark Wizard `22p`, Shillien Oracle `22q`; everybody else `22qe` |
| `27`, `28` | `29`, `28` |
| `31`, `33` | Trooper `28a`, `22qb`; Warder `28b`, `22qc` |
| `32`, `34` | `22qa`, `22qd` |

## 9. NewbieGuide

The guide reads the step of the tutorial to know whether this is the first click of a life, and sets it. It has a value of its own for the same question (`firstGift`), which says "no" whenever the step does. So it asks that value alone, and tells the tutorial with one static call,
`Q00255_Tutorial.leaveToTheGuide(player)`, which sets the step to 5: helpers and masters send nobody to the Gremlins any more. The quests call `NewbieGuide.finishErrand` the same way.

It also no longer asks whether the player has the quest of the tutorial at all, since there is none. Today nobody has it while `l2nx.tutorial.skipped` is on, and then no guide answers a click.

> 🤖 Machine decision, 2027-01-02: the guides answer while the tutorial is skipped, instead of a question about that setting in the guide: the setting is about the tutorial. Not validated by a human.

## 10. What players notice

- **The log of quests** has room for 40 quests. Today the tutorial counts as one of them, so the fortieth other quest is refused.
- **"Quest" at a master** who has one other quest for the player (Roien, Gallint, Nerupa, Perwan) opens it at once, in place of a list with one line. Mitraell, Laferon and Vulkus say that they have none, in place of no answer.
- **The choice of where to go** (links 41 and 42) belongs to the page of the master, as the other links of NPCs do: he does not answer who casts or sits at that moment.
- **Who has talked to the helper** keeps that step when they follow a lesson, press mark 1 or set the view back within the 30 seconds after it. Today the Gremlins drop nothing for them until they talk to the helper once more.
- **The shots** follow one rule (§5). Different from today:

  | Who | Today | Now |
  | --- | --- | --- |
  | somebody of another people, or a Kamael after the first class transfer, at the helper or the master of the Kamael | nothing | 200 Soulshots |
  | an Orc Mystic at the helper of the Dark Elves; at Nerupa or Laferon | 100 Soulshots; Spiritshots | 200 Soulshots |
  | an Orc Mystic who has Spiritshots for Beginners, at a helper of Humans, Elves, Dark Elves or Dwarves; more than 100 of them, at Gallint, Mitraell, Nerupa or Laferon | nothing | 200 Soulshots, if the Soulshots they have allow it |
  | a mage at the helper of the Dwarves, when shots are given | no page | `30530-003.html` |
  | whoever gets no shots from the helper of the Orcs or from Vulkus, as they have enough | the voice about shots | no voice |

- **The list of quests the client gets** no longer holds 255, which today stands there with step 0 from the first entry on. What the client of High Five makes of that line is not known from the code, so the first lessons are played once with the real client (tasks, 4.3).
- **A character below level 6** begins the tutorial anew, once (§3).
- **The guides** of the villages answer while the tutorial is skipped (§9).

What nobody can notice, though the code differs: the sit and the pickup are heard in the same pass and not in the next one, a click at a mark in the next one and not in the same; the mask for the client no longer holds the event that was just told, and for a mage it keeps the bit of the hint of level 5; who asks whether a
quest is completed no longer leaves an empty progress of it behind.

## 11. What goes

- From the script: the notes about the territory war (`NRmemo`), which nobody reads; the marks 4, 6, 19, 20, 22, 26 and 28 and the two states of an entry that would show some of them: the server never shows these marks, since the state is never stored and the quests 201 to 206 do not exist; the links 4, 6, 9, 11, 13 and 14 of the window, which only
  pages nobody can reach offer.
- 16 pages: `30400-001`, `30401-001`, `30402-001`, `30403-001`, `tutorial-04`, `-06`, `-07`, `-07a`, `-07b`, `-10`, `-14`, `-31`, `-102`, `-104`, `tutorial-newbie-004a`, `-004b`.
- `QuestMasterHandler`, whose last entry this was.
- `quest.Tutorials`; `UntypedLinks.followTutorial` and its body in `LinkCommandRoute`; the bypass handlers `ScriptLink` and `TutorialClose`: no page that opens in the tutorial window names a script or the link without a number; `Player.closeTutorialHtml`.
- `EventType.ON_PLAYER_SIT`, `ON_PLAYER_ITEM_PICKUP`, `OnPlayerSit`, `OnPlayerItemPickup`.
- The question for 255 in `QuestLog.abandon` and in the list of `QuestWindow`. A client that asks to give up quest 255 is refused as for any quest it does not have.
- Of the old `Quest`: `getOneTimeQuestFlag`, `haveMemo`, the eight methods with `NR` in their name, `removeRadar`, `clearRadar`, `onEnterWorld` and `setOnEnterWorld` (the change of the territory war stops using the last one). Of `QuestState`: the three methods of `memoStateEx` and `showQuestionMark`.

> 🤖 Machine decision, 2027-01-02: pages and marks nobody can reach go, instead of staying for a use nobody has planned: the history keeps them. Not validated by a human.

## 12. What is left of the old script engine

This is for a later change, not for the tasks here. The changes `nx-l2-384-territory-war-quests`, `nx-l2-384-last-bosses`, `nx-l2-384-player-events` and `nx-l2-17-extra-functions-go` take the other scripts that extend `Quest` away. With the tutorial converted only the six events of `nx-l2-384-player-events` are left (`CtF`, `Deathmatch`, `Elpies`, `Rabbits`, `Race`, `TvT`); when they are in too, no script extends it; of the server only `LongTimeEvent` still does, by way of the old `Script`. Then:

| Part | Who uses it then | What can become of it |
| --- | --- | --- |
| `Quest` as a base class: handlers, `add..Id`, `set..Id`, annotations, static helpers; most of its 3,596 lines | `LongTimeEvent`, for its name and place alone | goes |
| `Quest` as the entry of a quest: number, name, title, items | `Quests.define`, `QuestRegistration`, `QuestProgress`, `QuestLog`, `QuestWindow`, `QuestState`, `DimensionalRift`, `AdminQuest`, `AdminShowQuests` | a small record of the slice `quest` |
| two static texts and `Quest.addSpawn` | `Talk`, `Click`, `QuestTalks`, `QuestWindow`; `FishFights`, `KrateiArena` | the texts to the slice `quest`, the spawns to `Spawns` |
| `QuestState`, `State`, `QuestType` | `QuestProgress`, `QuestLog`, `QuestStates`, `QuestTable`; by themselves `VillageMaster`, `VillageMasterKamael`, `SkillLearning`, `Subclasses`, `DimensionalRift`, `AdminShowQuests` and the scripts `Jinia`, `Kier`, `Asamah`, `Tunatun`, `FourSepulchers` | the callers ask `Quests.of`; what is stored moves into `QuestProgress` |
| `QuestTimers`, `QuestTimer`, `PlayerTimers`, `TimerExecutor`, `TimerHolder` and two interfaces | `Quest`; the lists of timers in `Npc` and at the exit of `Player`; `AdminQuest` shows them | goes |
| `QuestListeners`, the package `mechanics.events.annotations` and its listener | `Quest` | goes |
| `OnKillNotifyTask` | nobody, already today | goes |
| `ScriptManager`: loading in stages, scripts by name | `WorldLoader`, `OldScriptEvents`, `AdminEvents`, `AdminQuest`; `checkNotStaging` in 14 places | goes |
| `ScriptManager`: quests by name and number | `Quests`, `QuestLog`, `QuestWindow`, `QuestState`, `DimensionalRift`, `AdminShowQuests` | the slice `quest` keeps its entries |
| `ScriptEngine`: the scripts with a `main` | the two master handlers, and the old scripts | only the handlers |
| `OldScriptEvents`, `LastScriptNpc`, `WorldFacts.current` | `FollowScriptLinkHandler`, `PlayerWorldEntry`, `NpcClick`, `Guard`, `Quest` | goes |
| the old `Event`; the old `Script` | nobody; `LongTimeEvent` | goes |
| `LongTimeEvent` | `Events`, `EventRegistration`, `EventDropManager` | stays as the clock of an event, without a superclass |
| `EventDispatcher`, `EventType`, `ListenersContainer` and the events | the script API itself (`NpcHooks`, `PlayerHooks`, `SummonHooks`, `ZoneHooks`, `ScriptRegistration`, `SwingWatch`) and some 30 classes that raise events; the handlers `AutoPlay`, `OfflinePlay`, `JailHandler`, `PremiumManager` | stays; event types without a listener go |
| `QuestSound` | 17 scripts, this one, the effect `Sow` and `CaptchaManager` | may move to `message` |

## 13. How the old behaviour is kept

The recorder of the runbook plays quests that somebody gives, and this one nobody does. So the outcomes are read from the old class **before** it is replaced, each registration is followed to the event of the server first, and the tests pin them with `ScriptPlay` and `PlayerPlay`. Where the tables here and the old class disagree the class is right, but for what §5 and §9 to §11 decide, and the
task says so. Two places where it is easy to go wrong: the page for the tutorial window goes to the port of the player and not through `showHtml`, and the listeners of today are there only while their bit was told to the client.

| Test | Pins |
| --- | --- |
| `FollowTutorialLinkHandlerTest`, `ReportTutorialEventHandlerTest` | each fact for an offered link and for a report; none for a link of another window, in a flood, for the button that closes |
| `SwingWatchTest`, `SeatsTest`, `GroundItemTest` | told once for a swing, which is not refused, also after a second `begin`; nothing before `begin`, after `end` and of another player, who has no listener at all; the fact of who sits down, and none for who is hindered; the fact of a pickup by a player, and none for one by a servitor |
| `Q00255_TutorialTest`, **lessons** | each reminder at an entry; each class with its voice and first page; the timers at 5 s and 30 s, one at a time, also after a lesson was left early; who is dead at 5 s; who leaves before; who has been to the helper a moment ago and follows a lesson; each link; each mark of §4 for each class, the place of the Elves included |
| **village** | every row of the helpers for the own people, fighter and mage, and for another one; each step; the voice after 30 s at step 0 and 3, none at step 2; the gemstone of a second Gremlin while one is held, and while none is; each master with page 1, 3 and 4; the payment at the borders: step 3 and 4, 200 and 201 Soulshots, 100 and 101 Spiritshots; an Orc
  Mystic; link 31 twice; links 41 and 42; the reminder after 60 s, none from Gallint |
| **newcomer** | each row of §6 at level 5 and 6; 30 and 31 % HP; the gemstone with and without mark 3; the rest after the wound, after a further `await`, and without a wound; adena once; each mask the client is told; the watch for swings begun at an entry below level 6, ended by the hint about the wound and by level 6, and not begun for who had the hint or enters from level 6 on |
| **level** | every row of §7 for somebody it is meant for and somebody it is not, by level and by report; two levels in one pass; each letter for a quest not begun, started and completed; each entry at the level of a letter, one level above, and at 81; a fighter of the territory war, somebody else, a war that is over; each mark by race and class; each link of §8 |
| **setting** | nothing is registered while the tutorial is skipped |
| `NewbieGuideTest` | the cases it has today without the quest: the first click by `firstGift` alone, the step 5 afterwards, an answer for everybody |
| `LinkCommandRouteTest`, `QuestLogTest`, `PlayerTest` | lose the cases of what goes; 255 is refused by `abandon` like a quest the player does not have |

- **The script is broken once on purpose,** in each of its three tables and in the script: a test turns red for that reason, or the test is made stronger.
- **On the started server** one new scene, `FirstStepsOfANewcomer`, plays what the unit tests cannot know, with a Human Mystic who sends what the client sends: that a real pickup, a real rest, a real swing and a real kill reach the script, that the links of both windows lead to it, and that the progress outlives an exit. Every mark and every voice comes once, in its order.
- **The frozen lists** of `archunit-store` are not touched by the groups 1 to 3: fewer violations than listed are allowed. Group 4 cleans them.

> 🤖 Machine decision, 2027-01-02: no delta specs: no living spec describes the tutorial, and what changes for a player stands in §10. Not validated by a human.

## 14. Cost on the world loop

| When | Work |
| --- | --- |
| a player enters | one look at the level, and for a fighter of the territory war two questions |
| a level is gained | one look into the table of §7 |
| a swing at a player below level 6 who has not had the hint about the wound | one event, one look at the HP, as today |
| a swing at anybody else | nothing new: the question whether somebody listens, as today |
| any player sits down or picks an item up | one fact; a look at the number of the item or at a flag |
| a newcomer | one timer for the lessons and one for the helper at most, one of 60 s after the master |

Nothing runs by itself and nothing walks over players. A rest and a pickup publish one fact each, which they do not today; both are rare beside a swing.

## Open questions

None.
