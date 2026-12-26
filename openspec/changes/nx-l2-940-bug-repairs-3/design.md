# Design

Eight tasks: six repairs, one that takes a way around out, and one for tests that depend on their order. Each repair of the game sits where the fault is and adds no type, has a test that is red before
it, and is designed on the code that the changes before it leave.

## 1. Who is gone leaves the instance (#940)

**Wrong.** `Npc.onDecay` is the end of an NPC, by its decay after a death or by `deleteMe`. It never tells the instance. Only `WorldObject.setInstanceId`
calls `Instance.removeNpc`. So `Instance.getNpc` finds the first NPC of a kind there ever was, a count of the living counts one that was deleted
with its HP, and the list grows with each wave.

**Repair.** Once the spawn point knows that its NPC is gone (`Spawn.decreaseCount`), `Npc.onDecay` takes the NPC off the list of its instance with
`Instance.removeNpc`, also an NPC without a spawn point and a raid boss, whom `decreaseCount` does not count. It does nothing in the open world, and
nothing when the instance is not there any more.

**Who comes back stays.** An NPC with a respawn time is the same object when it returns (`Spawn.respawnNpc`). While it waits
(`Spawn.isRespawnScheduled`), it stays on the list, for two reasons:

- the end of a run stops the return of everybody on the list (`Instance.removeNpcs`). Who waits and is not on it would appear in an instance that
  is closed;
- `ReflectionScope.neverBringBack` stops those too whose body is gone. The labyrinths of Kamaloka need it: their first room comes back after 25
  seconds, until the shaman is dead.

All that wait together are never more than the spawn points of the run. In an instance each spawn point has one NPC, so "a return is planned" speaks
of this one. `removeNpc` also stops the respawn of the spawn point; for who does not come back that changes nothing.

One whose return is stopped while it waits stays on the list until the run ends, as before. In the labyrinths those are the dead of the first room, and
nobody asks for them again.

> 🤖 Machine decision, 2026-12-26: an NPC that waits for its respawn stays on the list, instead of leaving it like the others. It is not deleted:
> the same object returns, and whoever ends the run has to reach it. Not validated by a human.

A corpse lies on the list until it is gone, as before. `decayMe` alone takes nobody off: the buffers of the Olympiad vanish by it, and
`OlympiadStadiumZone.spawnBuffers` finds them on the list to show them again.

**Who asks the list,** all callers of `getNpc`, `getNpcs`, `removeNpc`, `collectNpcs` and of `find`, `countAlive`, `neverBringBack`, `clear`:

| Caller | Relied on somebody who is gone | After the repair |
| --- | --- | --- |
| `Kamaloka.weakenTheBoss` | yes: the hall stays open for five minutes after the boss, and a room emptied then "weakens" a boss who is gone | `find` answers `null`: nobody is weakened. Needs a line |
| `MithrilMine.millipedeDied` | yes: the mine closes about ten seconds after Kegor's death, his body lies for seven. The last raider may die between | `find` answers `null`: nobody thanks. Needs a line |
| `Investigators` (quests 726, 727) | no: it leaves out who is not there | who is gone is no longer told to rest; its timers have ended with it |
| `JiniaHideout.bringSirra` | no: she goes in quest 10285 only, with the click that takes the player on to the next step, and no later step brings her | a player who begins that quest anew and comes back into the same run meets her again; before, she never came |
| `Q00727` (`countAlive`), `LastImperialTomb` (`countAlive`), `SSQMonasteryOfSilence` (Etis) | no: they count who has HP, and the dead have none | one that is deleted alive no longer holds the wave up |
| `Kamaloka` (`neverBringBack`, `countAlive`) | on those that wait for their return | they are still on the list |
| `RimKamaloka` (`clear`), `Instance.removeNpcs` in the old halls of Gracia and the Crystal Caverns, `InstanceManager.destroyInstance` | on those that wait for their return | the same |
| `SeedOfDestruction`, twice, and `MountedTroop`: delete everybody | no | nobody is deleted twice |
| `IceQueensCastleBattle`, 16 seconds after Freya's death (`FINISH_STAGE`) | yes, when a player has said the last words to Kegor before: he is gone by then | the last line of this step finds no Kegor and fails with an error in the log; before, it put him back into the hall. Nothing comes after that line |
| `IceQueensCastleBattle`, everything else | no: Jinia and Kegor are asked for while they stand there, the statues are never deleted, the minions are asked whether they are dead | the same. The link at Kegor needs Kegor, so a second click does not reach the script |
| `PailakaInjuredDragon`, `Chamber`, `Duel`, `OlympiadStadiumZone`, `//instance_spawns` | no | `//instance_spawns` no longer names who is gone |

