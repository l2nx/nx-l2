# Design

Ten tasks, each on files of its own and in any order. Each repair sits where the fault is and adds no abstraction. Every test of a repair is
red before it; the sections 6 and 10 change tests only.

## 1. `//create_item` names what arrived (#900)

**Wrong.** `AdminCreateItem.createItem`, both overloads, builds its two texts from the parameter `num`. A bag takes adena only up to
`l2nx.item.max-adena`, so the game master and the target read a number that never arrived.

**Repair.** Both overloads count the items of this id in the bag of the target before and after `ItemTransfers.give`, with the pending stacks
(`collectItemsIncludingPending`), since what is given merges into them too, and both texts name the difference.
The item that `give` returns does not say it: it is the whole stack, or the last of several single items. Nothing arrived: the texts say 0.

The text of `//give_item_to_all` stays: it goes only to a player whose bag took everything, whoever is at the limit is named to the audit.

**Test.** New `AdminCreateItemTest`: 1,000 adena asked and 400 arrive. `//create_item`, with and without an enchant level, tells the game
master 400; `//give_item_target` tells the game master and the target 400. All are red before the repair. An enchant level can be given only
for the game master's own bag, so no test reaches the text to a target in that overload. Three items that do not stack: the texts say 3.

**Noticed.** A game master reads the true amount, and so does the target. Nobody gains or loses an item.

## 2. Kratei's Cube after the match (#908, #909)

**Wrong.** Two timers of `KrateiArena` outlive the match:

- `RespawnTask` counts ten seconds down, then raises the player and moves the player into the waiting room. It never asks whether the match
  still runs.
- `endEvent` cancels the door timer and then calls `changeDoorStatus(false)`, which plans the same timer again.

**Repair.**

- `RespawnTask.run` does nothing unless the arena is taken by a match (`battleNow`) and has the player among those it gathered. That is asked at
  every step, so the messages of the countdown end with the match too. `battleNow` holds from the gathering in the waiting room to the end of
  the match. `activeNow` begins only 11 seconds later: who died in between would lose the countdown and lie dead through the whole match, as
  the match closes the restart points.
- `endEvent` closes the doors of both lists itself. `changeDoorStatus` then only turns them during a match and loses its parameter.
- `endEvent` calls `respawnEffects` for each participant in place of `removeAllEffects`. It does the same and raises the dead as well,
  before the player is moved out.
- `removePlayer` opens the restart points again (`RestartPoints.reopen`): the match has closed them, and who leaves the arena before
  its end has to be able to get up as everybody else does.

> 🤖 Machine decision, 2026-12-25: the end of the match raises the fallen, instead of leaving them dead outside the arena. The arena raises
> its fallen itself, and until now the late countdown did it after the match; without this the repair would take the resurrection away. Not
> validated by a human.

> 🤖 Machine decision, 2026-12-25: the countdown asks for a match that has begun to gather its players, not only for one that has not ended.
> A player who is registered and dies somewhere in the world before that is therefore no longer pulled into the waiting room, but gets up like
> everybody else. Not validated by a human.

**Test.** `KrateiArenaTest`, with the clock of the loop:

- a player dies, the match ends within the countdown: the player is raised once, moved out once, and never into the waiting room, however
  long the clock runs on. Red before;
- a player who has left the arena, and one who dies before the players are gathered, is neither raised nor moved by the countdown. Red before;
- during the match, and between the gathering and its start, the countdown still raises the player and moves the player into the waiting room;
- after the end each door is closed once and no later turn of the clock touches one. Red before.

**Noticed.** Who dies in the last seconds stands alive outside with the others and stays there.

## 3. The area fire of a guard mage (#902)

**Wrong.** `Skill.checkForAreaOffensiveSkills` decides who is hit beside the target. For a caster without a player behind it, it leaves out
only NPCs, never a player, so a defender beside the target burns too.

