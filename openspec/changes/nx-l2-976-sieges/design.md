# Design

Eleven tasks, one for each repair. Each repair sits where the fault is. Each has a test that is red before it. No file is touched by two tasks.

## 1. Sieges and the territory war

### 1.1 The siege skills of a small clan

**Wrong.** Seal of Ruler and Build Headquarters are the siege skills of a clan leader. Three places give them, by three rules:

- the login from level 4 on (`ClanMember.setPlayer`, `> 3`, `ClanMember.java:122`);
- a change of the level from level 5 on (`ClanGrowth.changeLevel`, `> 4`, `ClanGrowth.java:116`);
- a change of the leader from the level for a castle siege on, which is 5 (`ClanLeadership.hasSiegeSkills`, `ClanLeadership.java:164`).

**Who gets there.** A clan reaches level 4 and registers for a fortress, which is open from level 4 (`FortSiegeSettings`, `FortressSiegeManager-04.html`). An
hour later the battle begins, and the leader has no Build Headquarters. Without a headquarters no attacker can be raised (`Raises.refusal`). A new login brings
the skill. The same happens to the new leader of a clan of level 4, and the former one keeps both skills until the next login. The sieges of clan halls are open
from level 4 too.

**Repair.** `SiegeManager` gets the question `hasSiegeSkills(Clan)`: the level of the clan is at least the lowest `minClanLevel` of `GameSettings.SIEGE`,
`FORT_SIEGE` and `CLAN_HALL_SIEGE`. All three places ask it; the private method of `ClanLeadership` goes. In `ClanGrowth.changeLevel` the message about clan
reputation stays with level 5, on its own. `ClanMember` asks whether the player leads the clan first, as most who log in do not.

Each method that asks (`ClanGrowth.changeLevel`, `ClanLeadership.change` and `taken`, `ClanMember.setPlayer`) takes the `SiegeManager` once into a local
variable. `StaticLookupArchitectureTest` in `chronicles/high-five/boot` pins the number of `getInstance()` calls, and it must not rise. So these three classes
have four such calls for the `SiegeManager` instead of six.

> 🤖 Machine decision, 2026-12-26: the lowest level of the three kinds of siege, instead of the level for castles everywhere. The second would
> take the headquarters from every clan of level 4 that fights for a fortress or a hall. Seal of Ruler comes with it as today at the login; its
> condition allows it only to an attacker of the castle. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the question on `SiegeManager`, beside `addSiegeSkills`, instead of a public method of `ClanLeadership`. The
> package of the sieges knows all three settings already. Not validated by a human.

**Test.**

- `SiegeManagerTest`: with the shipped settings level 3 has no siege skills, 4 and 5 have them. With a lower level for one of the three settings that one counts
  (each setting changed with `ChangedSetting` and named in a `@ResourceLock`). These cases build their own manager after the change: it keeps
  `GameSettings.SIEGE` in a field (`SiegeManager.java:104`), and the manager of the test class is built before every test.
- `ClanGrowthTest`: level 3 to 4: `addSiegeSkills` for the leader, and no message about reputation. Red before. Level 4 to 5: both. Down to 3: `removeSiegeSkills`.
- `ClanLeadershipTest`: its two cases about the skills go by `hasSiegeSkills` of the mocked `SiegeManager` in place of `getSiegeClanMinLevel`. A clan of level 4
  moves the skills from the former to the new leader. Red before.
- `ClanMemberTest`: the leader gets the skills when `hasSiegeSkills` says so, and another member never does.

`PlayerLoadTest` mocks `SiegeManager` and must stay green as it is.

### 1.2 The sides of a siege during a territory war (#976)

**Wrong.** `SiegeSides.siegeOf` answers `null` for every siege that is not of a clan hall while a territory war runs (`SiegeSides.java:220-227`), and
`shownSiege` leaves these sieges out. So `of`, `here`, `around` and `shown` go by the territories in a castle or fort that has a siege of its own. An
attacker whose clan is not registered for the war has no side any more. It is attacked by its allies, and nobody can raise it where it lies.

**Who gets there.** A territory war that begins while a castle or fort siege goes on: a game master starts one of them, or the settings make one longer.
`nx-l2-972-bug-repairs-8` §2.3 leaves the gates, the zone and the NPCs of such a residence to its siege; its sides are missing.

**Repair.** The filter goes: `siegeOf` answers the running siege of the residence, and `shownSiege` looks at all that run. `isOfTheTerritoryWar` has no caller left
and goes. The territories judge where no siege of its own runs. The comments that say "a castle or a fort in a territory war" say "without a siege of its own".

> 🤖 Machine decision, 2026-12-26: who takes part in both and stands in neither zone shows the side of the war, as today with a siege of a
> clan hall. In the zone of the siege it shows the side of the siege. Not validated by a human.