**The lines that are needed:** `Kamaloka.weakenTheBoss` and `MithrilMine.millipedeDied` do nothing more when `find` answers `null`.

**The way around that goes.** `SSQLibraryOfSages` and `SSQMonasteryOfSilence` bring a new Elcadia at each entry and remember her handle, since a search
would find the first one. Both ask `find(inside, ELCADIA)` instead. The templates of the two place no Elcadia, so there is one at most. The field `elcadia` goes;
in the library the class `Run` goes with it, and its scope is one of `Object`, as that of the tent. Nothing a player can notice changes.

> 🤖 Machine decision, 2026-12-26: the monastery loses its handle too, although the issue names the library only. It is the same way around, word for
> word. Not validated by a human.

The handles of the shaman of Kamaloka, of the raiders in the mine and of the demons of Frintezza stay: they mean one of several of a kind.

**The change `nx-l2-384-gracia-halls`** speaks of this list too. Its run remembers by itself that Cohemenes has come (§6), since a search no longer finds him
when he is gone. Its `findAll` (§2) asks for the spawned ones, which stays right: who waits for its return is on the list.

**Test.**

- `NpcTest`, an NPC in a real `Instance`: after `deleteMe` a search finds nobody, and finds the second one when there are two of the kind; one that is
  deleted with all its HP is not counted among the living. Red before. A body is on the list until it decays, and then is not. Red before. One that
  waits for its respawn stays on it, and `Instance.removeNpcs` stops its return.
- `KamalokaTest`: the boss is dead and gone, then the shaman, the second room and the small boss die: nobody is weakened and nothing fails.
- `MithrilMineTest`: Kegor is dead and gone, then the last raider dies: nobody speaks and nothing fails.
- `SSQLibraryOfSagesTest`, `SSQMonasteryOfSilenceTest`: the cases stay. They stage Elcadia on the list of the instance in place of the world.

**Rejected.**

- Everybody leaves the list, and the spawn point puts the NPC back on it when it returns: the end of a run and `neverBringBack` would need a second
  list for who waits.
- `getNpc` and the counts leave out who is gone, and the list stays as it is: it would still grow with every wave.
- The repair in `Npc.deleteMe`: a body that decays by itself does not come through there.

**Cost.** One look into the map of instances and one removal from a hash set for each NPC that goes in an instance; one comparison in the open world.
`Npc` gets one more call of `InstanceManager.getInstance()`. The conversions before it have taken away more of them, so no limit is raised.

**Noticed.** Nearly nothing: the rare cases of the table.

## 2. Anakim and Lilith (#926)

Designed on the converted script (`nx-l2-384-dungeons-2`, §11), which keeps both faults on purpose.

### 2.1 Each speaks for its own side

**Wrong.** Anakim shouts for Shilen, Lilith for Einhasad, and Lilith whispers to the player that Lilith's attack is getting stronger.

**Repair.** The two change their lines, whispers included. When and how often each speaks, by what chance, and the 2,000 for a whisper stay.

| Who | The first time | Later, one of three | Whispers with it |
| --- | --- | --- | --- |
| Anakim, 32718 | `FOR_THE_ETERNITY_OF_EINHASAD` | | `MY_POWER_S_WEAKENING_HURRY_AND_TURN_ON_THE_SEALING_DEVICE` |
| | | `DEAR_SHILLIEN_S_OFFSPRINGS_YOU_ARE_NOT_CAPABLE_OF_CONFRONTING_US` | `ALL_4_SEALING_DEVICES_MUST_BE_TURNED_ON` |
| | | `I_LL_SHOW_YOU_THE_REAL_POWER_OF_EINHASAD` | `LILITH_S_ATTACK_IS_GETTING_STRONGER_GO_AHEAD_AND_TURN_IT_ON` |
| | | `DEAR_MILITARY_FORCE_OF_LIGHT_GO_DESTROY_THE_OFFSPRINGS_OF_SHILLIEN` | `DEAR_S1_GIVE_ME_MORE_STRENGTH`, with the name of the player |
| Lilith, 32715 | `YOU_SUCH_A_FOOL_THE_VICTORY_OVER_THIS_WAR_BELONGS_TO_SHILIEN` | | - |
| | | `HOW_DARE_YOU_TRY_TO_CONTEND_AGAINST_ME_IN_STRENGTH_RIDICULOUS` | - |
| | | `ANAKIM_IN_THE_NAME_OF_GREAT_SHILIEN_I_WILL_CUT_YOUR_THROAT` | - |
| | | `YOU_CANNOT_BE_THE_MATCH_OF_LILITH_I_LL_TEACH_YOU_A_LESSON` | - |