**Repair.** In the branch of a caster without a player: when the skill does harm (`hasNegativeEffect`), the caster is a `Defender` and it
spares the player of the target (`Defender.spares`), the answer is no. `spares` is the question the guard's own AI asks before it picks a
target, so there is one rule for both. The player of the target is the controller: the summon of a defender is spared as well.

A skill without harm is not touched: a guard may still reach its own side with it.

**Test.** `SkillTest`: a guard that spares the player does not reach the player nor the player's summon with a harmful skill; it reaches a
player it does not spare; a harmless skill reaches both. The first is red before the repair.

**Noticed.** Defenders of a castle, a fortress or a clan hall can stand beside an attacker without being burnt by their own guards.
Attackers notice nothing. The Nephilim mercenary of the issue (35061) is a `Folk` in the data of this branch and gets the rule once it is a
`Defender` (l2nx/nx-l2#896).

## 4. A load bot agrees to its own question only (#912)

**Wrong.** `GameWorld.asked` agrees to every question with the message number 1987, "words of the server". The rule was made for the
question whether a game master means a command, but going offline or a divorce is asked with the same number.

**Repair.** `GameWorld` keeps the names of the commands it has sent: the first word of an `AdminCommand`, and `move_to` for an
`AdminTeleport`. To a question in words it agrees only when the words hold one of these names in quotation marks. The server asks "Are you
sure you want execute command '<name>' ?" (`AdminCommandHandler`). To every other question the bot gives no answer: it is left to the scene.

A name stays in the set: a question that holds it can only come from the bot's own command, at whatever time it is asked.

> 🤖 Machine decision, 2026-12-25: the bot knows its question by the name of the command in it, instead of by a time in which it waits for
> one. Most commands ask nothing, so a waiting time would agree to a foreign question that falls into it, and a slow server would miss it.
> Not validated by a human.

**Test.** `GameExchangeTest`:

- `question_shouldBeAgreedTo_whenTheServerAsksWhetherACommandIsMeant` sends the command first and lets the question name it;
- a question in words without a command gets no answer. Red before;
- after a command, a question that names no command or another one gets no answer. Red before;
- two commands sent at once: the questions to both are agreed to.

**Noticed.** Nobody in the game. A scene can answer a question of the server itself.

## 5. A moved spawn point (#910)

**Wrong.** `Spawn` remembers the place of the first appearance in `spawnLocation`, and every later appearance of a point spawn uses it.
`setLocation` changes the coordinates of the spawn and leaves `spawnLocation` as it was.

**Repair.** `Spawn.setLocation` also forgets `spawnLocation`. The next appearance then takes the new coordinates and remembers them, by the
code that is there. `spawnLocation` itself stays: it keeps the random offset of monsters from adding up over the respawns. The comment of
`getSpawnLocation` says that it is `null` until the first appearance at the place; its one reader, the page of an NPC for a game master,
falls back to the coordinates already.

`setXYZ` is not changed. It is called before the first appearance, or for an NPC that a script has brought and that does not come back.

What the callers of `setLocation` get:

| Caller | After the repair |
| --- | --- |
| Shadai | comes back where he stood last; his own look at the time of day moves him when it has changed |
| Celtus, the monsters of `RandomSpawn` | come back at the last drawn place, then draw again as before |
| Orfen, the knights of the Ice Queen, Lematan | nothing changes: they are brought anew by their scripts or do not come back |
| `HellboundSpawns`, the towers of a siege | nothing changes: they set the place before the first appearance |

**Test.** `SpawnTest`: an NPC appears, its spawn is moved, it comes back at the new place, and a second time there too. Red before. With the
random offset on, two respawns after the move both stay within the range around the new place. A spawn that was not moved comes back at its
first place.

**Noticed.** Shadai and the monsters above no longer show up at an old place for a moment before they are moved.

## 6. `FormulasTest` holds the lock of the datapack root (#898, point 1)

**Wrong.** `FormulasTest` loads the enum `BaseStat`, whose static block reads `statBonus.xml` through `ServerConfig.DATAPACK_ROOT`. Three test
classes of the module point the root at a folder of their own for a moment: `HtmCacheTest`, `CursedWeaponFallJdbcTest` and `ItemDataTest`,
which runs alone. When the first load falls into it, `BaseStat` is unusable for the rest of the JVM.

**Repair.** `FormulasTest` takes the lock `ServerConfig` in read mode
(`@ResourceLock(value = "ServerConfig", mode = ResourceAccessMode.READ)`): it runs beside other readers and never beside a test that moves
the root and holds the lock. `HtmCacheTest` holds it. `CursedWeaponFallJdbcTest` gets it with task 6.1 of the change
`nx-l2-895-code-quality-rules`; until that is on the branch the two can still meet.

Other ways to `BaseStat` lead through `Skill`, `Creature`, `StatValues` and `Formulas`. The test classes of the module that make a real
`Skill` or a real stat hold the lock of the world loop, and so do the classes that move the root: they never run at the same time. A search
found no other class without either lock.

**Test.** None of its own: the fault needs two classes to meet in one moment and was not reproduced. `FormulasTest` stays green.

**Noticed.** Nobody in the game.

## 7. The Southern Seal has its own name (#893)

**Wrong.** `InstanceNames.xml` calls the instances 127 and 129 "Delusion Chamber (Eastern Seal)". 129 is the southern one: the page of its
guardian (32660) says "Southern Seal", and `ChamberOfDelusionSouth` opens 129.

**Repair.** 129 becomes "Delusion Chamber (Southern Seal)".

> 🤖 Machine decision, 2026-12-25: the name follows the page of the guardian and the names of the three other seals, instead of waiting for
> the list of the client, which is not in the repository. The other names of the file are not compared, and the issue stays open for that.
> Not validated by a human.

**Test.** New `InstanceNamesTest` beside the tests of `InstanceManager`, which reads this file. It reads `data/InstanceNames.xml` by its
relative path, as `EtcItemTest` reads its items, and so needs no lock: the instances 127 to 130 are the Eastern, Western, Southern and
Northern Seal. Red before.

**Noticed.** A player who may not enter the Southern Seal again yet reads its right name.

## 8. The recipe of quest 503 can be handed over (#891)

**Wrong.** Balthazar gives the clan leader the recipe 14854 and says: "If there is a Dwarf in your midst, he will be able to use this on
your behalf." The item can be neither traded nor stored, so the leader cannot pass it on.

**Repair.** The item loses `is_tradable = false`; without the line an item can be traded. Dropping, selling to a shop and the warehouse stay
forbidden.

> 🤖 Machine decision, 2026-12-25: trade only, instead of trade and warehouse. The page asks for handing over, and a trade does that. The
> two items the dwarf works with, 14855 and 14856, have the same rule in the data: they can be traded and not stored. Not validated by a
> human.

**Test.** New `SpitefulSoulRecipeTest` reads the item file as `EtcItemTest` does: 14854 can be traded (red before), and it can still be
neither dropped, sold nor stored.

**Noticed.** The leader can give the recipe to a dwarf of the clan. When the leader gives up the quest, a recipe that was handed over stays
with its new owner; it makes only the energy of this quest.

## 9. A creation whose answer was lost (#843)

**Wrong.** `PlayerPersistenceManager.insertCharacter` reports every failure as `CREATION_FAILED`, also a connection that broke while the
commit was under way. The row may stand then, and `CreateCharacterHandler.created`, which gives the first items, never runs.

**Repair**, in `PlayerPersistenceManager` alone; what it tells its caller stays the same:

- **When.** A taken name and a full account are told at once, as today, and so is a transaction that could not begin
  (`CannotCreateTransactionException`): nothing was written. Every other failure may hide a commit.
- **Again.** After such a failure the insert goes to `BackgroundQueries.runUntilCommitted`, which the manager has already: it writes again
  at once, then after pauses of one to five seconds, until the database answers. All of that runs on the task executor, only the answer comes
  to the world loop. The id is made before the first attempt, so every attempt writes the same row.
- **The own row.** When an attempt is refused, because the name is taken or the account is full, it looks for the row of its own id
  (`CharacterRepository.findSummaries`). If the row is there, an earlier attempt went through and the character counts as inserted. If not,
  the refusal holds.
- **The client** waits again through `LobbyQueries.await`, at most its ten seconds, and is disconnected then. The first items are given also
  when it has gone, as after any insert that comes late.
- **Nobody comes in between.** The manager marks the id of the character as being written (`InFlightAggregates`) from the first attempt
  until the caller has been told, and ends the mark after that, also when the caller fails: a mark that stays would keep the character out for
  good. A client that logs in again and selects the character waits for its first items, as it waits for any save. The save of the first
  items waits for the end of the mark as well.
- **The time of deletion** (`updateDeleteTime`) waits for the end of the mark too, then until the character has left memory: an insert made again may
  have no row yet, and the first save writes the row over it. It waits the same way for any other write of the character, and refuses none.
- **A deletion** (`deleteCharacter`) is refused while the mark stands and comes again with the next list of characters.
- **Given up.** When the server stops before the database answers, or refuses the write for another reason, the caller hears
  `CREATION_FAILED` and the mark ends.

Writing again rather than only looking for the row: the database may still be busy with the lost commit. A look would miss it; a second
insert waits for it and is refused then.

Which failures are worth another attempt is decided by `runUntilCommitted` alone. Rejected: a list of exception types in the manager, a second
copy of a rule that `BackgroundQueries` and `LastSavesLimit` hold already. The price is one more attempt for a failure that cannot pass.

> 🤖 Machine decision, 2026-12-25: it tries until the database answers, instead of a fixed number of times. After the last of a few attempts
> the character would again be half there. Not validated by a human.

**Test.** `PlayerPersistenceManagerTest`, with a `BackgroundQueries` whose pauses the test runs itself:

- the insert commits and its answer is lost, the second attempt meets the own row: the caller hears that the character is inserted, once,
  and the name is known. Red before;
- the same with an account that is full by the own row. Red before;
- nothing was committed: the second attempt inserts the character. Red before;
- the second attempt meets a name that somebody else has taken: `NAME_ALREADY_EXISTS`;
- a transaction that could not begin: `CREATION_FAILED` at once, no second attempt;
- the id is marked as being written until the caller has been told, and no longer when the caller has failed.

That the caller then gives the first items is held by `NewCharacterTest` already.

**Noticed.** After a lost answer the player gets the finished character a little later, or finds it complete after the next login.

## 10. Tests of what a death costs (#630, `Death`)

Tests only, in `DeathTest`, through `Death.of`. They hold what the player loses, not which line runs:

- **A cursed weapon.** Who holds one loses it to the killer and nothing else: no items, no experience, no reputation. Who is killed by a
  holder of one loses nothing of these either.
- **A flag.** It is taken by the territory war while one runs, else by the fortress the player stands in, else out of the bag. Nothing else
  is lost.
- **Experience.** Lost outside an arena and in a siege; not in an arena, for a lucky player, under the blessing of Nevit, in an event, or
  when the setting says so. A war with the killer is passed on, as it makes the loss smaller.
- **Reputation between two clans.** It moves when both are at war with each other. It does not move for a war declared by one
  side, for a member of an academy on either side, without a clan, in an arena or in the zone of a siege, or when the killer is refused for
  killing the same player too often. A clan without reputation brings none to the other.

Not held, because the code and its comment disagree: what happens when the clan of the killer has no reputation, and whether a clan without
reputation loses any. `moveReputation` asks the second question after the winner has got its points. Nor the way "both take part in the
siege here": who does stands in the zone of a siege, and `takeThePrice` moves no reputation there, so the game never gets that far.

The tests need the lock `GameSettings.CLAN` besides those the class has. A defect found on the way is reported, not repaired.

## Open questions

None.