**Test.** `SiegeSidesTest`, during a war:

- `of_shouldGoByTheTerritory_atEveryCastleAndFort_duringATerritoryWar` holds the old rule. It becomes: at the fort without a siege the territory counts, at the castle
  with a siege the defender is a defender. Red before.
- The same for a fort with a siege of its own.
- Who is in the war and attacks the castle too: `ATTACKER` in the zone of the castle, `TERRITORY_ATTACKER` outside. Red before.
- Two attackers of the castle who are not in the war: `around` is the siege, and they are allies. Red before.
- After the end of the siege, with the war still on, the territory counts there too.

**Noticed.** The gates of such a castle are still judged by the territories (`Hostility.attacksDoor`).

### 1.3 The end of a fort siege and a war (#976)

**Wrong.** `FortSiege.endSiege` ends the siege at once, sends the crowd away in portions and then calls `finish`, which switches the zone off and takes the siege
out of it (`FortSiege.java:213-217`), whoever has the zone by then.

**Who gets there.**

- A fort siege runs out in the moment the war begins. The registration for forts closes two hours before a war, and the last siege ends an hour of waiting and an hour
  of fighting later: just before the war.
- The server goes down in the middle of a fort siege and comes up when the war should be under way. The war is taken up by the scripts, which load before the
  forts, so it begins first. Then `endMissed` ends the siege that is over, and with it the zone of the war.

For the rest of the war that fort is no battlefield.

**Repair.** `SiegeZone` gets the question `isTakenByAnother(Siegable)`: it has a siege, and not this one. When the answer is yes, `finish` leaves out its three
lines about the zone, and the zone settles the fame of the players inside anew. All else of `finish` stays: the commanders go, the gates are whole and shut, as
the war has left them itself a moment before.

The fame is part of the repair, because today the three lines end it. `Fame.gainEach` starts a timer that runs until `Fame.stopGaining`, and at a siege only
leaving the zone or switching it off calls that (`SiegeZone.java:184`, `SiegeZone.java:259`). The members of the owner stay inside (`banishForeigners`), and the
war passes them over when it takes the zone, as they have the state of a siege already (`SiegeZone.java:239`). Without more, a member who is not in the war would
gain the fame of the fort siege for as long as they stand there, and one who is in the war the amount of the fort siege (31) instead of that of the war (125).

So `SiegeZone` gets a second method. It walks over a copy of the players inside, as `updateZoneStatusForCharactersInside` does, each a piece of `MassWork`. Who is
still in the zone at its turn goes through `SiegeSides.clanChanged(player)`, which stops the gain and begins it again by the side of now. After a siege that was
missed there is no old gain; the gain of the war, a moment old, only begins anew.

> 🤖 Machine decision, 2026-12-26: the war keeps the fort, instead of leaving it alone until the siege has ended in full, as the issue asks. Nothing
> brings a residence into a war that has begun without it, so the fort would stay out of the whole war for the sake of a few passes. And in the
> second case above the siege is not in progress when the war begins, so no question about it would help. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: `isInProgress` stays false from the moment the siege ends, instead of true until `finish` as at a castle. The
> flag of the fort, the death of a commander and the saved rows ask it, and would act on a siege that is over. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: `SiegeSides.clanChanged` is called as it is, instead of a method of its own for this case. It does exactly what is needed, and
> `SiegeSides` belongs to §1.2. Not validated by a human.

**Test.** `FortSiegeEndTest` (new), with a real `SiegeZone`, bound as `FortSiegeTest` binds its bridges, with `@ResourceLock("GameSettings.FAME")` as in
`SiegeSidesTest`:

- the crowd waits (`BusyMassWork`), the siege ends, a war takes the zone (`setSiegeInstance`, `setActive(true)`), the crowd has gone: the zone is active. Red
  before;
- a siege that was missed ends after a war has taken the zone: the zone is active. Red before;
- a member of the owner stands inside from the siege on and is not in the war: after the end they gain nothing more. It is green before, and red when only
  the three lines are left out;
- a member of the owner who is in the war too: after the end they gain the amount of the war. Red before;
- without a war the zone is off, and it has no siege.

For both cases about fame the player keeps the state `ZoneId.SIEGE` it is given, as in `SiegeZoneTest`: the war has to pass it over.

