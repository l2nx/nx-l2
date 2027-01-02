# Design

A point is one thing a check turns red for. Groups 1 to 7 give 115 points a test, each a line of a table below; the guard that hits back stands for two. Groups 8 and 9 and
task 7.5 prove the points that a test held already. Short names:
`server`, `scripts` and `boot` are the modules of `chronicles/high-five`. A fault names the file and the method it is put into, as the code is when this change begins.

## 1. Rules for every task

**The lightest test.** A rule that one class decides is proved in the test of that class. A scene on the started server is for a point where several real
parts have to meet: a packet, the datapack, a zone, a script, the view of another player.

**The time.** A scene moves its own clock: `RecordedFight.play` in steps of 50 ms, `skip` in one step, `playUntil` until something has happened. A light test uses the clock of
`WorldLoopExtension`, `ScriptPlay.pass` or `ManualGameClock`. Nothing new sleeps, waits for real time or uses Awaitility.

**The proof.** For each point the task puts the fault of its table into the code, runs the test and reads why it is red: the message has to name the point, not a broken setup.
Then the fault goes, and the test is green. The faults of the tables come from reading the code; none of them has been played yet. The report of the task has a line for each point: the fault, and what the test said. A fault that leaves the test green means that the test
proves nothing, so the test changes, not the fault. Another fault may take the place of the one named here when it breaks the same point better; the report says so.