The pages of the quest say the same: "Einhasad's own angel, Anakim, leads my forces against Lilith, Shilen's daughter" (`32586-03.html`).

**Test.** `SSQDisciplesNecropolisPastTest`: each line and whisper of the table by its speaker, the whisper at 2,000 and beyond. Red before.

**Noticed.** The one who helps the player is Anakim.

### 2.2 The battle ends

**Wrong.** With each device that is lit the old class cancels the timer of the battle, but not the one that runs: that one belongs to the player alone.
So both sides go on casting and shouting for as long as the player is in the game.

**Repair.** The battle ends in the step that shows the film `SSQ_SEALING_EMPEROR_2ND`: a second after the blow that turns on a device, when the player
has four Seals of Binding. A cast that has begun ends by itself. The seven stay where they stand.

It does not begin again. The run remembers that the battle is over: a later talk with the gatekeeper (32657) opens the door and shows its film as
before, and nobody fights.

> 🤖 Machine decision, 2026-12-26: the battle ends after the last device, instead of after the first, where the old class tried to cancel its timer. The
> page of the emperor asks for all four devices (`32586-08.html`), and in the battle Anakim whispers that all four must be turned on: after the first
> one nobody would say it. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: "the last device" is asked by the four seals of the player, as the film asks, instead of by a count of the devices.
> Film and end of the battle always come together. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: a battle that is over does not begin again, instead of at the next talk with the gatekeeper. No device is left then to
> end it. Not validated by a human.

When the player leaves, nothing changes: Leon and the end of the game end the battle already.

**Test.** `SSQDisciplesNecropolisPastTest`: after one, two and three devices the battle goes on; after the fourth nobody casts or speaks any more, from the
film on. Red before. Then a talk with the gatekeeper: the door, the film, no battle. Red before.

**Rejected.** The player ends it by leaving only: the line of the old class shows that the devices were meant to.

**Noticed.** It is quiet in the hall while the film runs and when the player walks back to the emperor.

## 3. Kratei's Cube (#927, #928)

Designed on the code that `nx-l2-900-bug-repairs` (§2) leaves in `KrateiArena`.

### 3.1 The next match is not the running one

**Wrong.** `KrateiArena.players` holds both who plays and who is registered for the next match. Registration opens three minutes after the start,
the match runs for twenty. So who registers in between

- is thrown out with the players at the end, loses all effects and the registration (`endEvent`);
- reads the points and the last ten seconds of a match somebody else plays.

That such a player is pulled into the waiting room after a death is repaired already.

**Repair.** The arena has two collections: who is registered for the next match, in the order of registration, and `players`, who plays. The points belong to
who plays.

- `addRegisterPlayer` puts the player on the first one. Who is on either is refused, as today.
- `gather(Npc manager)`, new in `KrateiArena`, takes the place of the loop in `KrateisCubeManager.prepareEvent`, with its rules: nothing happens with
  fewer registered than `minPlayers`; who is farther from the manager than the range of a party is taken off the list; with one left there is no match,
  and that one stays registered. Else all of them become `players`, stand in the waiting room and read the ten seconds. It answers whether there is a match.
- `removePlayer` takes the player off either. "Cancel" at the Entrance Manager, a scroll of escape and the end of the game call it.
- `isRegisterPlayer` becomes `isPlaying` and asks for `players` only. The Match Manager is its one user: he lets in who plays.
- All else in the arena goes over `players` and stays as it is.
- The countdown after a death (`RespawnTask`) asks for the match and for `players`, no longer for a flag.
- The flags `inside` and `register` of `KrateiCubePlayer` go, and what only `prepareEvent` called: `getPlayers`, `getMinPlayers`, `setIsBattleNow` and
  `teleportToBattle`. `waitTimeInfo` and `teleportToWaitingRoom` become private and lose what nobody uses.

`KrateiCube` is not changed: who is registered still knows the arena, so nobody can register for two games.

> 🤖 Machine decision, 2026-12-26: two collections, instead of one that is asked for a flag in each of its loops. The next loop would forget it
> again. Not validated by a human.

**Test.** `KrateiArenaTest`:

