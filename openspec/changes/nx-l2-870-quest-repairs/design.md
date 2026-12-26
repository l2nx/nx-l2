# Design

Ten repairs, each on files of its own. Eight stand alone. The sixth and the tenth come after the task `lord-helpers` of the change
`nx-l2-888-ward-and-quest-repairs`. Each repair sits where the fault is. Paths are short: `server` and `scripts` are the modules of
`chronicles/high-five`.

## 1. The offering of quests 604 and 625 can be had again (#870)

**Wrong.** `OfferingCourse.layTheOffering` takes the offering and calls the boss. The giver gives another one only at step 1, or while the
player has come to the altar in vain (`STILL_TO_LAY`). So who has laid it stands still when Daimon has left after twenty quiet minutes, when
the boss fell without them, or when the trophy is lost at step 3: the giver asks for the trophy and the altar for the offering.

**Repair,** in `OfferingCourse`:

- Step 2: the condition of `giveAgain` also holds while the boss is not taken (`!calls.isTaken()`). The step is asked first, so step 1 needs
  no look at the boss.
- Step 3: the talk of the giver gives the offering under the same condition to who has lost the trophy and has no offering. `giveAgain`
  cannot do this one: its condition sees the progress and not the bag.

The giver asks `isTaken` at the talk, not the callback for a boss that has left: whoever has called it may be offline by then. The altar does
not change. It takes the new offering at step 2 and 3 already.

> 🤖 Machine decision, 2026-12-26: the giver gives the offering again as soon as the boss may be called, instead of an altar that calls the
> boss without an offering, as in 610 and 616. The altars of 604 and 625 have a page for this step that asks for the offering. While the boss
> is there or not back yet, the giver has nothing. Not validated by a human.

**Test.** `Q00604_DaimonTheWhiteEyedPart2Test`:

- Daimon leaves after twenty quiet minutes, the giver gives a crystal, once, and the altar calls him again. Red before;
- `crystal_shouldNotBeGivenAgain_atTheHuntForDaimon` turns round: nothing while Daimon is there or stays away after his death, a crystal
  once he may come again. Red before;
- `essence_shouldBeWonAgain_onlyByWhoHasLostIt`: at step 3 who has lost the essence gets a crystal, who has it none. Red before.

`Q00625_TheFinestIngredientsPart2Test`: `lostMeat_shouldBeAskedFor_andWonAgain` expects the food as well. Red before. `LostItemsTest` holds
step 1 and stays as it is.

Rejected: to give the offering whenever the trophy is missing. While the boss stands there, the one that was laid is still at work.

## 2. The victory over the Dragonkin Remnants is for everybody inside (#877, quest 693)

**Wrong.** `MountedTroop.onKill` writes `won` only for the members of the party of who strikes last. Without a party nobody has won. Who has
left the party and is still inside never wins. Such a player hears at the way back that there is no reward, and the entry of the day is
spent.

**Repair.** The loop goes over `world.getAllowed()` in place of the party. The two conditions in it stay: the player has the quest and is in
this instance. Everybody who is let in is on that list from the first entry. The script stays one of the old API.

> 🤖 Machine decision, 2026-12-26: everybody who was let in and is inside at the end has won in 693 too, instead of the party of the last blow.
> That is the rule of 511, 726 and 727 (spec 015 §8). #877 does not name 693. Not validated by a human.

**Test.** `Q00693_DefeatingDragonkinRemnantsTest` plays the script of the battle already: `victory_shouldBeOfThePartyMembersInside` becomes a
test of everybody who was let in. The killer has no party, a second one inside has none either, a third was let in and is outside, a fourth is
inside and was not let in. The first two are paid, the others are not. Red before. The list knows players by their handle, so the test needs
`World.getPlayer`. `MountedTroopTest` stays as it is and runs with it.

## 3. The victory in quest 726 is for everybody inside (#877)

**Wrong.** `Q00726_LightWithinTheDarkness.win` has two conditions of its own, `isDead` and the reach of the last guide. 511 and 727 have
neither, and spec 015 §8 says that everybody who was let in and is inside at the end has won.

**Repair.** Both conditions go, and the constant `REACH_OF_THE_GUIDE` with them. `dungeons.fightersBeside` asks already who was let in and is
inside.