**A scene** goes into the file of its group by the alphabet, takes away what it has put into the world, and passes in a shuffled order
([spec 007 §10](../../../docs/specs/007-java-conventions.md#10-scenes-on-the-started-server)). Files of scenes are shared, so the tasks of one file run one after another.

**Who plays what.** Each task runs its own tests, those with a database too, and of the scenes only its own group: `boot:test --tests '*SiegeScenes$GuardsOfASiege*'`. Every such run starts
the whole server. So the faults of one group go into the code together, one run shows the red ones and one the green, as §10 tells it for the held points. A run that finds no test, or tests of another group,
proves nothing. Task 1.2 changes every scene: the full check of its batch plays them.

**A bug** that a new test finds gets an issue. When the repair is not part of the batch, the point waits for it, and its live scene stays.

## 2. The tools

### 2.1 Four things a scene can do

| Tool | What it does | Who needs it here |
| --- | --- | --- |
| `RecordedFight.follow(name, words)` | lets the pause between two links pass (`follow-link`, 300 ms), takes the last page the client was sent, finds the one link whose button or target has these words, and sends the packet a client sends for it (`23`). Fails when no link or more than one fits | `HuntOfANewQuest` (§7), the scenes of §8 |
| `RecordedFight.enter(name, class, level, before)` | makes a character, connects the client that records, runs `before`, then `PlayerWorldEntry.enter`. At the end of the scene the character leaves by `leaveWorld` | three scenes of `ComingBack` (§3) |
| `RecordedFight.told(name, key)` | whether the client was sent this system message since `record()`; the number comes from `P267Messages.id` | `PlacesBeyondTheWorld` (§3), `WarOfTheTerritories` (§6), `AttackOnTheHallOfSuffering` (§8) |
| `ClanOfAScene` in `SiegeScenes` | stores a clan with its leader, puts it into `ClanTable`, gives it a castle, and takes all of it back at the end | `GuardsOfASiege`, `HeadquartersAtACastle`, `WarOfTheTerritories` (§6) |

- The page is kept from the packets of a dialog (`19` and `fe:8d`), whether or not the scene records. `follow` therefore proves the page, the link in it and the check of the server at
  once: `FollowLinkHandler` takes only what an open window offers. Fields for input (`$value`) are not filled in: no scene of this change has one.
- The pause belongs into `follow`: within it the server drops a link and says nothing, and the scene would look for the fault elsewhere.
- `reenter` stays as it is. Its records hold the steps of showing what is worn, and the whole entry would change them.
- `PathOfALord` has what `ClanOfAScene` does already. It moves over, so that the helper is played from its first commit on.

> 🤖 Machine decision, 2026-12-26: `follow` reads the packet, instead of asking the server for its open windows. What the client was not sent cannot be clicked. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: `ClanOfAScene` stays in the file of the sieges, instead of in `HighFiveServerTest`: only scenes of sieges need it, as §10 of spec 007 says. The clans of the halls
> keep their own helpers, for these give no castle. Not validated by a human.

**Test.** Each tool is proved by the scenes that use it. In the task itself: `PathOfALord` passes with `ClanOfAScene`, and with the page of its first link taken away `follow` names the missing link.

### 2.2 One check at the end of every scene

It stands beside the check of the relations, in `RecordedFight`, and holds for every scene without a line in it.

**The messages** (`KnownMessages`). The number of parameters of every system message (`62`: the id, then the number) has to be that of the text in the client. No more of the packet is read: each parameter
goes out with its type before it, so a reader follows whatever was written. That the amounts go out with 64 bits is held by `MessageMappersTest`. The numbers lie in a test resource,
`message-parameters.txt`: the id of a message and how many parameters its text names.

> 🤖 Machine decision, 2026-12-26: the resource is written once from the texts in the annotations of `SystemMessageId` in commit c87224f8d0 (429a2edeac takes the class away), and only for the messages of
> `P267Messages`. It holds numbers, not the texts of the client. Not validated by a human.

A parameter is a `$` with a letter and a digit, counted once however often it stands. Two texts are written differently and count as one each: `$S1` (601) and `$1s` (1781).

> 🤖 Machine decision, 2026-12-26: a message without a line in the resource fails the scene, instead of passing unread. Who adds a message adds its line. Not validated by a human.

**What it costs the scenes there are.** No recorded scene (`fights`, `voyages`, `worn`) holds a `62`, so no record changes. Read over the code, every
direct call has the number of its text but eight, all refusals at the entry of a dungeon: `C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY` goes out without a name in five scripts, and
`IN_ANOTHER_INSTANCE_ZONE` with one too many in three. Six of the eight stand in scripts that are rewritten before group 7; `IceQueensCastle` and `UrbanArea` stay. No scene plays them today. Messages whose
key is chosen at run time were not read.

**What may turn red.** Each red is read by itself: a fault of the server gets an issue or a repair of its own. The check gets no list of exceptions and no switch for one
scene. When a bug of the server cannot be repaired within the batch, the check waits for the repair.

> 🤖 Machine decision, 2026-12-26: the bag of the client is not compared at the end of each scene. The server shows a bag only after the entry, which few scenes play, and `InventoryEventsTest` compares what the
> client is told with the inventory over random moves (§9). Not validated by a human.

| Point | Test | Fault (file, method) |
| --- | --- | --- |
| a message has the parameters of its text | the end of every scene | `MessageShownMapper.map`: the last parameter is left out |

## 3. The player on the started server

All in `PlayerScenes`, but for the counts below zero.

| Point | Scene | What it asserts | Time | Fault (file, method) |
| --- | --- | --- | --- | --- |
| who comes in dead gets the window and returns to the town | `ComingBack` | entry with 0 HP: `00<hero>01`; after `7d 00000000` and the arrival (`onTeleported`) the player stands in the town, alive | 2 s | `PlayerWorldEntry.enterWorld`: no `RestartPoints.offer` |
| the hardware a client reports is kept for its account | `ComingBack` | with `hardware-id.enabled` the account has the reported address after five seconds | 5 s | `PlayerWorldEntry.enterWorld`: no `setHardware` |
| the window of the languages comes with the entry | `ComingBack` | a character without a language gets the window | none | `PlayerWorldEntry.enterWorld`: no `LanguageWindow.offer` |
| others see that a player walks | `WhatOthersSee` | the button of walk and run (`56`): the others are told the new gait | 1 s | `UseActionHandler.walkOrRun`: no `setWalking` |
| others see the other shape | `WhatOthersSee` | the scroll 10131: the others are told the transformation | 5 s | `Transformation.onStart`: transforms nobody |
| others see the sign of a store | `WhatOthersSee` | the others are told kind and title | 1 s | `StoreWindows.showSign`: tells nobody |
| a servitor has its window, others see it, the window closes with it | `ServitorsOfThePlayer` | skill 25 by `39`: `b2` for the master, a stranger sees the NPC; after its death and decay `b7` | up to 30 s | `Summon.deleteMe`: no `OwnSummonLeft` |
| a collar calls the wolf | `ServitorsOfThePlayer` | `19` with the item 2375: `b2` for the master | up to 10 s | `UseItemHandler.use`: the handler of the item is not called |
| two duels in a row, each begun, given up and won | `FightsOfPlayers` | challenge, yes and surrender as packets, then the other way round: both get start and end twice | about 30 s | `Duel.restorePlayerConditions`: the second player is not let go |
| the icons of load and weapon light up and go out | `LoadCarried` | `StatusIconsShown.of` with a load, with a weapon above the grade, and without both | none | `StatusIconsShown.of`: load and weapon exchanged |
| a click beyond the world moves nobody | `PlacesBeyondTheWorld` | `0f` by mouse and by keys, at each edge of the numbers a packet can hold, and 65,536 units away inside the world | 1 s each | `MoveToHandler.handle`: `dx` as an `int`; red by the 65,536, whose square is 0 there. The edges are refused before, by `Geo.standable` |
| nothing is dropped there | `PlacesBeyondTheWorld` | `17` at the same places: the message that it is too far away, the item stays | 1.1 s each | `DropItemHandler.handle`: no check of the distance |
| the player walks on afterwards | `PlacesBeyondTheWorld` | a click 200 units away: it gets there | 4 s | `MoveToHandler.handle`: the click gives no order |
| nobody is thrown out for a count below zero | `InventoryDecodersTest` of 267 | drop, destroy and crystallize with -1 are read as they were sent | none | `InventoryDecoders.drop`: throws for a count below 0 |
| the fishing skill finds the water, takes the lure and casts | `LineInTheWater` | a rod and a lure before the water at (42324, 203760): one lure less, the line is out | up to 2 min | `Fishing.onStart`: refuses once the lure is taken |

> 🤖 Machine decision, 2026-12-26: `LineInTheWater` plays without a `Ground`: where no tile lies, `Fishing.computeBaitZ` asks the zones of the datapack alone. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: a count below zero is a light test of the decoder, instead of a scene: that the bag stays is held by the tests of the three handlers (§10). Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the window of the languages is played by the client of 267 alone, instead of by both. The offer is one line for all protocols. Not validated by a human.

## 4. Light tests of the server and the scripts

### 4.1 Clans, parties and the chat

| Point | Test | What it asserts | Fault (file, method) |
| --- | --- | --- | --- |
| who says no to a clan stays out | `ClanMembershipCommandsTest` | a valid invitation and the answer no: no `addClanMember` | `AnswerClanInvitationHandler.handle`: `accepted` is not asked |
| who joins gets the window of the clan, the others see who it is | `ClanMembershipCommandsTest` | `ClanShown` for the new member, `ClanMemberJoined` for the others | `AnswerClanInvitationHandler.join`: no `ClanWindows.show`; then no `ClanMemberJoined` |
| a change of the reputation reaches every member | `ClanWindowsTest` (new) | two changes in one pass: each member is told `ClanChanged` once, at its end | `Clan.setReputationScore`: no `tellChanged` |
| who asks for a crest gets the picture as it was sent | `AskCrestHandlerTest` (new) | the bytes of the stored crest; nothing for a crest of another kind | `AskCrestHandler.handle`: `found` turned round |
| who has joined is stored in the clan | `ClanJoiningJdbcTest` (new, database) | the row of the character names the clan after the save, and after a new load | `Player.characterRow`: no clan |
| who is dismissed while leaving the game is not brought back by the last save | `ClanDeparturesJdbcTest` (database) | logout and dismissal in one pass, then the saves one by one: no clan in the row | `ClanDepartures.attempt`: at once, not `whenSettled` |
| a shout reaches everybody | `OpenChannelsTest` | shout and trade at the reach of the server | `OpenChannels.reachedBy`: nobody |
| the general chat is heard near by, and not far away | `OpenChannelsTest` | the audience at the range and one beyond it, the speaker included | `OpenChannels.whoSees`: range 0 |
| each hears a line of the general chat once | `OpenChannelsTest` | nobody is in the audience twice | `OpenChannels.whoSees`: the speaker is added twice |
| a clan line reaches the members in the game | `GroupChannelsTest` | the audience is the members online | `GroupChannels.clanChannel`: the speaker alone |
| the chat of a room stays in it | `GroupChannelsTest` | the audience of a party room and of the room of a channel, and the refusal outside | `GroupChannels.channelRoomChannel`: the speaker alone; then `matchRoomChannel` |
| who is asked into a party may drop an item meanwhile | `DropItemHandlerTest` | a drop while the question is open | `DropItemHandler.mayDrop`: false while `PlayerRequests` holds the player busy |
| the windows of a party follow when one leaves or is dismissed | `PartyInvitationTest` | the others are told `PartyMemberLeft`, who went `PartyClosed` | `Party.removePartyMember`: no `PartyMemberLeft` |
| both are told why a duel does not begin | `AnswerDuelChallengeHandlerTest` | challenger and challenged get the same reason | `AnswerDuelChallengeHandler.accept`: the challenger hears nothing |
| a blow at a pet flags as one at its owner | `AttacksTest` | the enemy is the pet of another player: the flag is up | `PvpFlag.raiseAgainst`: only a target that is a `Player` itself has an enemy |

> 🤖 Machine decision, 2026-12-26: "each hears a line once" is asked in `OpenChannelsTest`, instead of in a scene with four players: the audience is made in one place. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the drop during an invitation stands in `DropItemHandlerTest`, instead of in the test of the party: the rule belongs to the drop. Not validated by a human.

### 4.2 Goods, services and vehicles

| Point | Test | What it asserts | Fault (file, method) |
| --- | --- | --- | --- |
| who cannot pay a bid is told, and none is kept | `ItemAuctionTest` | a bid above what is held: no bid, the adena as before, the reason told | `ItemAuction.bid`: the answer of `reduceItemCount` is not asked |
| a higher bid of one's own costs the difference | `ItemAuctionTest` | 200, then 300: 300 are gone | `ItemAuction.bid`: the whole new bid is taken |
| a bid is given back once | `ItemAuctionTest` | `cancelBid` twice: true, then false, the adena once | `ItemAuction.cancelBid`: the bid is not marked |
| an auction ends at its time, with everybody away | `ItemAuctionInstanceTest` (new) | the end of a started one passes: it is finished once, for the highest bidder | `ItemAuctionInstance.scheduleState`: no timer for a started one |
| out a second before the body of the pet goes, with the last save on its way: every thing is there once | `DeadPetJdbcTest` (new, database) | bag and rows after the next entry | `Pet.deleteMe`: `transferItemsToOwner` also when the master has left |
| a second entry changes nothing | `DeadPetJdbcTest` | logout and login once more: the same bag, the same rows; among the things a stack of a kind the bag has already | `PetInventory.giveWithoutControlItem`: `of` for `takeFrom` |
| two collars: the next pet brings the things and gives them back | `DeadPetJdbcTest` | they are with the next pet, then in the bag, each once | `PetInventory.restore`: takes nothing from `KeptPetItems` |
| a player is told the list of the classes after each change | `PlayerLoadTest` | `ClassesShown` after a class is added, changed and replaced | `ClassTransfers.announce`: no `ClassesShown` |
| an airship without passengers and without a dock is put away after a minute | `AirShipManagerTest` | after 59 s it is there, after 61 s it is gone | `AirShipManager.watch`: never |
| others see a passenger leave the boat | `BoatCommandsTest`, `GetOff` | the viewers are told `WentAshore` | `LeaveBoatHandler.handle`: the viewers are not told |
| a fish bites | `AnglingTest` | after the first check the wait is over and the fight begins; a fish that never bites leaves the line out | `Angling.checkBite`: `>` made `<` |
| the certificates of 65 to 80, each its own book, once, and none below the level | `SubclassCertificationTest` | one test over link, level and book, each with one level less | `SubclassCertification.register`: 70 made 65; then `certify`: the level is not asked |
| a recipe is learned from its item, which is used up | `RecipesTest` | learned and one item less; known already, too hard or no room: nothing is taken | `Recipes.onItemUse`: the item is not taken |
| the link of the freight opens the service and shows the receivers | `FreightTest` (new) | `package_deposit` at an NPC, with and without another character | `Freight.onCommand`: no `NpcServices.open` |
| `.lang` keeps a language the server has, and no other | `LangTest` (new) | `ru` is kept, an unknown one is not | `Lang.onCommand`: no `setLang` |
| no second hourglass within twenty hours, and it is said when | `PriestOfBlessingTest` | with a `Bag`: refused with hours and minutes, sold again after the time | `PriestOfBlessing.sell`: the time is not kept |
| the stick of the gatekeeper costs 10,000 adena | `LoveYourGatekeeperTest` | the price is taken with the stick | `LoveYourGatekeeper.sellStick`: no `takeItems` |
| the blessings of Kegor end when their player leaves the game, and go on in the mine of another | `MithrilMineTest` | two players, each in a mine of its own: one leaves, the other is still blessed | `MithrilMine.handOverThePotion`: the timers without the player |

`DeadPetJdbcTest` stands on `CharacterLoopFixture`, which gets the templates of a collar and its pet. It is one table: one collar or two, and how long before the end of the body the master leaves.

> 🤖 Machine decision, 2026-12-26: the mine is a light test, instead of a scene: a run of its own for each player is the work of `ReflectionScope`, which `ReflectionEntryTest` and `ReflectionScopeTest`
> hold. Not validated by a human.

## 5. Quests by hunting

One test for each quest, all the same way: take the quest by its link, kill until the last trophy, ask for the reward, then look at bag, step and end. `ScriptPlay` plays it with the `Bag`, in which every
chance comes true. The chance itself is asserted by `Bag.chanceOf`. No time has to pass.

`HuntsTest` has the quests that ask for a number of trophies, `TrophiesForSaleTest` those that pay by the piece. Both lie beside `LostItemsTest`.

> 🤖 Machine decision, 2026-12-26: two classes with a table each, instead of a class for each quest: 19 classes would repeat one course. A quest that has a class keeps it for what is its own.
> Not validated by a human.

| Point | Test | Fault (file, method) |
| --- | --- | --- |
| Q00036: five pieces of iron, then the kit | `HuntsTest` | `Q00036_MakeASewingKit.collect`: does not go on |
| Q00157: 20 ores, a buckler | `HuntsTest` | `Q00157_RecoverSmuggledGoods.reward`: no buckler |
| Q00277: 20 stones, two charms | `HuntsTest` | `Q00277_GatekeepersOffering.reward`: one charm |
| Q00278: 300 manes, a reward | `HuntsTest` | `Q00278_HomeSecurity.reward`: no reward |
| Q00291: 40 pelts, a gift | `HuntsTest` | `Q00291_RevengeOfTheRedbonnet.reward`: asks for 41 pelts |
| Q00295: 50 stones, a ring, the next time adena | `HuntsTest` | `Q00295_DreamingOfTheSkies.reward`: no ring |
| Q00297: 20 stones, two tokens | `HuntsTest` | `Q00297_GatekeepersFavor.collect`: does not go on |
| Q00303: 10 arrowheads, 1,000 adena | `HuntsTest` | `Q00303_CollectArrowheads.reward`: 100 adena |
| Q00313: 10 sacs, 3,500 adena | `HuntsTest` | `Q00313_CollectSpores.reward`: no adena |
| Q00319: 5 skins, adena and a potion | `HuntsTest` | `Q00319_ScentOfDeath.reward`: no potion |
| Q00356: both pouches, experience | `HuntsTest` | `Q00356_DigUpTheSeaOfSpores.collect`: never both |
| Q00379: 80 leaves and 100 stones, a wine | `HuntsTest` | `Q00379_FantasyWine.brew`: no wine |
| Q00431: 50 crystals, 25 echo crystals | `HuntsTest` | `Q00431_WeddingMarch.reward`: no crystals |
| Q00432: 50 crystals, 25 echo crystals | `HuntsTest` | `Q00432_BirthdayPartySong.reward`: one crystal |
| Q00623: 100 of each of three kinds, a reward | `HuntsTest` | `Q00623_TheFinestFood.collect`: the other kinds are not asked for |
| Q00317: shards sold by the piece | `TrophiesForSaleTest` | `Q00317_CatchTheWind.sell`: the shards stay |
| Q00338: leathers sold, a bonus from ten on | `TrophiesForSaleTest` | `Q00338_AlligatorHunter.sell`: the leathers stay |
| Q00661: three kinds of trophies sold together | `TrophiesForSaleTest` | `Q00661_MakingTheHarvestGroundsSafe.sellTrophies`: the gems are not counted |
| Q00688: necklaces sold at 3,000 each | `TrophiesForSaleTest` | `Q00688_DefeatTheElrokianRaiders.sell`: the necklaces stay |
| Q00640: the News Informer takes six fangs for one Asofe | `Q00640_TheZeroHourTest` (new) | `Q00640_TheZeroHour.register`: the talk for Kahman alone |

## 6. Sieges and wars

**Light tests.**

| Point | Test | What it asserts | Fault (file, method) |
| --- | --- | --- | --- |
| who stands inside is told of the combat zone and of its end | `SiegeZoneTest` | `YOU_HAVE_ENTERED_A_COMBAT_ZONE` with the begin, `YOU_HAVE_LEFT_A_COMBAT_ZONE` with the end | `SiegeZone.onEnter`: no line; then `updateStatus` |
| the siege of a fort begins again after its end | `FortSiegeTest`, `Course` | begin, end, register, begin | `FortSiege.finish`: `ending` stays |
| a damaged gate of a hall is whole when its siege begins | `ClanHallSiegeTest`, `WhoIsInside` | the begin calls `hall.spawnDoor()` | `ClanHallSiege.openTheBattlefield`: no call |
| a gate of a castle is whole in the next siege | `SiegeCourseTest` | begin and end call `castle.spawnDoor()` | `Siege.begin`: no call; then `finish` |
| a clan hears once in twenty seconds that its headquarters are struck | `SiegeFlagTest` | struck twice, and again after 20 s: two messages | `SiegeFlag.struck`: goes on talking |
| headquarters that are broken are out of the siege | `SiegeFlagTest` | the death takes the flag from its `SiegeClan` | `SiegeFlag.die`: no `removeFlag` |
| a ward loses to a sword, in a war only, and not to a skill | `TerritoryWardTest` (new) | a table over `canBeHurtBy` | `TerritoryWard.canBeHurtBy`: never |
| a catapult calls the defenders of its own territory only | `TerritoryWarQuestsTest`, `AnNpcOfATerritory` | 36499 is that of Gludio, a fighter of territory 82 is not called | `TerritoryWarQuests.Territory.catapult`: one territory off |
| a healer heals a guard that fights | `SiegeGuardFightTest`; once more with the real healers in `GuardsOfASiege` | a wounded friend in a fight, and one that does not fight | `SiegeGuardAI.heal`: always false |

> 🤖 Machine decision, 2026-12-26: the catapult stands in `TerritoryWarQuestsTest` of `scripts`, instead of beside the ward: the test of the ward lies in `server` and cannot see the quest. Not validated by a
> human.

**Scenes,** all in `SiegeScenes` by `stageAlive`.

| Point | Scene | What it asserts | Time | Fault (file, method) |
| --- | --- | --- | --- | --- |
| an archer shoots the attacker on sight | `GuardsOfASiege` | at the fort 101, the castle of Gludio and the hall 34 | 25 s | `SiegeGuardAI.thinkActive`: hates nobody it sees |
| the captain of a fort attacks on sight, and not the holder | `GuardsOfASiege` | NPC 35677 with an attacker, then with a member of the owner | 15 s | `FortCommander.addDamageHate`: does not call `super` |
| a guard hits back, in the open too | `GuardsOfASiege` | the attacker is hurt | 15 s | `SiegeGuardAI.hit`: no `doAttack`; then `doAttack` only while the residence is under siege |
| a guard walks home when the enemy is gone | `GuardsOfASiege` | it stands within 40 of its spawn | 40 s | `Defender.returnHome`: is never away |
| guards that appeared with nobody near attack who comes later | `GuardsOfASiege` | the player is away until the region sleeps, the siege begins, the player comes | 95 s and 20 s | `World.Newcomer.wake`: an idle one is not woken |
| the end of the siege of a fort leaves the guards of a castle | `GuardsOfASiege` | Gludio and the fort 101 under siege, the fort ends: the guards of Gludio stand | 10 s | `FortSiegeGuardManager.unspawnSiegeGuard`: takes every `Defender` of the world |
| an attacker sets up either headquarters at a castle | `HeadquartersAtACastle` | the skills 247 and 326 in the siege of Giran: the flag stands and is that of the clan | 6 s each | `SiegeFlag`, constructor: no `addFlag` |
| a planned war of the territories begins at its hour, and both owners are told | `WarOfTheTerritories` | `planWar`, then `TERRITORY_WAR_HAS_BEGUN` for both, both zones active | from 21 min before, by `skip` | `TerritoryWarManager.beginOrPlanTheNext`: no `startTerritoryWar` |
| a real death counts for the quest of the killer | `WarOfTheTerritories` | a warsmith dies: one kill in Q00738 | 5 s | `TerritoryWarQuests.register`: does not hear `CreatureDied` |
| the war ends for both, and the zones rest | `WarOfTheTerritories` | `TERRITORY_WAR_HAS_ENDED`, the quests over, the zones inactive | its length, by `skip` | `TerritoryWarManager.ScheduleEndTWTask.run`: no `endTerritoryWar` |

Without the attack in `SiegeGuardAI.notifyActionAttacked` a guard hits back all the same: `Attackable.addDamage` gives it the hate, and its next thought begins the fight. So the fault stands in `hit`.

`skip` makes one pass. A step of the war that plans the next one needs a pass of its own, so the scene skips from step to step, not over all of them.

## 7. Monsters, instances and the world

| Point | Test | What it asserts | Time | Fault (file, method) |
| --- | --- | --- | --- | --- |
| a shaman of the datapack casts at its enemy | `CombatScenes`, `MonstersOfTheDatapack` | NPC 20292 casts 4151 or 4160 | up to 60 s | `NpcData.parseDocument`: a skill of attack is in no scope of attack or range |
| it heals itself | `MonstersOfTheDatapack` | at a tenth of its health it casts 4065 on itself | up to 60 s | `NpcData.parseDocument`: `HEAL` made `UNIVERSAL` |
| a follower of Abigore blows itself up | `MonstersOfTheDatapack` | NPC 18567 at 29 % of its health casts 4614 | 10 s | `NpcData.parseDocument`: `SUICIDE` made `GENERAL` |
| a blink is a flight for those who look on | `CombatScenes`, `HitsNobody` | the bystander gets `d4` | 2 s | `Blink.onStart`: no `Flights.show` |
| Valakas sleeps and his nest opens when his time passed while the server was down | `RaidScenes`, `RaidsOnValakas` | dead with a date behind and one ahead: his status, and whether he stands | none | `Valakas.onActivate`: no `spawnDormantValakas` |
| the Rift costs each member its fragments; when one cannot pay, nobody does | `ReflectionScenes`, `LeavingTheDimensionalRift` | `DimensionalRiftManager.start` with enough and with too few | none | `DimensionalRiftManager.start`: goes on after the page without fragments |
| the Rift ends when one of two leaves the game inside | `LeavingTheDimensionalRift` | `leaveWorld` of one: the other stands in the waiting room | one pass | `Party.removePartyMember`: no `partyMemberExited` |
| a quest from the word to the adena, by the packets of a client | `ScriptScenes`, `HuntOfANewQuest` | Q00303 by `follow`, the marksmen die by the hero, the real bag has the adena | about 10 s for the last kill to be told | `Attackable.notifyKill`: the condition turned round |
| the menu of `//reload` offers the kinds that stay and no other | `AdminReloadTest` (new, `scripts`) | the links of the page | none | `AdminReload.RELOAD_COMMANDS`: one kind more |
| a kind there is not is answered with the usage | `AdminReloadTest` | five kinds that are gone | none | `AdminReload.onCommand`: silence |
| a reload of the settings tells the login server the listing | `ScriptScenes`, `FileReloads` | the `LoginPort` of `HighFiveServerTest` keeps what it is given | none | `AdminReload.onCommand`: no `settingsChanged` of the login |
| a game master stays one after it | `FileReloads` | the access level before and after | none | `AdminReload.onCommand`: takes the access level after the reload |
| a swimmer gets away from the edge of the sea bed | `StraightSwimTest` | six directions from the foot of an edge, on slanting lines: some lead away, none ends in rock | none | `ClassicGeoEngine.swim`: one turn at most |
| a swimmer goes up a steep slope of several cells | `StraightSwimTest` | from the bed to open water above it | none | `StraightSwim.riseAndEnter`: rises once in a swim. That it rises at all is held by the rows there are |

- `FileReloads` has a scene that waits for the files of a reload by Awaitility. The two points about the settings stand in that scene and add no wait of their own.
- The shores are built by hand as cells of `TestTile`: an edge with a closed side, met on a slanting line, so that the first turn ends beside a wall; and a stair of cells, each more than one step
  above the last. No cell comes from a tile of the client.

> 🤖 Machine decision, 2026-12-26: one shape for the edges and one for the slopes, instead of one for each of the 25 places of the live run. The places differ in height and direction, which the six directions and
> the height of a step stand for. Not validated by a human.

## 8. Dungeons whose scripts are rewritten

These scenes come after `nx-l2-384-gracia-halls`, `nx-l2-384-heart-of-infinity`, `nx-l2-384-seed-of-destruction` and `nx-l2-384-tower-of-naia`. They ask the scripts as a player does, by talk and `follow`, and
never call a method of a script. Those changes bring scenes and tests of their own. Where one of them asserts a point by then, the task puts the fault in, reads the red and adds nothing.

> 🤖 Machine decision, 2026-12-26: such a point is proved and not written again, instead of a second scene of the same run. Not validated by a human.

| Point | Scene | Time | Fault (script, what it does) |
| --- | --- | --- | --- |
| Suffering: refused without a party | `GraciaScenes`, `AttackOnTheHallOfSuffering` | none | `HallOfSuffering`, `mayBegin`: a player alone may |
| refused without the quest | the same | none | `HallOfSuffering`, entry: no rule for the quest |
| the member goes in with its leader | the same | none | `HallOfSuffering`, entry: the leader alone |
| five rooms, one after the other, then the twins | the same | 5 times 10 s | `HallOfSuffering`, the rooms: the twins after the fourth |
| the twins fall together, and Tepios comes | the same | 1 min | `HallOfSuffering`, victory: no Tepios |
| a member goes back into the run alone after a login | the same, `reenter` | none | `HallOfSuffering`, entry: who comes back is asked for a party |
| nobody goes in again before the time | the same | none | `HallOfSuffering`, the first blow at a twin: locks nobody |
| the second visit has a full hall of its own | the same | 20 s | `HallOfSuffering`, entry: the first room only in the first run |
| Heart: the tumor at the entrance offers the leader the way | `GraciaScenes`, `AttacksOnTheHeartOfInfinity` | none | `DestroyedTumors`, `examine_tumor` at 32536: the page of a member |
| the other party goes by the word of its own leader | the same | none | `HeartInfinityAttack`, `warpechmus`: asks for the leader of the channel |
| Mounted Troops: both stand in one hall, which is full of monsters | `GraciaScenes`, `BattleOfTheMountedTroops` | 1 s | `MountedTroop`, entry: nobody appears in the first hall |
| the floor of Ranku: his death closes it until its day, and the cubic leads out | `ReflectionScenes`, `FloorOfRanku` | 10 s | `BossFloors`, the death of the boss: the run is not ended |

## 9. Points that need no move any more

Tests that came after the points were listed hold them. They are proved with the held points (§10): the fortress in 9.15, Zaken in 9.16, the Secret Area in 8.11, the load in 8.6, the bag of the client with the other items in 8.5.

| Point | Test |
| --- | --- |
| the client knows the bag the server has | `InventoryEventsTest` `tellClient_shouldLeaveTheClientWithWhatTheInventoryHolds_whateverHappened` |
| the merchant of a fortress takes the fee with the registration | `FortressSiegeManagerTest` `register_shouldTellWhyTheSiegeRefusesTheClan`, `FortSiegeTest` `addAttacker_shouldKeepTheFee_whenTheRegistrationIsSaved` |
| its "cancel" ends the registration and the hour | `FortressSiegeManagerTest` `cancel_shouldTakeTheClanOffTheList`, `FortSiegeTest` `removeAttacker_shouldBringTheMerchantBack_whenTheLastClanWithdraws` |
| the Secret Area: in, Lelrikia, and out | `SecretAreaTest` `ginby_shouldLeadIntoARunOfThePlayersOwn`, `lelrikia_shouldSendBackToTheFortress_andThePlayerMayReturn` |
| Zaken: refused without a party, and by the word of a member | `CavernOfThePirateCaptainTest` `raid_shouldBeRefused_withoutAPartyOrItsLeader` |
| refused with eight | the same, `raid_shouldEnter_onlyInTheRightNumber` |
| all go in with their leader, who comes back goes alone | the same, `eachMember_shouldArriveAtAnEntranceOfTheirOwn_alsoOnTheWayBack` |
| 36 candles | the same, `candles_shouldStandWhereTheyStoodBefore` |
| Zaken is hidden, and comes with the fourth blue candle | the same, `link_shouldLeadToItsOwnZaken_hiddenAndIdle`, `zaken_shouldShowHimselfWithThreeGuards_afterTheFourthBlueCandle` |
| nobody goes in before the time | the same, `run_shouldBeTakenByTheDeath_andCloseAfterTheKill`; `ReflectionEntryTest` `group_shouldStayOutside_untilTheResetOfAMember` |
| exactly all one can carry lets one walk, one piece more does not | `LoadPenaltyTest` `refresh_shouldAskForTheLoad_alsoWithinOneStep` |
| the second visit has a cave of its own | `ReflectionEntryTest` `enter_shouldOpenTheWantedRun_whenEverybodyHasLeftTheOneOfBefore`, with the hidden Zaken above |

## 10. Held points

A test that was read is not yet a test that turns red. So each point that a test holds already is proved before its live scene goes: 336 points, 104 of them in group 9, 224 in group 8 and 8 in task 7.5.

- One task for each area below. Its agent chooses the faults, one for each point, in the production code the point is about.
- A point with several tests needs one that turns red for it. A test that stands in two areas is played in each, for the point of that area.
- The report has a line for each point: the fault with file and method, the test, and what it said.
- A test that stays green gets the assertion it lacks, in the same task, and is played again. That is the only thing such a task commits; a task whose tests all turned red commits nothing. A point that no
  test can be made to hold is reported, and its live scene stays.

**Many faults in one build.** A build costs more than a fault, so faults go in together. Then one can hide another: it ends the test before the second one is reached, or turns red what the second one was to
turn red.

- In one build no two faults stand in the same class or on the way of the same test. A fault that breaks the start of the server, the load of the datapack or the setup of other tests gets a build of its own.
- Before the build the agent writes down which test each fault has to turn red, and with which words. A red counts for a fault only when it is that test with those words.
- A test that is red for something else, a test that is red without a fault of its own, and a test that stays green are played again with the one fault alone. Only then is an assertion missing.
- The faults are a patch that lies outside the repository. It is taken back in one step. At the end `git diff` against the commit the task began on names no file below `src/main`, and the light tests of the
  area are green again. The report shows both.

> 🤖 Machine decision, 2026-12-26: a missing assertion is added in the task that finds it, instead of a task of its own: the fault that shows it is in the code at that moment. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the halls of Gracia are proved with group 7, instead of with the other areas: their scripts are rewritten first. Not validated by a human.

### 10.1 What waits for nothing: group 9, a batch of its own beside group 1

Every live scene behind these points has only held points, or its other points are covered (§9) or gone. So they need no other batch, and their live scenes go first.

> 🤖 Machine decision, 2026-12-26: the elpy of the Tower of Naia is proved before its script is rewritten, instead of afterwards: `nx-l2-384-tower-of-naia` breaks the new script on purpose itself. When that change is
> on main first, the case of the spores stands in `CoreNaiaTest`. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: that a sold thing comes back for the same price is proved by `ShopDealTest` alone, instead of by the scene `soldThing_shouldComeBackAsItWas_forThePriceItBrought` as well: the light test
> holds the point. Not validated by a human.

#### Friends, stored for both (task 9.1): 8 points

| Test | What holds the points |
| --- | --- |
| `FriendCommandsTest` | `hiddenGameMaster_shouldEnterAndLeaveUnnoticed_andShowUpWhenVisible`, `invitation_shouldMakeFriendsOfBoth_whenItIsAccepted`, `invitation_shouldMakeNoFriends_andRest_whenItIsDeclined`, `sayToFriend_shouldReachAFriendOnly_ofWhoMayTalk`, `showFriends_shouldAskTheDatabaseOnce_forAllWhoAreNotInTheWorld` |
| `CharacterLoopJdbcTest` | `friendship_shouldBeginForBoth_rightAfterItHasEnded`, `friendship_shouldEndForBoth_whenTheFriendIsNotInTheWorld`, `logout_shouldLeaveTheCharacterOffline_thoughTheDatabaseDidNotAnswer` |

#### Who is blocked (task 9.2): 4 points

| Test | What holds the points |
| --- | --- |
| `UseBlockListHandlerTest` | `block_shouldTellBoth`, `refusal_shouldBlockEverybody_untilItIsTakenBack`, `unblock_shouldTakeThePlayerOffTheList_once` |
| `PlayerRequestsTest` | `blockedPlayer_shouldBeTurnedAway_andKeepNobodyBusy`, `whoWasDeclined_shouldNotAskTheSamePlayerAgainAtOnce` |
| `WhispersTest` | `say_shouldDeliverToNobody_whenTheReceiverCannotBeReached` |
| `WorldMailParticipantsTest` | `refusesMailFrom_shouldAskTheBlockListOfTheReceiverInTheWorld` |
| `SendMailHandlerTest` | `handle_shouldRefuseBeforeReserving_whenTheReceiverInTheWorldRefusesTheSender` |

#### Questions and their answers, and the row of the player (task 9.3): 3 points

| Test | What holds the points |
| --- | --- |
| `QuestionsTest` | `answer_shouldDoNothing_whenThatWasNotAsked`, `ask_shouldTakeThePlaceOfTheEarlierOne_andTakeNoAnswerForIt` |
| `ResurrectionsTest` | `offer_shouldRaiseThePlayer_onlyAfterAYes` |
| `OfflineTest` | `answer_shouldLeaveTheStoreBehind_onlyWhenThePlayerStillMay` |
| `PlayerLoadTest` | `characterRow_shouldTellWhetherThePlayerIsInTheGame`, `offlineTradeRows_shouldCarryTheSellStore_withTheItemsHeldOnly`, `relationRows_shouldCarryTheFriendsAndTheBlockedOfMemory_withoutAWrite` |

#### The rows of items: by mail, and on the ground (task 9.4): 4 points

| Test | What holds the points |
| --- | --- |
| `SendMailFlowTest` | `handle_shouldMoveItemsAndTakeTheFee_whenTheMailIsSent` |
| `MailExpiryTest` | `poll_shouldMoveTheAttachmentsToTheSendersWarehouse_whenTheMailIsDue` |
| `WriteBehindTest` | `hold_shouldSaveWhatIsUnsavedInOneTransaction_beforeItAnswers` |
| `CharacterAggregateWriteTest` | `send_shouldKeepBothEndsOfAnUnsavedMove_inEveryStateACrashCanLeave` |
| `ItemsOnTheGroundJdbcTest` | `put_shouldComeBackWhereItLay_whenTheServerDiesAfterTheSaveOfTheDropper`, `put_shouldComeBack_alsoWhenSavingIsOff`, `take_shouldMoveTheRow_whenTheItemCameBackWithARestart` |

#### Enchanting, and a cursed weapon (task 9.5): 4 points

| Test | What holds the points |
| --- | --- |
| `EnchantsTest` | `enchant_shouldGoOnInAWindowThatStays`, `enchant_shouldRaiseTheLevelByOne_forOneScroll`, `windows_shouldNotHoldAPlayerWhoLeaves` |
| `EnchantDecodersTest` | `enchant_shouldReadTheItem_andKnowThatTheWindowStays`, the rows of 267 |
| `CursedWeaponFallJdbcTest` | `dropIt_shouldTakeTheWeaponAndItsCurseInOneSave` |

#### Private stores (task 9.6): 9 points

| Test | What holds the points |
| --- | --- |
| `StoreDealTest` | `purchase_shouldCloseTheStore_whenNothingIsLeft`, `purchase_shouldMoveNothing_untilTheCustomerHasSeenTheNewList`, `purchase_shouldMoveNothing_whenSomebodyWasFaster`, `purchase_shouldMoveTheItemsAndThePrice_andKeepTheRestOnSale`, `purchase_shouldTakeAPackageOnlyAsAWhole`, `sale_shouldMoveNothing_whenTheOwnerCannotPayAllOfIt`, `sale_shouldMoveTheItemsAndThePrice` |
| `OpenStoreTest` | `store_shouldStayClosedAndKeepTheOldList`, `store_shouldStayClosed_whereNoneIsAllowed` |
| `SellBuffsManagerTest` | `canStartSellBuffs_shouldRefuse_tooCloseToANeighbour` |

#### The seat of an owner of a store (task 9.7): 6 points

| Test | What holds the points |
| --- | --- |
| `StoreOwnerSeatTest` | `owner_shouldLookSeated_whenTheyFillTheNextListFromTheirSeat`, `owner_shouldLookStanding_asSoonAsTheyBeginToStandUp`, `owner_shouldSitAgain_whenTheNextStoreOpensWhileTheyStandUp`, `owner_shouldSit_whenTheyAskToStandWithTheNextStoreAlreadyOpen`, `owner_shouldStand_whenEverythingIsSold`, `owner_shouldStand_whenTheStoreClosesWhileTheySitDown`, `owner_shouldStand_whenTheyComeBackToLife_andHaveDiedWhileTheySatDown`, `player_shouldKeepTheSeat_whenTheyChangeTheirMindTwice` |
| `EquipChecksTest` | `admits_shouldRefuseToChangeTheWeapon` |

#### Shops (task 9.8): 6 points

| Test | What holds the points |
| --- | --- |
| `ShopDealTest` | `buy_shouldChargeThePriceAndPayTheCastleTax_inOneMove`, `buy_shouldSell_onlyFromTheListThatWasShown`, `buy_shouldTakeNothing_whenTheBagIsFull`, `buy_shouldTakeNothing_whenThePlayerIsTooPoor`, `refund_shouldGiveBackTheItemThatWasSold_forItsPrice`, `sell_shouldPayThePriceAndTakeTheItem`, `sell_shouldSellNothing_whenThePriceOfAllWouldPassTheAdenaLimit` |
| `DialogActionHandlersTest` | `openShop_shouldShowTheListOfTheMerchant` |

#### Exchange by a list, and the lottery (task 9.9): 4 points

| Test | What holds the points |
| --- | --- |
| `MultisellDealTest` | `exchange_shouldTakeNothing_whenOneOfTwoIsMissing`, `exchange_shouldTakeThePriceAndPayTheCastleTax_inOneMove`, `theRightToTheListOfAResidence_shouldBeAskedAtEachDeal` |
| `ResidenceMultisellsTest` | the whole class |
| `LotoTest` | `ticket_shouldCarryTheDrawAndTheMarkedNumbers`, `ticket_shouldNotBeSold` |

#### Exchanges between players (task 9.10): 6 points

| Test | What holds the points |
| --- | --- |
| `ExchangeRefusalsTest` | `of_shouldSayWhatHindersThePlayerOrThePartner` |
| `ExchangesTest` | `cancel_shouldEndItAtOnce_alsoAfterTheConfirmationOfThePartner`, `confirm_shouldMoveNothing_whenOneHasNoRoom`, `confirm_shouldSwapWhatBothOffer`, `exchange_shouldEnd_whenTheyWalkApart` |
| `ExchangeRequestTest` | `answer_shouldOpenNothing_whenTheConditionsOfTheRequestNoLongerHold`, `answer_shouldTellTheOneWhoAsked_whenDenied` |

#### Warehouses (task 9.11): 8 points

| Test | What holds the points |
| --- | --- |
| `WarehouseTest` | `deposit_shouldBeRefused_afterTheDismissal`, `deposit_shouldMoveNothing_whenTheWarehouseIsFull`, `deposit_shouldMoveTheItemsAndTakeTheFee`, `show_shouldEndAnOpenExchange`, `withdraw_shouldBeRefused_toAMemberWhoIsNotTheLeader`, `withdraw_shouldMoveNothing_whenAllOfItIsTooHeavy`, `withdraw_shouldMoveNothing_whenThePlayerWouldHoldTooMuchAdena`, `withdraw_shouldMoveTheAmount`, `withdraw_shouldTellAndMoveNothing_whenTheWarehouseHoldsLessThanTheWindowShows` |

#### Casts, scrolls and trainers (task 9.12): 5 points

| Test | What holds the points |
| --- | --- |
| `CastsTest` | `finish_shouldBeginItOnceInTheNextPass`, `start_shouldTakeAndShowNothing_whenTheCasterMayNot`, `start_shouldWorkAtOnce_whileAScrollIsCast` |
| `ItemSkillsTemplateTest` | `onItemUse_shouldQueueOnlyWhatPaysWhenItRuns` |
| `LearnSkillHandlerTest` | `handle_shouldTakeNothingAndAnswer_whenTheSkillIsNotOfferedNow`, `handle_shouldTakeThePriceAndTeach_inOneMove` |
| `SkillLearningTest` | `offered_shouldBeOnlyWhatATrainerOffersNow` |

#### Casts as others see them, and effects taken off (task 9.13): 5 points

| Test | What holds the points |
| --- | --- |
| `CombatScenes` | `fight_shouldSendWhatIsRecorded`, `groundSkill_shouldLandWhereItWasStarted_whenAnotherPointIsSentMeanwhile`, `transformation_shouldTakeItsSkillsBack_andLeaveTheirShortcuts` |
| `DispelAbnormalHandlerTest` | `handle_shouldLeaveOthersAlone`, `handle_shouldTakeABuffOff` |
| `SkillDecodersTest` | `useOnTheGround_shouldReadThePointFirst` |
| `ShortcutAndSkillMappersTest` | the row `CastStarted` |
| `P557AdapterTest` | the rows `CExMagicSkillUseGround` and `CExDispel` |
| `GameClientAdapterTest` | `emit_shouldSerializeOncePerProtocol_andReachEveryViewer` |

#### A hall that clans fight for by flags (task 9.14): 5 points

| Test | What holds the points |
| --- | --- |
| `FlagWarTest` | `war_shouldBeginWithTheOwner_whenThereIsOneChallenger`, `war_shouldGiveAHallWithoutAnOwner_toTheLastClanLeft` |
| `SiegeScenes` | `clan_shouldBeatTheOther_andThenTheOwner` |

#### The registration for a fortress (task 9.15): 6 points

| Test | What holds the points |
| --- | --- |
| `FortSiegeTest` | `addAttacker_shouldGiveAWholeHour_whenTheClanBeforeHasWithdrawnInItsOwn`, `addAttacker_shouldKeepTheFee_whenTheRegistrationIsSaved`, `addAttacker_shouldSaveTheFeeWithTheRegistrationAndTheDate`, `checkAutoTask_shouldGiveTheClansANewHour_whenTheServerWasDownAtTheOldOne`, `clearSiegeClan_shouldCallOffTheSiegeItsOwnerIsAloneToAttack`, `removeAttacker_shouldBringTheMerchantBack_whenTheLastClanWithdraws` |
| `FortressSiegeManagerTest` | `cancel_shouldTakeTheClanOffTheList`, `register_shouldTellWhyTheSiegeRefusesTheClan` |

#### The cavern of Zaken (task 9.16): 11 points

| Test | What holds the points |
| --- | --- |
| `CavernOfThePirateCaptainTest` | `candles_shouldStandWhereTheyStoodBefore`, `eachMember_shouldArriveAtAnEntranceOfTheirOwn_alsoOnTheWayBack`, `link_shouldLeadToItsOwnZaken_hiddenAndIdle`, `raid_shouldBeRefused_withoutAPartyOrItsLeader`, `raid_shouldEnter_onlyInTheRightNumber`, `run_shouldBeTakenByTheDeath_andCloseAfterTheKill`, `zaken_shouldShowHimselfWithThreeGuards_afterTheFourthBlueCandle` |
| `ReflectionEntryTest` | `enter_shouldOpenTheWantedRun_whenEverybodyHasLeftTheOneOfBefore`, `group_shouldStayOutside_untilTheResetOfAMember` |
| `ReentriesTest` | `lockAll_shouldLockForWhoHasLeftTheGameToo_andTellWhoIsThere` |
| `RaidScenes` | `bossOfARun_shouldLockItForWhoHasLeft_withItsDeath` |
| `PlayerScenes` | `entry_shouldBringThePlayerBack_onlyIntoAnInstanceThatLives` |

#### Minions that come back, and the elpy of the Tower of Naia (task 9.17): 4 points

| Test | What holds the points |
| --- | --- |
| `WorldScenes` | `minion_shouldComeBackOnce_afterItsTime`, `minion_shouldNotComeBack_toADeadLeader` |
| `ReflectionScenes` | `hero_shouldCallEpidos_andFindTheElpyAgainAnotherDay` |
| `TowerOfNaiaTest` | `epidos_shouldComeAloneAlsoWhenASporeWasBornInTheSamePass` |

#### The gift of the newbie guide (task 9.18): 4 points

| Test | What holds the points |
| --- | --- |
| `NewbieGuideTest` | `firstTalk_shouldGiveShotsAndScrollsOnce` |
| `QuestLogTest` | `abandon_shouldKeepTheTutorial` |
| `CharacterScriptValueTableTest` | `values_shouldComeBackAsTheyWereSaved_eachUnderItsScript` |

#### A connection that is cut in a fight (task 9.19): 2 points

| Test | What holds the points |
| --- | --- |
| `DisconnectionTest` | `dropWith_shouldLeaveAFighterInTheWorld_untilTheTimeOfALostConnection`, `onDisconnection_shouldHoldUpNobodyElse_whenTheTimeOfAWholeCrowdEnds`, `onDisconnection_shouldSaveThePlayerAfterTheCombatDelay_whenTheQuestionWhetherItMayLeaveFails` |

### 10.2 The other areas

#### Clans (task 8.1): 16 points

| Test | What holds the points |
| --- | --- |
| `ChangeTitleHandlerTest` | `member_shouldGetTheTitle`, `title_shouldBeRefused` |
| `ClanMembershipCommandsTest` | `expel_shouldKeepTheMember`, `leave_shouldKeepTheLeader`, `newMember_shouldGetTheSkillsOfTheCastle_butNotDuringAnOlympiadGame` |
| `ClanRankCommandsTest` | `exchange_shouldBeOneOutsideTheAcademy_withTheRight`, `link_shouldEnd_onlyBetweenTheTwoItJoins`, `manageRank_shouldSetTheRights_onlyForTheLeader`, `setMemberRank_shouldKeepTheOwnRank_whenTheNewOneHasARightTheMemberLacks`, `setMemberRank_shouldKeepTheRank_whenThereIsNoSuchOne`, `setMemberRank_shouldStayWithinTheOwnRights`, `sponsor_shouldLookAfterSomebodyOfTheAcademy` |
| `ClanRulesTest` | `mayInvite_shouldSayWhyNot` |
| `ClanSubunitManagementTest` | `found_shouldGiveOneAcademy_whichNobodyLeadsAndCostsNothing`, `found_shouldGiveTheClanASubunitWithItsCaptain_forReputation` |
| `CrestTableTest` | `createCrest_shouldHandOverTheCrest_onceItIsStoredOffTheLoop` |
| `CrestUploadsTest` | `clan_shouldRest_afterANewCrest`, `crest_shouldBeSet_onceItIsStored`, `crest_shouldNotBeStored_withoutTheRight`, `emptyUpload_shouldTakeTheCrestAway`, `picture_shouldBeRefused_withTheSizeItShouldHave` |
| `ClanFoundingJdbcTest` | `clan_shouldBeStoredWithItsFounder_orNotAtAll` |
| `ClanMemberPairsJdbcTest` | `exchange_shouldBeStoredForBothOrNeither`, `sponsorWhoLeavesAfterTheLink_shouldLeaveNoLink` |
| `Q00510_AClansPrestigeTest` | `claws_shouldBePaidTogether_withABonusFromTen` |
| `RaidHuntCourseTest` | `trophy_shouldRaiseTheReputationOnce_andTheHuntGoesOn` |

#### Parties, requests and duels (task 8.2): 23 points

| Test | What holds the points |
| --- | --- |
| `PartyInvitationTest` | `answer_shouldComeTooLate`, `answer_shouldComeTooLate_whenTheInviterLeadsNoMore`, `invitation_shouldFreeBoth_andBeginNoParty`, `invitation_shouldNotReachThePlayer`, `onlyTheLeader_shouldInvite_dismissAndNameTheNextLeader`, `secondAnswer_shouldComeTooLate_whenTheLastPlaceIsTaken` |
| `CommandChannelHandlersTest` | `answer_shouldFormTheChannel_andTellEachPartyOnce`, `answer_shouldTakeNoGuide_whenTheOtherSaysNo`, `dismiss_shouldTakeAPartyOut_onlyForTheLeaderOfTheChannel` |
| `PartyLootTest` | the whole class |
| `PlayerRequestsTest` | `ask_shouldOpenNoMoreQuestionsThanTheLimitAdmits_andCountOnlyThose`, `blockedPlayer_shouldBeTurnedAway_andKeepNobodyBusy`, `player_shouldLearnWhoIsBusy`, `request_shouldEnd_whenOneOfThemLeavesTheWorld`, `whoWasDeclined_shouldAskAnotherOne_andBeAskedByTheSamePlayer`, `whoWasDeclined_shouldNotAskTheSamePlayerAgainAtOnce` |
| `PacketLimitTest` | `admits_shouldLetALeaderInviteAWholeParty_thenOneInThreeSeconds` |
| `AnswerDuelChallengeHandlerTest` | `handle_shouldStartNothing_whenTheTwoAreFarFromEachOtherByNow` |
| `DeclinedDuelChallengeTest` | the whole class |
| `CoupleGesturesTest` | `answer_shouldTurnBothAndShowTheGesture`, `ask_shouldKeepNobodyBusy_untilTheWalkingPlayerArrives` |
| `GroupChannelsTest` | `party_shouldReachItsMembers_andRefuseWhoHasNone` |

#### Whispers and the trade channel (task 8.3): 2 points

| Test | What holds the points |
| --- | --- |
| `WhispersTest` | `say_shouldReachTheReceiverAndEchoToTheSpeaker` |
| `OpenChannelsTest` | `trade_shouldFollowItsReach`, `trade_shouldReachTheRegion_inTheInstanceOfTheSpeakerOnly` |

#### Sales of buffs, stores that stay behind and the own warehouse (task 8.4): 8 points

| Test | What holds the points |
| --- | --- |
| `PrivateStoresTest` | `open_shouldEndTheSaleOfBuffs` |
| `StoreDealTest` | `deals_shouldKeepEverything` |
| `SellBuffsManagerTest` | `canStartSellBuffs_shouldRefuse_outsideAPeaceZone` |
| `SellBuffLinkTest` | `buySkill_shouldTakeThePaymentAndPayTheSeller`, `start_shouldOpenTheSale_onlyWhereTheSellerMayHaveAStore` |
| `WarehouseTest` | `deposit_shouldMoveTheItemsAndTakeTheFee`, `withdraw_shouldMoveTheAmount` |
| `OfflineTraderTableTest` | `enteredOfflineMode_shouldAskTheSettingThatKeepsTheStore`, `restoreOfflineTraders_shouldLeaveOutABannedOne` |

#### The bag and the ground (task 8.5): 9 points

| Test | What holds the points |
| --- | --- |
| `CrystallizeItemHandlerTest` | `handle_shouldRefuseACountTheClientNeverSends` |
| `DestroyItemHandlerTest` | `handle_shouldDestroyNoMoreThanThereIs`, `handle_shouldRefuseACountTheClientNeverSends` |
| `DropItemHandlerTest` | `handle_shouldDropTheItemWhereThePlayerPutsIt`, `handle_shouldKeepTheItemAndSayWhy_whenNoMoreMayLieThere`, `handle_shouldRefuseACountTheClientNeverSends` |
| `InventoryEventsTest` | `tellClient_shouldLeaveTheClientWithWhatTheInventoryHolds_whateverHappened` |
| `ItemsTest` | `exchangeForOneOf_shouldBeRefusedAlike_whateverWouldBeDrawn`, `exchangeForOneOf_shouldTakeThePrice_whenNothingIsDrawn` |
| `DeathDropsTest` | `takeFrom_shouldCostAsManyItemsAsTheRulesSay` |
| `GroundItemsTest` | `putAtTheFeet_shouldLetItFallForAWhile_whenNoMoreMayBeLaidDownThere`, `refusalOf_shouldLetACharacterLeaveSoMany_whereverTheyLie_untilOneIsTaken`, `refusalOf_shouldLetSoManyLieInAPlace_whoeverLaidThemDown` |
| `ItemsOnTheGroundJdbcTest` | `items_shouldNeitherBeLostNorDoubled_wheneverTheServerDies`, `put_shouldDivideTheStack_whenPartOfItIsDropped`, `take_shouldGrowTheStackAndDeleteTheRow_whenThePickerCarriesTheSame` |

#### Classes, effects and the load (task 8.6): 7 points

| Test | What holds the points |
| --- | --- |
| `BuffInfoTest` | `onTimer_shouldEndTheBuffExactlyAtItsEnd_afterTheTickDueThen` |
| `SkillsAtALostLevelTest` | `lower_shouldJudgeAnEnchantedSkill_asItsLastStep` |
| `SubclassDialogTest` | `add_shouldTellWhatCameOfIt`, `change_shouldLeadBackToTheBaseClass`, `replace_shouldPutTheNewClassInThePlaceOfTheOld` |
| `SubclassCertificationTest` | `lvl65Emergent_shouldGiveABookAndNoteIt_onceToASubclassAndNeverToTheMainClass` |
| `P557AdapterTest` | `lookup_shouldTellAnOrderToASummonAndAButtonOfAnAirshipFromAnAction` |
| `CharacterPartsTest` | `changes_shouldInsertTheRowOfMemory_andDeleteTheRowGone` |
| `LoadPenaltyTest` | `refresh_shouldAskForTheLoad_alsoWithinOneStep` |

#### Fights, flags and deaths (task 8.7): 32 points

| Test | What holds the points |
| --- | --- |
| `CombatScenes` | `arrows_shouldComeIntoTheHand_andLeaveItEmptyAfterTheLast`, `changeOfClass_shouldTakeTheSkillsOfTheClass_andNothingElse`, `door_shouldTakeWhatIsRecorded`, `fight_shouldSendWhatIsRecorded`, `penalty_shouldBeTheDistanceToTheGrade_apartForWeaponAndArmour`, `selfSacrifice_shouldReachThePartyWithoutItsCaster_andNobodyElse`, `shots_shouldBeUsedUp_andSwitchThemselvesOff_whenTooFewAreLeft`, `teleport_shouldTakeThePassengerAlongOnlyWithTheShip`, `voyage_shouldSendWhatIsRecorded` |
| `PlayerScenes` | `blow_shouldFlagWhoDealsIt`, `doDie_shouldCostTheClanReputation_whenItIsAtWarWithThatOfTheKiller`, `entry_shouldBringThePlayerBack_onlyIntoAnInstanceThatLives`, `kill_shouldCountAsAFightOrAsAMurder`, `monster_shouldGoForTheCharacterThatIsInTheGame_andCountWhatItsPoisonStillDoes`, `onTeleported_shouldShowTheWindowOfTheDeathAgain_whenThePlayerIsStillDead`, `penalty_shouldFollowTheLoad_upAndDown`, `secondBlow_shouldSetTheTimeAnew` |
| `AttacksTest` | `start_shouldFlagWhoAttacksAPlayer_outsideAPvpZone` |
| `DamageTest` | `strike_shouldTakeHalf_offAnAdvancedHeadquarters` |
| `RestartPointsTest` | `arrive_shouldOfferTheWayBackAgain_whenTheServerHasMovedTheDead`, `choose_shouldBringAnAttackerToItsFlagOnlyAfterTheDelayOfTheSiege`, `choose_shouldBringThePlayerToTown`, `choose_shouldDoNothing_whenThePlayerIsOnItsWayAlready`, `choose_shouldLeaveThePlayerThere_whenThePointWasNotOffered`, `choose_shouldLetThePlayerChooseAgain_whenTheFlagIsGone`, `offer_shouldHoldNoCastle_whenTheClanHasNone`, `offer_shouldHoldTheFlag_whenTheClanAttacksTheCastleWithOne` |
| `KillsTest` | `count_shouldBringTheKarmaOfAPet_whenAPetOfSomebodyWithoutAFlagIsKilled` |
| `PvpFlagWatchTest` | `run_shouldEndEveryFlagWhoseTimeIsOver`, `run_shouldLetAFlagBlinkBeforeItEnds` |
| `AttackableDeathTest` | `calculateRewards_shouldCountWhatWasDealtBefore` |
| `TargetsTest` | `show_shouldShowTheTargetToThePlayer_andTellTheViewers` |

#### Monsters and raid bosses (task 8.8): 19 points

| Test | What holds the points |
| --- | --- |
| `MonsterFightTest` | `thinkAttack_shouldGiveTheOrdersOfToday` |
| `PlayerAITest` | `notifyActionArrived_shouldStrikeFromAfar_onlyATargetThatRuns` |
| `MonsterPathTest` | `moveToPawn_shouldSpreadTheSearchesOfAPack_andGiveEachOneItsWay` |
| `NpcStatTest` | `getPhysicalAttackRange_shouldBeThatOfTheTemplate_alsoWithAWeapon` |
| `BossZoneTest` | `isPlayerAllowed_shouldOustAndAnswerFalse_whenThePlayerWasRemoved`, `wayOutAtEntry_shouldStayTheSame_whenWhoComesBackInTimeHasEntered` |
| `GrandBossesAggregateWriteTest` | `recordDeath_shouldBeStoredWithoutWaitingForTheWindow` |
| `MonsterLootTest` | the whole class |
| `RaidScenes` | `everyGrandBoss_shouldBeStoredAsDeadWithTheTimeOfItsReturn_whenAnNpcKilledIt`, `everyMemberOfTheParty_shouldGetTheWholeNumber`, `raid_shouldFindHimAsleepAgain_whetherItLeavesHimOrSlaysHim` |

#### Sieges (task 8.9): 18 points

| Test | What holds the points |
| --- | --- |
| `SiegeGuardFightTest` | `thinkAttack_shouldSpareWhoDefends`, the rows of `scenes()` with a healer, out of reach and up to 1,800 from the spawn |
| `DefenderSparesTest` | the whole class |
| `CastleTest` | `updateClansReputation_shouldCompareTheOwnersBeforeAndAfterTheSiege` |
| `FortSiegeTest` | `siege_shouldBeginAndEnd`, `startSiege_shouldLeaveAnAttackerWhereItIs_whenItFightsInAnotherSiege` |
| `SiegeCourseTest` | `endSiege_shouldLeaveNothingOfTheSiege_whenTheOwnerIsInTheZone`, `siege_shouldGoOnUntilItsUsualEnd`, `startSiege_shouldBeginAgain_afterASiegeHasEnded`, `startSiege_shouldBegin_whenTheOwnerIsInTheZone` |
| `ClanHallSiegeTest` | `battle_shouldBeThere_onlyWhileTheSiegeGoesOn`, `startSiege_shouldTellTheZone_afterTheAttackersHaveTheirSide` |
| `GatesTest` | the class `Destroyed` |
| `InTurnsTest` | the whole class |
| `EntryPlaceTest` | `settle_shouldPutAnAttackerIntoTheTown_whileTheSiegeRuns` |
| `SiegeScenes` | `attacker_shouldSetUpItsHeadquarters_andGetUpThere`, `clan_shouldWin_withMoreDamageThanTheOneThatKills`, `siege_shouldGoOnAfterARestart_untilItsUsualEnd`, `siege_shouldGoOn_withItsRuinsAndTheHeadquarters` |

#### Quests and the scripts of NPCs (task 8.10): 16 points

| Test | What holds the points |
| --- | --- |
| `QuestKillTest` | `byRandomMember_shouldCreditOneOfThoseAtTheStep` |
| `QuestLogTest` | `abandon_shouldForgetTheQuest_andTellTheLog`, `show_shouldTellTheStartedQuests_withTheirSteps` |
| `QuestWindowTest` | `list_shouldOfferOldAndNewQuestsByNumber`, `talk_shouldTakeTheOldRoute_whenNoNewScriptOwnsTheName` |
| `PriestOfBlessingTest` | `hourglass_shouldBeDrawn_onlyWhenAnyOfItsKindCouldBeGiven` |
| `LoveYourGatekeeperTest` | `stick_shouldBeSoldOnce_whenThePlayerClicksTwiceBeforeTheAnswer`, `stick_shouldNotBeSold_toAnotherCharacterOfTheAccountOnTheSameDay` |
| `Q00003_WillTheSealBeBrokenTest` | `kill_shouldGiveItsItemOnce`, `talk_shouldRewardAndFinish_whenAllIsCollected` |
| `Q00367_ElectrifyingRechargeTest` | `catherok_shouldStingOnceInItsLife_andNotForAStranger`, `sting_shouldBreakTheLamp_andLorainGivesANewOne`, `sting_shouldMakeTheLampBrighter` |
| `CharacterScriptValueTableTest` | `latestOfAccount_shouldBeTheHighestOfItsCharacters_andOfNobodyElse`, `values_shouldComeBackAsTheyWereSaved_eachUnderItsScript` |
| `LanguageWindowTest` | `default_shouldOfferAllFour_byWhatTheyCallThemselves`, `offer_shouldAskAndKeepTheDefault_soThatItIsNotAskedAgain`, `offer_shouldNotAsk_whenThePlayerHasChosen_evenALanguageTheServerNoLongerHas` |
| `FollowLinkHandlerTest` | `handle_shouldRefuse_whenNoOpenWindowOffersTheLink`, `handle_shouldRunTheHandlerOfTheAction_withTheNpcAndTheInput` |
| `PageLinksOfTheDatapackTest` | `theDimensionalMerchant_shouldOfferTheItemsThatWait` |
| `TeleportHolderTest` | `teleport_shouldCostHalf_onTwoEvenings`, `teleport_shouldLeaveThePlayerWhereItIs_whenItCannotPay` |
| `HighFiveApplicationTest` | `everyLinkOfAScript_shouldHaveAHandler` |
| `ScriptScenes` | `clients_shouldKnowWhatOthersAreToThem`, `everyOtherCommand_shouldHaveAReason`, `request_shouldTakeTheFilesOfTheDatapack`; also that an `ERROR` of a script fails its scene (`WarnedInTheScene`) |

#### Instances (task 8.11): 7 points

| Test | What holds the points |
| --- | --- |
| `MithrilMineTest` | `kegor_shouldBeSafe_whenAllRaidersAreDead`, `potion_shouldBringTheRaiders_andTheBlessings` |
| `InstancePlacesTest` | `toSave_shouldBeTheExit_whileThePlayerIsInside` |
| `ReflectionScenes` | `leaveParty_shouldBeAllowed_onlyToWhoHasLeftTheRift`, `rift_shouldEnd_whenTooFewAreLeftInside` |
| `SecretAreaTest` | `ginby_shouldLeadIntoARunOfThePlayersOwn`, `lelrikia_shouldSendBackToTheFortress_andThePlayerMayReturn` |

#### Movement, views and vehicles (task 8.12): 14 points

| Test | What holds the points |
| --- | --- |
| `PlayerWalkTest` | `updatePosition_shouldRiseAlongTheBed_whereItIsSteeperThanTheWay` |
| `MoveToHandlerTest` | `handle_shouldRefuseAnOverloadedPlayerWithTheMessageAndTheCancel` |
| `ReportPositionHandlerTest` | `handle_shouldNeverMoveThePlayerToTheReportedPlace_whenTheServerLeadsIt`, `handle_shouldOnlyCorrectTheClient_whenTheHeightIsImpossible` |
| `ReportedPlacesTest` | `follow_shouldLeaveThePlayer_whenItCannotHaveWalkedThatFar` |
| `ClientViewTest` | `decayMe_shouldDespawnTheObjectOnce` |
| `CrowdViewsTest` | `allWhoLeaveInOnePass_shouldBeGone_howeverManyTheyAre`, `newcomer_shouldBeShownThingsInTurns_afterTheCharacters_andTheNearestFirst` |
| `MovementBroadcastTest` | `moveToLocation_shouldReachTheViewersInTheSamePass_whenItIsTheFirst` |
| `GameClientAdapterTest` | `emit_shouldSerializeOncePerProtocol_andReachEveryViewer` |
| `OutboundBufferTest` | `append_shouldOnlyReadTheFrame` |
| `OutboundQueueTest` | `send_shouldCountASharedFrameOnce_andKeepTheOrderOfEachConnection` |
| `AirShipManagerTest` | `isFree_shouldBeTrue_onceTheAirshipIsPutAwayOnItsWay` |
| `ClanAirshipsTest`, `AirShipManagerTest` | all of the first; `paySummon_shouldTakeThePriceOnce_untilTheAirshipIsPutAway` |
| `BoatPeaceTest` | `boat_shouldKeepNoPeaceAshore_howeverOftenTheClientSaysThatItBoards` |
| `BookmarksTest` | `save_shouldTakeOneFlag_whenTheServerAsksForIt`, `teleport_shouldTakeAScroll_andThePlayerToThePlace` |
| `CharacterTeleportBookmarkRepositoryTest` | `findAllByCharacterId_shouldReadEveryColumn_inBookmarkOrder` |

#### Entry, exit and saving (task 8.13): 10 points

| Test | What holds the points |
| --- | --- |
| `PlayerLoadTest` | `decay_shouldGiveTheItemsToTheMasterOnce_whenItComesRightAfterTheLoad`, `load_shouldBringTheDeathPenaltyBackWithItsSkill`, `load_shouldGiveThePetItemsToTheMaster_whenNoControlItemIsLeft`, `load_shouldKeepThePetItemsForTheNextPet_whenAnotherControlItemIsLeft`, `load_shouldLeaveTheItemsWithThePet`, `modifySubClass_shouldReplaceTheSubclassInTheRows_withoutAWrite`, `offlineTradeRows_shouldCarryTheSellStore_withTheItemsHeldOnly`, `skillSaveRows_shouldStayTheSame_whileTheRestoredEffectRuns` |
| `CharacterServiceTest` | `endActivities_shouldLeaveTheBossZoneAndTheOlympiad` |
| `CharacterLoopJdbcTest` | `friendship_shouldBeginAndEndForBoth_whenBothAreInTheWorld` |
| `CharacterAggregateWriteTest` | `save_shouldWriteTheRowsOfMemory` |
| `CharacterLoaderReadTest` | `read_shouldGiveTheClassRowsOfEveryClass` |
| `DisconnectionTest` | `dropWith_shouldLeaveAFighterInTheWorld_untilTheTimeOfALostConnection`, `throwOut_shouldEndTheConnectionAtOnce_andTakeTheCharacterOutInItsTurn` |
| `SelectCharacterHandlerTest` | `handle_shouldCloseTheOldConnectionAndWait_whenItsCharacterFights` |
| `LogoutHandlerTest` | `handle_shouldLeaveTheCharacterInTheWorld_whenItTradesOffline` |
| `PunishmentTaskTest` | `onlinePlayers_shouldFindAnOfflineTraderByItsAccount` |

#### Alliances and clan wars (task 8.14): 13 points

| Test | What holds the points |
| --- | --- |
| `AllianceCommandsTest` | `acceptedInvitation_shouldBringTheClanIntoTheAllianceWithItsNameAndCrest`, `alliance_shouldBeShownWithItsClans`, `creation_shouldBeRefused`, `creation_shouldNeedAFreeName`, `dissolution_shouldBeStoredForAllClansTogether`, `expulsion_shouldBeRefused`, `expulsion_shouldBeStoredForBothClansTogether`, `leaving_shouldBeForTheLeaderOfAClanThatDoesNotLeadTheAlliance`, `refusedInvitation_shouldBeToldToBoth` |
| `ClanWarCommandsTest` | `declaration_shouldBeRefused`, `declaration_shouldBeRefused_whenItIsDeclaredAlready_orAgainstTheOwnClan`, `declaration_shouldBeSeenByBothClans`, `endOfAWar_shouldBeStoredForBothClansTogether`, `war_shouldEndForBoth_unlessAMemberFights`, `war_shouldGoOn_withoutTheRight_orWhenThereIsNone`, `wars_shouldBeShown_eachWithWhetherBothHaveDeclaredIt` |
| `ClanDeparturesJdbcTest` | `absentMember_shouldBeExpelledFromTheRowsOfBoth`, `alliance_shouldEndForAllItsClansTogether_whenTheLeadingOneIsDissolved`, `dissolvedClan_shouldHaveNoMembersAtOnce_andLoseItsRowLast`, `leavingMember_shouldBeGoneFromTheRowsOfBoth_withoutAPenaltyOfTheClan`, `memberInTheWorld_shouldBeExpelledFromTheRowsOfBoth` |

#### Rooms (task 8.15): 9 points

| Test | What holds the points |
| --- | --- |
| `ChannelRoomsTest` | `enter_shouldTakeWhoIsAlone_andWhoLeadsAPartyWithoutAChannel`, `open_shouldBringTheLeadersOfTheParties_andShowTheWindowToEachOfThem`, `room_shouldCloseWithItsChannel_andLeaveTheRoomsOfThePartiesAlone` |
| `MatchingRoomsTest` | `dissolve_shouldLetEverybodyGo`, `enter_shouldTellTheOthers_andShowTheWholeRoomToWhoCame`, `open_shouldShowTheRoomToItsOwner` |
| `RoomAnnouncementsTest` | `announce_shouldBeRefused_untilTheMinuteOfThePlayerIsOver_alsoForAnotherRoom`, `announce_shouldReachEverybodyOnlineOnce_howeverManyPortionsThereAre` |
| `ChannelRoomHandlersTest` | `handle_shouldChangeTheRoom_onlyForTheLeaderOfTheChannel`, `lists_shouldShowTheRooms_andTheLeadersOfTheChannel`, `openPartyRoom_shouldOpenTheRoomOfTheChannelFirst_thenOneOfTheParty`, `ousted_shouldBeOnlyAGuest` |
| `PartyRoomHandlersTest` | `answer_shouldLeadIntoTheRoom_onlyWhileItsOwnerIsTheOneWhoAsked`, `answer_shouldTellTheOwner_whenItIsNo` |
| `MatchingDecodersTest` | the rows of a party room |
| `MatchingMappersTest` | the rows of a party room |

#### Crafting, auctions and services (task 8.16): 11 points

| Test | What holds the points |
| --- | --- |
| `AugmentationsTest` | `augment_shouldNeedABlacksmithNear_whateverDialogWasOpen`, `augment_shouldPutTheOptionsOnTheItem_forAStoneAndGemstones` |
| `CraftsTest` | `craftFor_shouldMoveThePriceAndTheProduct`, `craft_shouldTakeTheUnequippedMaterialsAndCreate_whenTheyCoverTheRecipe` |
| `WorkshopCustomerHandlersTest` | `order_shouldCraftForThePriceTheCustomerSaw` |
| `ItemAuctionTest` | `cancelBid_shouldRefundTheBid_whenItIsNotTheHighest`, `registerBid_shouldRefuseABid_asHighAsTheHighest` |
| `ItemAuctionAggregateWriteTest` | `cancelBid_shouldRefuseWhoHasWon_andGiveTheOtherBidBack` |
| `ItemAuctionFinishTransactionTest` | `execute_shouldFinishTheAuctionAndPutTheItemInTheOfflineWinnersWarehouse_withItsLedgerRow`, `execute_shouldRefuseAndDeliverNothingMore_whenTheAuctionIsAlreadyFinished` |
| `FreightsTest` | `send_shouldHandOverTheItems_forAFeePerItem`, `showReceivers_shouldNameTheCharactersOfTheAccount` |
| `FreightSendTransactionTest` | `execute_shouldMoveTheItemsIntoTheOfflineFreightAndTakeTheFee_withTheLedgerOfEverySide` |
| `TakePremiumItemHandlerTest` | `handle_shouldKeepTheEntry_whenTheAdenaDoesNotFit`, `handle_shouldOnlySaySo_whenNothingIsLeft` |
| `HennaMerchantTest` | `draw_shouldTakeTheDyesAndTheFee` |
| `HennaServiceTest` | `handle_shouldDrawAndErase_onlyWhenAnNpcOpenedTheService` |
| `NpcServicesTest` | `admits_shouldKeepEachServiceAtItsOwnNpc` |
| `FishFightsTest` | `act_shouldCatchTheFish_whenItHasNoHealthLeft`, `act_shouldHurtTheFish_whenItSuitsTheMood` |

#### The scripts of sieges and of the war of the territories (task 8.17): 6 points

| Test | What holds the points |
| --- | --- |
| `FlagWarTest` | `startSiege_shouldBeCancelled_whenOneOfTwoClansIsDissolvedWhileTheGatesAreOpen` |
| `RainbowSpringsChateauTest` | `startSiege_shouldOpenTheRegistrationAgain_whenOneClanIsAlone` |
| `CastleChamberlainTest` | `link_shouldWait_duringTheSiege`, `link_shouldWait_whileTheCastleIsFoughtOver` |
| `TerritoryWarQuestsTest` | `hunt_shouldBeginAgain_onTheDayAfterItsReward`, `hunt_shouldTellEachKill_andRewardTheLastOfTheNumberDrawn`, `begin_shouldGoThroughTheFightersInTurns_andWhoLeavesHasItsTurnFirst`, the class `AnNpcOfATerritory` |

#### The login server and pets (task 8.18): 4 points

| Test | What holds the points |
| --- | --- |
| `LoginServiceTest` | `settingsChanged_shouldPublishTheWholeEntry` |
| `LoginServerLinkTest` | `publishListing_shouldSendTheProtoStatusForEachListingStatus` |
| `GameServerTableTest` | `canLogin_shouldAdmitByTheListingStatusAndAccessLevel` |
| `GameServerLinkTest` | `publishListing_shouldMapEveryKnownStatus`, `setBannedUntil_shouldEndTheSessions_onceTheBanIsStored` |
| `LoginControllerTest` | `tryCheckinAccount_shouldRefuse_whenTheAccountWasBannedAfterItWasRead` |
| `PetTest` | `endWhenItsBodyIsGone_shouldTakeTheControlItem_andTellTheMaster` |
| `PetInventoryTest` | `restore_shouldTakeThePetItemsTheMasterKeeps_asItemsItHolds` |
| `PetBagHandlersTest` | `handle_shouldMoveTheItem_alsoFromADeadPet` |
| `OrderSummonHandlerTest` | `handle_shouldCarryOutTheSimpleOrders` |

#### The halls of Gracia (task 7.5): 8 points

| Test | What holds the points |
| --- | --- |
| `SufferingCourseTest` | `end_shouldLeaveTheWordToTheLeader`, `end_shouldLockTheRunForAll_beforeAnybodyIsPaid`, `end_shouldRewardOnce_alsoWhoBeginsTheQuestAnew`, `tepios_shouldOfferTheQuest_fromLevel75To82` |
| `AbyssGazeTest` | `gatekeeper_shouldLeadToTheRunOfTheStage` |
| `GraciaScenes` | `channel_shouldSlayEkimus_andItsSecondPartyComeToHimThroughATumor` |
| `MountedTroopTest` | `enter_shouldTakeThePartyIntoOneInstance_andLockItUntilTheNextReset` |
| `Q00693_DefeatingDragonkinRemnantsTest` | `leader_shouldChooseTheBattle_whenEverybodyIsRegistered`, `registration_shouldComeAfterTheRules` |

## Open questions

None.