- a player registers while a match runs, and it ends: the player is not moved, keeps the effects, is still registered and plays the next one. Red before;
- such a player reads neither points nor seconds of the match. Red before;
- "Cancel" while a match runs takes the registration back;
- `gather`: too few, somebody too far away, only one left, two; the order of registration.

**Noticed.** Who registers early plays the next match.

### 3.2 The end goes in portions

**Wrong.** `endEvent` takes the effects, raises the dead, teleports and rewards all players in one pass. The three arenas end together, by the data with 25 players in each.

**Repair.** At once, for the whole arena: timers, doors, watchers, the ranking with its scores, and how much each is due. `players` is empty then and the match is
over, so nobody gets another point. `KrateiCube.leave` for all of them belongs here too: from now on they are free, and who registers for the next match before
their turn has come keeps that registration. After that each player, the best first, has two pieces of `MassWork` of the kind `CROWD`:

1. **Out.** Effects off, raised if dead, teleported to the exit, `MatchLeft`, the restart points open again, the scores. Nothing for who
   has left the game meanwhile.
2. **The reward,** as a piece that belongs to the player (`MassWork.run(Kind, Player, Runnable)`).

For each player that is the order of today, but for `KrateiCube.leave`, which nobody sees. The formula, the least number of points and the rewards stay.

**Why two.** `MassWork` does the pieces of a player before their death and before they leave the game. For the reward that is right: nobody loses it by
going a moment too early. The way out must not be such a piece: a blow that kills in that moment would move the player out first, and the body
would lie at the exit, where no arena raises anybody. So who dies while waiting is raised by the piece, as everybody who has died before.

> 🤖 Machine decision, 2026-12-26: two pieces for each player, instead of one. Not validated by a human.

**Test.** `KrateiArenaTest`, with `BusyMassWork`:

- the match ends while another crowd has the time: nobody is moved in this pass, and when it is their turn all are out and have their reward. Red before;
- who dies while waiting is raised and moved out, once; who leaves the game while waiting has the reward, once, and is not moved;
- who registers for the next match while waiting is moved out and still registered;
- the rewards for a table of points are those of today, ties included.

**Rejected.** Three arenas that end one after the other: a match of 25 is still one pass, and two of them would run longer.

**Cost.** Two pieces for each player. A single player goes in the same pass as before while there is time.

**Noticed.** Nothing, but for a fraction of a second in which the last ones still stand in the arena. Whose scroll of escape ends in just that moment
comes to the exit of the arena and has the reward, instead of leaving without one.

## 4. The doors of the Seed of Destruction (#935)

**Wrong.** `SeedOfDestructionManager.increaseSoDTiatKilled` sends `StartSoDAi` to `EnergySeeds` after every kill of Tiat in the first stage. The event opens
the 29 doors in the open world. The energy seeds ask for the stage by themselves, the doors do not.

By the data (`default_status` in `Doors.xml`) 21 of the 29 are shut when the server starts, the gates among them, and 8 inner ones stand open. The seed
shuts all of them only when it closes. The issue does not name that, and it stays.

**Repair.** The event is sent only with the kill that opens the seed (`l2nx.gracia.destruction.tiat-kills`), after the new state is saved, as today.
`EnergySeeds` is not changed: the event means "the seed has opened", and that is true now.

**Test.** New `SeedOfDestructionManagerTest`, with three kills in the settings: after the first and the second kill the script hears nothing, red before; after the
third it hears `StartSoDAi` once and the stage is 2; a kill after that sends nothing.

**Rejected.** `EnergySeeds` asks for the stage before it opens the doors: the wrong word would still be sent, and every hearer would have to check it.

**Noticed.** The gates stay shut until the seed opens.

## 5. Tests that depend on their order

Tests run side by side in one JVM (`junit.jupiter.execution.parallel`). Found by reviewers in runs of the whole module.

- `AugmentationRollTest` and `CursedWeaponFallJdbcTest` set the static `ServerConfig.DATAPACK_ROOT` without the lock `ServerConfig` that
  `SettingsInDatapackPagesTest`, `HtmCacheTest` and `CursedWeaponsManagerTest` hold for it, and the first one never puts it back. So the pages of
  another test are looked for in a wrong folder now and then. Both take the lock, and `AugmentationRollTest` restores the root after itself.
- `HandysBlockCheckerManagerTest` leaves player 1 with the penalty of a deserter in the singleton, since its loop ends before the ten seconds are
  over. After it every case of `BlockCheckerTest` that registers player 1 is red. It takes the penalty back when it is done (`removePenalty`).

No production code changes.

## Open questions

None.