**Test.** `Q00726_LightWithinTheDarknessTest`: the first two of the four cases of `victory_shouldNotCount_forWhoIs`, which hold the two
conditions, move to a test in which everybody inside has won. Red before. "outside" and "not let in" stay.

## 4. Test of the War Spirit (#868, #930)

**Wrong.**

- `digUpKiruna` compares one draw of a hundred with three bounds. The repair of #868 has moved two of them and left the lowest: `roll >= 1`.
  At a draw of 0 the ant leaves no bone.
- Who loses the Warspirit Totem (2882) at step 5 stands still. Martankus has nothing to say, Somak asks for the remains of the four heroes, and
  the four seers count their errand as done. Who loses the remains of Tonar (2912) there hears nothing at the end.
- Who loses the Vendetta Totem (2880) at step 3 or 4 is sent through all four errands again.

**Repair,** in `Q00233_TestOfTheWarSpirit`:

- the lowest range has no bound of its own: an `else`;
- `quest.giveAgain` at Somak: the Vendetta Totem at steps 3 and 4, and at step 5 the Warspirit Totem and the four remains he has handed back
  (2911 to 2914). His talk goes by the totem in the bag, so it needs no change.

> 🤖 Machine decision, 2026-12-26: the draw of 0 gives the skull, as the draws up to 29 do, instead of nothing. No page names a chance here,
> so by the rule quoted below the draw could stay empty. But #868 names the ranges of this quest, and with the other two bounds moved this one
> is what is left of the shift. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: Somak gives the totems and the remains again, instead of leaving the player to begin the test anew. No page
> speaks of a lost item. The other quests of the second class do the same (#824). Not validated by a human.

**Test.** `Q00233_TestOfTheWarSpiritTest`: the draw of 0 gives the skull. For each of the two totems and the four remains, at its steps, a talk
with Somak gives the lost item once. A player who has lost the Warspirit Totem gets the page of Martankus after it. All red before.

**Left out: the chances of quest 281,** which were to become one point smaller each (0.390 for 0.391). They are right. No page promises them,
and spec 015 §8 says for such a number: it keeps its outcome, and the old "less or equal" becomes "less" with one more. The old code asked for
a draw of 1,000 up to 390, which is 391 draws.

## 5. Each tracker of quest 275 counts (#932)

**Wrong.** A bat may call a second Varangka's Tracker while the first one stands, and each call gives one parasite. The first kill takes all
parasites, and the second is refused for want of one. Five fangs are lost.

**Repair.** `takeTheTrackersFangs` takes one parasite for a kill, after the other two questions, and gives nothing when there is none. The
`takeAll` at its end goes.

> 🤖 Machine decision, 2026-12-26: the parasite of a tracker that leaves by itself stays in the bag until the quest ends, instead of being taken
> when it leaves. The text of the item says only that it summons the trackers. It is worth nothing without a tracker the player has called, and
> each tracker counts once. Not validated by a human.

**Test.** `Q00275_DarkWingedSpiesTest`: two trackers are called and both killed. Ten fangs come and no parasite is left. Red before. The tests of
one tracker stay as they are.

Rejected: to drop the question for the parasite, since the tracker knows who has called it. A test of the quest holds that question.

## 6. A sponsor with the quest open can pay for the apprentice (#929)

**Wrong.** `ClanOathCourse` tells the sponsor's part by `talkToHelper`, which `QuestTalks` asks only when the player's own quest is not begun.
Who has left the academy with quest 118 or 123 open and is a sponsor now gets the page of their own step. The page with the link to the
crystals never opens, and the apprentice waits at step 3 to 5.

**Repair.** `talkToHelper` stays for a sponsor who is not on the quest. The four talks of the smith at the player's own steps go through
`afterTheApprentice`: when an apprentice in need stands near the smith, the sponsor gets the page of the helper, else their own step goes on.
`QuestTalks` and `QuestRegistration` do not change.

> 🤖 Machine decision, 2026-12-26: the smith speaks of the apprentice before the sponsor's own step only while the apprentice is near. The other order
> would hide the apprentice for good: the steps of the crystals and of the legs need a sponsor of one's own, and who has left the academy has none. With
> the apprentice elsewhere nothing can be done for them, and all legs may be in the bag already, so the own step goes on. Not validated by a human.

**Test.** `ClanOathCourseTest`: a sponsor with the quest begun, at each step from 1 to 8, gets the page of the helper, pays the crystals, and the
apprentice stands at step 6. Red before. Without an apprentice in need the sponsor gets the page of their own step.

With the apprentice away, a sponsor on the quest gets the page of their own step, and one who is not on it still reads page 09.

Rejected: `talkToHelperFirst`. Its `who` sees the player and not the NPC, so it cannot ask whether the apprentice is near the smith, and it would hide the
sponsor's own step for as long as the apprentice is in the game.

## 7. Who has nothing left to trade can quit quest 311 (#852)

**Wrong.** `Q00311_ExpulsionOfEvilSpirits.quit` refuses with a single amulet or core in the bag. A pendant costs ten cores, and the cheapest line
of multisell 2010 costs 24 amulets. With less the page says "You still have items you haven't traded yet. Why not do so first?", and nothing can
be done.

**Repair.** `quit` asks whether something can be traded: at least `CORES_FOR_A_PENDANT` cores or at least 24 amulets, a new constant. The greeting
keeps its question for a single trophy. It leads to the page of the trade, and from there to the link that quits.

> 🤖 Machine decision, 2026-12-26: the quest can be quit with a rest that buys nothing, instead of with none at all. The page asks to trade
> first, so it is meant for who can. The rest goes with the quest, as the items of every quest do. Not validated by a human.

**Test.** `Q00311_ExpulsionOfEvilSpiritsTest`: `quitting_shouldWait_whileThereIsSomethingToTrade` with 24 amulets and with ten cores. A new test
quits with 23 amulets and nine cores together. Red before. Another reads `data/multisell/2010.xml` and compares the smallest price in amulets
with 24, so that a change of the data is noticed.

Rejected: to look the price up in the multisell when somebody quits. That is a new dependency for one number.

## 8. The werewolf of another player cannot be chased away (#931)

**Wrong.** `Q00227_TestOfTheReformer.strikeTheWerewolf` asks only whether who strikes has the quest begun, at whatever step, and not whose
werewolf it is. A stranger on the same quest chases it away, and the caller has to ask Kakan again.

**Repair.** One more condition: the werewolf was called by who strikes or by a member of their party. `calls.of(werewolf).isCalledBy` answers it,
for each player of `parties.partyOf`, which is the player alone without a party. The service `Parties` comes through the constructor. What
frightens it does not change.

> 🤖 Machine decision, 2026-12-26: the caller and the caller's party frighten it, as today, instead of the caller alone. The page of Kakan
> speaks to the caller and says nothing of a party. Not validated by a human.

**Test.** `Q00227_TestOfTheReformerTest`, beside `werewolf_shouldNotFleeFromAPasserBy`: a stranger with the quest begun does not chase it away. Red
before. A member of the caller's party with the quest begun still does. `LostItemsTest` makes the quest too and passes the new argument.

## 9. Four more crowds are sent away in turns (#765)

**Wrong.** Four places teleport everybody in one pass of the loop, without `Parting`:

- `ResidenceHallTeleportZone`: a camp of Bandit Stronghold or Wild Beast Reserve goes to the battlefield;
- `EnergySeeds`, event `StopSoDAi`: the Seed of Destruction closes;
- `SeedOfInfinity.close`: the Seed of Infinity closes;
- `TowerOfNaia.removeForeigners` and `removeAllPlayers`: a room is cleared before a fight and after it.

**Repair.** Each calls `Parting` with the teleport it does today.

- **Camps.** `Parting.sendAway` for who is in the zone, all to the one place that was drawn. Who arrives later asks the teleporter of the camp, as
  today.
- **Seeds.** `Parting.sendAwayWithLateOnes`, with the zone as the occasion. A player who has to go is in the zone and in instance 0 while the
  seed is closed. The rule at the entry asks for instance 0 too: a zone does not tell instances apart. A player
  who is being teleported within the seed at that moment does not enter the zone again, so the rule at its entry would miss them. Both seeds
  are closed before the call. For the Seed of Infinity `!isOpen()` says so and not its stage: when its day ends by itself, the stage changes
  only after the call. When a seed opens again before somebody's turn has come, that player stays.
- **Rooms of the tower.** One private method takes the place of the two: it gathers the players of the room who have to go, all or those who are
  not of the party, and hands them to `Parting.sendAway`. Who is of the party is settled when the machine is started, not at each turn.

**The order in the tower stays:** first the players, then the doors and the monsters, in one pass. `Parting` begins at once, whatever waits, and
takes all of them out of reach together, each into an instance of its own. Only the teleports come in turns. So no monster of the new fight meets
a player who is still waiting, and the entrance may open at once.

> 🤖 Machine decision, 2026-12-26: only the seeds ask those who arrive late, instead of all four places. A room opens again after five minutes
> at the latest, and a camp has its teleporter, so nobody is stuck there. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the close of a seed leaves those alone who are in an instance, instead of sending them away too as today. The
> battlefield of quest 693 lies in the zone of the Seed of Destruction, so its close throws out who is fighting there. That battle has a time
> of its own. Not validated by a human.

**Test.** New `ResidenceHallTeleportZoneTest` and a case in `SeedOfInfinityTest`, both with the fixture `BusyMassWork`: while another crowd has the
time nobody is teleported, and in their turn everybody is, the camp to one place. A case in `EnergySeedsTest`: the close hands who is inside to
`Parting` and teleports nobody itself; the condition holds for a player inside, not for one in an instance, and no longer once the seed is open.
The case in `SeedOfInfinityTest` has a player in an instance as well, who stays. Cases in
`TowerOfNaiaTest`: `go` hands over those who are not of the party, before the first monster comes; the end of the fight hands over everybody. All
red before.

Two tasks, one for each module: the camps and the Seed of Infinity in `server`, the Seed of Destruction and the tower in `scripts`.

**Left as they are:** teleports of one party, such as those of Tully's Workshop and the halls of Gracia.

## 10. A lord whose confidant has left the clan chooses another (#933)

**Wrong.** In quests 708, 709, 711 and 716 the lord's quest remembers one confidant, and only a member of the clan acts for the lord
(`Confidants.questOfLord`). `mayBeChosen` allows another choice at the waiting step only when nobody is remembered. When the confidant leaves the
clan, nobody can go on: not at the waiting step, and later not with the supplies of 708, the roots of 709 and the pagans of 716. The lord has to
give the quest up and begin again.

**Repair,** in `Confidants`:

- `mayBeChosen` also holds, at any step, when a confidant is remembered who is none of the members of the clan. The members are asked for their
  ids through `IdManager.findId`, which knows those who are offline as well. It comes through the constructor.
- `accept` moves the quest to the waiting step only from the step of the choice. A later choice changes the confidant and keeps the step and what
  was counted.

`lord-helpers` makes `Confidants.appoint` use `talkToHelperFirst`. This repair comes after it and leaves that call alone: the chamberlain then
asks also a member who has the quest begun.

> 🤖 Machine decision, 2026-12-26: another confidant can be chosen at every step after the first choice, instead of at the waiting step alone. In
> three of the four quests the confidant is needed again later. Where nobody is needed any more, as in 711 after the promise to Heine, the
> chamberlain still asks, and the choice changes nothing. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: only a confidant who has left the clan can be replaced, instead of one who is offline too. The pages know one
> chosen agent and no change of mind. Not validated by a human.

**Test.** `ConfidantsTest`, for the four quests:

- the confidant leaves the clan at the waiting step: the chamberlain asks another member, who accepts and is greeted by the NPC of the errand.
  Red before;
- in 708, 709 and 716 the same at the last step that needs the confidant: the step of the lord stays, and the new one acts for them. Red before;
- a confidant who is offline is not replaced.

`LordPlay` gets the members of the clan, their ids and a way to leave the clan. `Q00351_BlackSwanTest` makes a `Confidants` too and passes the
new argument.

Rejected: to forget the confidant at the moment they leave the clan. The lord may be offline then, and a listener would have to write into a quest
that is not loaded.

## Open questions

None.