**Noticed.** A castle has the second case too: `Siege.endMissed` runs a second after the load, when the war has begun, and `Siege.finish` switches the zone off
whoever has it (`Siege.java:199-207`, `Siege.java:480-482`; l2nx/nx-l2#986). `isTakenByAnother` will serve that repair as well.

### 1.4 The ward and the servitor (#980)

**Wrong.** `TerritoryWard.canBeHurtBy` lets a servitor strike and judges it by its owner (`TerritoryWard.java:85`). `die` asks `killer instanceof Player`
(`TerritoryWard.java:121`). After the last blow of a servitor the ward stands up again at its place, and nobody is told.

**Repair.** `die` takes the controller of the killer. When that player is alive, is registered for the war and holds no flag, the ward goes to them, as after a blow
of their own. In every other case it stands up again.

> 🤖 Machine decision, 2026-12-26: the servitor strikes for its owner, instead of not striking at all. `canBeHurtBy` asks for the owner on purpose, and
> everywhere else a servitor is judged by its master. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: an owner who is dead gets no ward. A servitor may go on fighting then, and the ward would lie in the hands of
> somebody who cannot walk. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: "C2 now has the Territory Ward" is told only when `activate` has given it, instead of also when a rider was refused and
> the ward stands up again. The message would be wrong. Not validated by a human.

**Test.** `TerritoryWardLastBlowTest` (new). The last blow comes from:

- the servitor of a fighter: `activate` with the owner, and the message with the owner's name. Red before;
- the fighter: the same;
- the servitor of a dead owner: the ward stands up, no message;
- a fighter whom `activate` refuses: no message. Red before.

### 1.5 The envoys and the commanders of a fortress

**Wrong.** `Fort.spawnAll` brings each NPC and switches its respawn on, a minute (`Fort.java:772-779`).

- An envoy leaves after the answer or after an hour (`CastleAmbassador`: "Comes to a fortress that has been taken and offers its new owner a contract. No answer within
  an hour is a refusal."). A minute later it is there again, and so on until the next restart.
- For one kind of envoy the respawn is right. When its castle has no lord, the envoy goes as soon as it has come (`CastleAmbassador.java:98-103`), and tries again
  each minute until the castle has one. It must go on: only an envoy brings a decision (`FortContracts.answer`), and while the fortress is undecided the wardens
  refuse its owners (`FortressWardens.java:66-67`) and the dungeon of the castle its lord (`CastleDungeon.java:186`).
- The next capture brings them once more. `Spawn.doSpawn(false)` does not ask whether the NPC stands, so there are two of each.
- The NPC commanders come with the start of the server, and once more when a siege is ended that was missed (`FortSiege.endMissed`, `finish`). The next siege
  sends only one of the two away.

**Repair.**

- The respawn of the envoys ends when the fortress has decided: `setFortState` with a state other than 0 stops it for all of them. The script gives the answer
  before anybody goes (`CastleAmbassador.leave`, `sign`, `refuse`), so who leaves after an answer or after the hour is gone, and so is the second envoy of a
  border fortress. As long as the fortress is undecided, an envoy that has gone comes again.
- `spawnSpecialEnvoys` stops the respawn of each envoy, sends away one that still stands, and switches the respawn on again. It brings a new one only when none
  is on its way (`Spawn.isRespawnScheduled()`), or two would come. So each capture has its own hour.
- `spawnAll`, for the commanders and the merchant, leaves out an NPC that stands: `getLastSpawn` is there and not decayed.

> 🤖 Machine decision, 2026-12-26: an envoy that still stands at the next capture goes and a new one comes, instead of the old one staying. Its hour and
> its answer belong to the former owner. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the respawn ends with the decision of the fortress, instead of with the coming of the envoys. With the second, an envoy whose
> castle has no lord at the capture would never come, and the fortress would stay undecided until the next capture or restart. In a new world no castle has a
> lord. Not validated by a human.

**Test.** `FortTest`, a new nested class with real spawns (as in `SpawnTest`) and a template with one envoy and one commander:

- the fortress decides (`setFortState(1, …)`, as the script does it first) and the envoy leaves: two minutes later nobody stands there. Red before;
- the envoy goes while the fortress is undecided: it is there again after a minute, as today;
- a capture within that minute: one envoy comes, not two. Red before;
- a second capture while it stands: one envoy, another one. Red before. After the fortress has decided and the envoy has left: one envoy;
- `spawnNpcCommanders` when they stand: one of each. Red before. After `despawnNpcCommanders` they come again;
- a commander that is gone comes back after a minute, as today.

### 1.6 The limits of the mercenaries

**Wrong.** `CastleMercenaryManager.showLimit` compares the name of the castle with "aden" and "rune" (`CastleMercenaryManager.java:100-104`). `Castles.xml` names
them "Aden" and "Rune". Both lords read the page of the other castles, with half the numbers, and their own two pages are never shown.

**Repair.** The switch goes by the id of the castle, 5 and 8. The headline of the page goes by the id already.

**Test.** `CastleMercenaryManagerTest` (new), with `ScriptPlay` as in `CastleSiegeManagerTest`: the link "limit" opens the page of Aden for castle 5 and that of
Rune for castle 8, with their names as in `Castles.xml`. Red before. Each of the other seven gets the common page.

## 2. Clan halls

### 2.1 The clan that is outbid

**Wrong.** `ClanHallAuction.recordBid` tells the leading bidder that it is outbid only when the new leader bids for the first time (`ClanHallAuction.java:499-506`).
Clan A bids, clan B bids more, A raises its bid: the leader of B hears nothing and loses the sale.

**Repair.** Whoever led and is another clan is told, each time. Who raises its own leading bid is not. The auction of items does it so (`ItemAuction.onPlayerBid`).

**Test.** `ClanHallAuctionTest`, `SetBid`: A, B, then A higher: the leader of B is told once. Red before. A raises its own leading bid: nobody is told. A first bid
above another: that one is told, as today.

### 2.2 A sale that is over

**Wrong.** The list of sales is open, a sale ends, and the player clicks it. `Auctioneer`, command `bidding`, finds no sale, writes a warning into the log and shows
`AgitAuctionInfo.htm` with `%AGIT_NAME%` and all the others as they stand in the file (`Auctioneer.java:161-222`).

**Repair.** Without a sale the player is told `INVALID_AUCTION` ("Invalid auction") and no page opens, as with `bid` and `bid1` below it. The number is read as there. The warning goes:
this is no fault of the server.

**Test.** `AuctioneerTest`: "bidding 22" without a sale: the message, and no page. Red before. "bidding abc": the same. With a sale the page opens.

### 2.3 Rainbow Springs and a clan that is being dissolved

**Wrong.** `RainbowSpringsChateau.register` does not ask whether the clan is being dissolved (`RainbowSpringsChateau.java:132-151`). `joinFor` takes all War Decrees and
shows "Your application was received", and in the same call `RainbowRegistrations.chooseFinalists` drops every clan that is being dissolved
(`RainbowRegistrations.java:129-143`). The clan is not on the list, and "Cancel" gives nothing back. A leader can take the dissolution back for seven days, so the
clan may live on.

Besides, `cancel` answers who is no leader with the page about the size of the clan (`35604-08`). Page `35604-07` says: "The Clan Leader has to come here himself in order
to apply to participate in the game, or to cancel it."

**Repair.** `register` refuses with the message that the client has for it, right after the question for the leader, as `FlagWar.register` does. It asks as
`RainbowRegistrations` does, whether a date of the dissolution is set, so no clan pays and is dropped. `cancel` opens page 07.

**Test.** `RainbowSpringsRegistrationTest` (new), bound as `RainbowSpringsChateauTest` binds its bridges:

- a clan with a date of dissolution registers: the message, no page, all decrees still there, not registered. Red before;
- a clan without one registers: the decrees are taken, page 06, registered;
- who is no leader clicks "Cancel": page 07. Red before.

**Noticed.** A clan that asks for its dissolution after it has registered is still dropped, with its decrees, when the next clan registers.

## 3. The manor

### 3.1 The least chance of a seed

**Wrong.** `Sow.calcSuccess` says "chance can't be less than 1%" and throws the result of `Math.max` away (`Sow.java:119-120`). A player of level 85 with a seed for level 60
has -10 percent on a monster of level 60 and loses every seed. `Harvesting.calcSuccess` does the same and keeps the result.

**Repair.** The result is kept.

**Test.** `SowTest` (new), with a random generator that the test sets (as `SummonPcTest`): level 85 against 60 takes on the lowest number and not on the next one. Red before
for the first. Equal levels keep 90 percent, an alternative seed 20.

### 3.2 The message about a harvest

**Wrong.** `C1_HARVESTED_S3_S2_S` has the item as its second part and the number as its third. `Harvesting` gives the number first (`Harvesting.java:91-94`), so the party
reads the item where the number belongs. `PartyLoot.tellTheOthers` has the right order for the sister message `C1_HAS_OBTAINED_S3_S2`.

**Repair.** The item comes before the number.

**Test.** `HarvestingTest` (new): five crops, a party of two: the other member gets name, item, number. Red before. One crop: `C1_HARVESTED_S2`, as today.

## Open questions

None.

## What the review of the delivery changed

**A siege beside a territory war (§1.2, §1.3).** A siege that runs during a war now has its sides, so three more things go by them:

- a headquarters belongs to the siege in which the clan attacks, and only without one to the war (l2nx/nx-l2#1041). It stands for the limit of the clan, as a place
  to come back to, and goes with the siege;
- a fort siege that begins in a war gives those who stay inside the fame of the siege, and everybody sees them by their new side;
- who dies with the combat flag of a fortress loses it. The rule of the war is for a ward only.
