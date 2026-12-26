# Design

This change stands on `nx-l2-384-gracia-halls`: "the halls" below are its two Halls of Erosion, and `TumorHalls`, `DestroyedTumors` and
`ReflectionScope.findAll` are what it brought.

## 1. What the Heart is

| | Who enters | A run | Won when |
| --- | --- | --- | --- |
| Attack (template 121) | a command channel of 18 to 27 (a setting), everybody of level 75 to 85 | six tumors make Ekimus strong and come back to life; without them his hounds stand helpless | Ekimus is dead before the time is over, and nobody left him alone for three minutes |
| Defence (122) | the same | Soul Devourers walk to Ekimus, more slowly for each tumor that is destroyed | fewer than 20 of them (a setting) have reached him after 25 minutes |

The client pages say the same: a command channel with the numbers of the settings (`32539-2.htm`, `32539-4.htm`), a crack in a tumor that leads to Ekimus and
throws out who is with him (`32535-7.htm`), and three tears for it (`32535-8.htm`).

**Two scripts in one house,** as the Halls of Erosion: the house is `TumorHalls` and the template; what a run is about differs. In the attack the tumors
belong to a boss and his hounds, in the defence to the pace of the Devourers.

> 🤖 Machine decision, 2026-12-26: two scripts, instead of one with two rows: they share the hall and no course. What both would still repeat is the entrance
> and the four monsters of a ward. Not validated by a human.

**The model** is that of the halls: a `ReflectionScope` for each template and a small state class for a run, which holds timers and numbers, never an NPC.
Headers and authors of the files stay. The scripts leave `GraciaLoader`.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `TumorHalls.enter(.., int least, int most, MessageKey withoutChannel, EntryRule... more)` | what the leader of a party without a command channel reads. The method the Halls of Erosion call passes its own message on to this one | both Hearts say `ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER` there |
| `TumorHalls.leadsAParty(Player)`, public | whether the player leads a party; one alone leads none | the two ways to Ekimus |
| `TumorHalls.bring(Player leader, Location place, int reach)` | the living members of the party within `reach` of the leader, the leader among them, go to the place in the reflection of the leader: `Party.membersNear`, `movements.teleportNear` | the same |
| `Speech.sayInShoutChat(Npc, NpcStringId, String... parameters)` | the parameters are new, as `shout` has them | Ekimus names who has challenged him |

`TumorHalls.lead` is built on `leadsAParty` and `bring` from now on, so there is one place for each.

**The reflection of a place.** `movements.teleportNear` goes to the reflection the `Location` names, and a `Location` made of three numbers names the open world.
`bring` therefore takes the place in the reflection of the leader, whatever the `Location` says. Who is put out of the room of Ekimus (§5) gets a place that names the
reflection of the run.

> 🤖 Machine decision, 2026-12-26: the message is a parameter, instead of one message for all four halls: a conversion changes no line. Not validated by a human.

**Nothing new for the hounds.** "Helpless and mortal" is `ai.breakOff`, `movements.halt`, `ai.pause` and `movements.immobilize`: the hound neither moves, strikes
nor casts, can be hurt, and remembers whom it hates. `ai.resume` and `movements.letGo` end it.

> 🤖 Machine decision, 2026-12-26: these calls, instead of a method that paralyses an NPC: they do the same, and nobody sees a paralysis today, since the old
> class shows none. Not validated by a human.

**Nothing new for the stats of Ekimus.** `StatChanges.put(ekimus, this, modifiers)` is how equipment and hennas change stats: the modifiers of one source are
replaced as a whole.

> 🤖 Machine decision, 2026-12-26: the script calls `StatChanges` itself, as others call `Health`, instead of a service with one method for one script. Not
> validated by a human.

Everything else exists: `TumorHalls` with `spring`, `destroy`, `revive` and `lead`; `ReflectionScope` with `find`, `findAll`, `members`, `playersInside`, `spawnGroup`,
`timers`, `age`, `lockAfter`, `endIn` and `clear`; `Reentries.lockRunOf`; `Death.kill`; `Health.setHp`; `NpcAi.attack`; `Spawns.spawn` and `despawn`;
`Scenes.forPlayers(..)` with `screenLine` and `movie`; `Items.charge`; `Parting.sendAway`; `Quests.of`; `Marches`; the bean `SeedOfInfinity`.

**`ReflectionScope.parameter`** is gone already: 4.2 of `nx-l2-384-gracia-halls` deletes it, after 3.1 has taken its last reader. The attack is the last hall that
still writes the number of destroyed tumors into the text map of the run, for nobody; that goes here.

## 3. The templates

Everything is in `instance.xsd` already. Times, exit, clock, door and the reset at 6:30 stay as they are. Every NPC stands where the old class puts it, with
its heading.

| Template | Groups |
| --- | --- |
| 121 | `passage`: the destroyed tumor 32536; `tumors`: six tumors 18708; `hall`: 66 undead (back after 60 s), two wards 18667, two wards 18668 and two coffins 18711 (120 s); `ekimus`: Ekimus 29150 and two hounds 29151; `bosses`: 25637 to 25642 |
| 122 | `hall`: the same 72, six destroyed tumors 32535 and the Pre-Awakened Ekimus 29161; `tumors` and `bosses`: as in 121 |

What has no time in the table never comes back. No group is called `general`, so the templates can land before the scripts: the old scripts place their own
NPCs, and nothing stands there twice. That tumors, wards and coffins stand still is in their data.

**The door 14240102** of the hall is open from the beginning, by its data. That the old scripts open it once more does nothing and is not taken over.

> 🤖 Machine decision, 2026-12-26: what does nothing is not converted. Not validated by a human.

## 4. What both Hearts do

- **Entry** by the link of Abyss Gaze (32539) to the script itself: `on.npc(32539).talk(..)`; the first click and the other links belong to `AbyssGaze`.
  `tumorHalls.enter` to (-179284, 205990, -15520), by the settings of the side (`GraciaSettings`), without a rule of the script's own: no quest is asked for. The
  pages keep the names of the scripts.
- **A ward 18668** a player comes near: `spring` with 22516, 22520, 22522, 22524, and the ward dies by itself.
- **Lines on the screen** last 8 seconds and go to everybody inside; the names of hall and side are their parameters where the line asks for them.
- **The end:** the timers of the run end, the line of the outcome is shown, every NPC goes (`hall.clear`), `endIn` 5 minutes. The old classes also set the empty
  time to 5 minutes; that never closes the hall earlier than the 5 minutes themselves, so it is not taken over. The hall does not close with the last who
  leaves, as today.
- **A tumor whose kill is told after the end** still leaves its tears, a destroyed one and the line that one is destroyed. Nothing else begins, and the strength of Ekimus is
  not set, since he is gone.
- **A timer that may run while nobody is inside** holds no player: an NPC of the run, or the number of the reflection for `spawnGroup` while the run has no NPC yet.
- **How long a tumor stays destroyed** is 180 seconds at first and grows with each coffin 18711 that is killed, for the tumors destroyed from then on: by 8 seconds
  in the attack, by 5 in the defence. A tumor that comes back has a quarter of its HP, the first six have half (`Health.setHp`,
  as today: a wound takes less from a champion, where a server lets champions into instances).

## 5. HeartInfinityAttack

A run remembers its timers, the timer of the idle limit, whether the challenge has been made, whether Ekimus was struck, how long a tumor stays destroyed and whether it
is over.

Its timers hold the passage until the fight begins, and Ekimus from then on.

**Before the fight.** In a new run the group `passage` appears, and all members read `YOU_WILL_PARTICIPATE_IN_S1_S2_SHORTLY_BE_PREPARED_FOR_ANYTHING`.

**The passage** (link `warpechmus` of 32536), for the leader of a party: all inside read
`S1_S_PARTY_HAS_MOVED_TO_A_DIFFERENT_LOCATION_THROUGH_THE_CRACK_IN_THE_TUMOR` with the name of the leader, and `bring` leads the party within 800 to
(-179548, 209584, -15504). It costs nothing. The first leader who goes makes the challenge: after 20 seconds all inside see the film `SC_ECHMUS_OPENING`, 62.5 seconds later
the fight begins. Until then other parties may follow the same way.

**The fight begins:** the passage vanishes; `tumors`, `hall` and `ekimus` appear; the line `YOU_CAN_HEAR_THE_UNDEAD_OF_EKIMUS_RUSHING_TOWARD_YOU_..`; Ekimus shouts
`I_SHALL_ACCEPT_YOUR_CHALLENGE_S1_..` with the name of who made it. Counted from here:

| Time | What |
| --- | --- |
| 0:08 | the idle limit begins, with the line `THERE_IS_NO_PARTY_CURRENTLY_CHALLENGING_EKIMUS_..` and the number 180 |
| 4:58, 9:58, 14:58, 19:58 | the group `bosses` appears, each time anew |
| 24:58 | lost |

**The idle limit:** 180 seconds without a blow at Ekimus, and the run is lost. Each blow begins it anew; one before 0:08 also takes the line away.

**A blow at Ekimus,** told a pass later: the first one of a run takes the run of the day. While the run is not over, each begins the idle limit anew and sends
the hounds that live at the player: `ai.attack` with a hate of 500. A hound that stands helpless keeps the order for later.

**The tumors.** How many are destroyed is `findAll(npc, 32535).size()`; the passage has another id.

- **One is killed:** `destroy`. After 20 seconds four coffins (18710) grow at its place, after its time it is alive again (`revive`).
- **If all six are destroyed now,** the hounds that live stand helpless, and the line is
  `WITH_ALL_CONNECTIONS_TO_THE_TUMOR_SEVERED_EKIMUS_HAS_LOST_ITS_POWER_TO_CONTROL_THE_FERAL_HOUND`; else it is
  `THE_TUMOR_INSIDE_S1_THAT_HAS_PROVIDED_ENERGY_N_TO_EKIMUS_IS_DESTROYED`.
- **One is alive again:** if all six were destroyed until now, the hounds are free, and the line is
  `WITH_THE_CONNECTION_TO_THE_TUMOR_RESTORED_EKIMUS_HAS_REGAINED_CONTROL_OVER_THE_FERAL_HOUND`; else it is
  `THE_TUMOR_INSIDE_S1_HAS_BEEN_COMPLETELY_RESURRECTED_N_AND_STARTED_TO_ENERGIZE_EKIMUS_AGAIN`.

**The strength of Ekimus** is set at the beginning and with each of these two, by the number of tumors that live:

| Living tumors | 0 | 1 | 2 | 3 | 4 | 5 | 6 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| P. Def. | 0.06 | 0.15 | 0.3 | 0.4 | 0.6 | 0.9 | 1 |
| M. Def. | 0.12 | 0.3 | 0.7 | 1.0 | 1.5 | 1.9 | 2 |
| HP regeneration | 0.25 | 1.0 | 2.0 | 2.5 | 3.0 | 3.5 | 4 |

**Ways through a destroyed tumor (32535).** The pages belong to `DestroyedTumors`.

- `warp`: `lead` with one destroyed tumor at least.
- `reenterechmus`, for the leader of a party, for three tears (`Items.charge`, with its message when there are too few): whoever of this run stands in the room of Ekimus
  (zone 200033) is put out to (-179537, 211233, -15472), in turns (`Parting.sendAway`), and the party within 400 of the leader goes to (-179548, 209584, -15504). After 10 seconds all inside
  read `EKIMUS_HAS_SENSED_ABNORMAL_ACTIVITY_NTHE_ADVANCING_PARTY_IS_FORCEFULLY_EXPELLED`, also when the run is over by then.

Who is put out is settled before the party comes: `Parting` takes the players it is given, and none of those who arrive is among them. All of them are out of the reach of
everybody in the pass of the click: `Parting` takes them out of the reflection at once, and only their teleports wait for a turn. At their turn they are asked whether they are in this
hall (`hall.isInside`), which they are unless the run has closed. Who is loading at the click is left alone: a player on the way out arrives outside, and one on the way in is not in the
zone yet and is not put out today either.

> 🤖 Machine decision, 2026-12-26: who is in the room leaves in turns, instead of all in one pass: a crowd is teleported in portions everywhere else, and
> nobody can be struck or strike in the room meanwhile. Not validated by a human.

**The end.** Lost at the idle limit or at 24:58, with `YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE`. Won with the news of the kill of Ekimus: the end with
`CONGRATULATIONS_YOU_HAVE_SUCCEEDED_AT_S1_S2_..`, `seedOfInfinity.countEkimus()`, the film `SC_ECHMUS_SUCCESS`. The news comes up to 2.5 seconds after his death; when the time has run
out in between, the victory counts all the same, as today.

**Not taken over:** the mark that hounds stand helpless, since it says "all six are destroyed" once more; and the branch that would make the hounds immobile
as they appear, since the old class never asks to hear of their appearance.

> 🤖 Machine decision, 2026-12-26: the tumors and hounds of a run are looked for in the reflection, instead of kept in lists of the state, as in the halls. Not
> validated by a human.

## 6. HeartInfinityDefence

A run remembers its timers, its `Marches`, how many tumors were killed and have not come back, how many Devourers have arrived, how long a tumor stays
destroyed and whether it is over.

**The entry** takes the run of the day at once, for everybody who was let in: `hall.lockAfter(leader, Duration.ZERO)`. The timer of 0:20 holds the number of the reflection:
the run has no NPC before, and who has entered may have left. Counted from the entry:

| Time | What |
| --- | --- |
| 0:20 | the line `YOU_CAN_HEAR_THE_UNDEAD_OF_EKIMUS_RUSHING_TOWARD_YOU_..`; the group `hall` appears; from now on `marches.goOn()` once a second |
| 0:21 | the first Soul Devourer |
| 1:20 | a coffin (18709) at each destroyed tumor |
| 3:20 | the destroyed tumors vanish, the group `tumors` appears, and the line `THE_TUMOR_INSIDE_S1_HAS_COMPLETELY_REVIVED_NEKIMUS_STARTED_TO_REGAIN_HIS_ENERGY_..`. The coffins stay |
| 9:58 | the group `bosses`, once |
| 24:58 | won |

The timers of the last two are planned at 0:20, less `hall.age`: the run has an NPC only then, and a timer that may run while nobody is inside holds one. That
is the Pre-Awakened Ekimus.

**A Soul Devourer** (22523) appears at one of eight places by chance (`SOULWAGON_SPAWN`) and is sent to the end of the hall, (-179553, 207400, -15496). The next one comes after
`devourerInterval` and `devourerDelay` for each tumor that was killed and has not come back, both read anew each time. The six that are destroyed at the beginning
do not count, so the run keeps this number itself. The upper bounds of the two settings make a day with six tumors
(l2nx/nx-l2#951), which a timer still takes.

> 🤖 Machine decision, 2026-12-26: a number for the tumors that were killed, instead of a search as in the attack: a search would count the six of the beginning,
> for which the Devourers are not slower today. Not validated by a human.

**One arrives** in the zone 200032 (`on.zone(..).enter`, a Devourer inside this reflection): it vanishes. With the number `devourerLimit` the run is lost; before it the
Pre-Awakened Ekimus shouts `BRING_MORE_MORE_SOULS`, and all inside read `THE_SOUL_COFFIN_HAS_AWAKENED_EKIMUS_IF_S1_MORE_..` with how many are left. After the end none counts.

**A tumor is killed:** `destroy`, the line `THE_TUMOR_INSIDE_S1_HAS_BEEN_DESTROYED_NTHE_SPEED_THAT_EKIMUS_CALLS_OUT_HIS_PREY_HAS_SLOWED_DOWN`. After its time it is alive again, with the
line of 3:20. No coffins grow.

**The end.** `marches.clear()` belongs to it. Won: the members inside at the first step of quest 698 have done it (`SeedDefenceCourse`, its public counter `defenceDone`), then the line of
the victory. Lost: the line of the failure.

**Not taken over:** the links `warp`, `warpechmus` and `reenterechmus` of this script. No page has one: in the template 122 a destroyed tumor opens `32535-4.htm`, "not
ready to be used yet", and the passage 32536 does not stand there.

> 🤖 Machine decision, 2026-12-26: what no player can reach is not converted. Not validated by a human.

## 7. What players notice

Nothing of a run that goes on. The rules of the common entry are those of the halls: who is in another occupied run keeps the whole channel out, a run that everybody
has left keeps nobody out, the leader goes first and the others follow in turns, and when several reasons keep a channel out at once, another one may be named first.

In the attack, when the kill of the sixth tumor is told in the 2.5 seconds after the end, the line says that a tumor is destroyed, not that all are: the other five have gone with the
end.

> 🤖 Machine decision, 2026-12-26: this one line, instead of a number of living tumors kept beside those that stand in the hall. Not validated by a human.

A game master:

- enters the attack without a command channel, as the other three halls with tumors. Today the attack alone asks for one;
- who leads a channel is not asked for level, distance and lock, the other members are;
- who only visits the hall sees its films.

> 🤖 Machine decision, 2026-12-26: a game master may enter the attack alone, instead of one more parameter that keeps the old refusal: no player is concerned, and
> the four halls have one entry. Not validated by a human.

## 8. How the old behaviour is kept

The recorder of the runbook plays quests only, so nothing is recorded here. The outcomes are read from the old class **before** it is replaced, and the test of each script pins them with
`ScriptPlay`. The old class stands in the worktree of the task until then; where it and this design disagree, but for §7, the class is right and the task says so.

| Test | Pins |
| --- | --- |
| `GraciaHallTemplatesTest` | each NPC of the two templates with its place, heading, respawn and group; the times |
| `TumorHallsTest` | the message without a channel, the old one and the one passed on; who leads a party: a leader, a member, a player alone; who is brought: at the reach, one beyond it, dead, in another reflection; that who is brought to a place of three numbers stays in the reflection |
| `SpeechTest` | a line of the shout channel with a parameter and without one |
| `HeartInfinityAttackTest` | what it pins today, asked by talks, links, blows, kills and time: the strength with six, three and no living tumors and after a revival; the hounds helpless and mortal, then free, and a dead one left alone; the lines; the idle limit, a blow that restarts it, one before the line and one after the end; two runs side by side; the delay of a coffin in its own run only. New: 17, 18, 27 and 28 players and the settings; the challenge made once, also with a second party on the way; the film and the beginning at their times; 4:58 to 19:58 and 24:58; each way with its reach and tears, two tears and three; who is put out, in the same reflection, and nobody of another run nor of the party that comes; the lock with the first blow at Ekimus and with no other; the victory, also when the time runs out before its news |
| `HeartInfinityDefenceTest` | what it pins today and the cases that leave `RunsSideBySideTest`: the times of the Devourers with a tumor destroyed; 19 and 20 arrivals; a run whose reflection is closed does nothing more; everybody leaves in the first 20 seconds, and the hall appears in its reflection all the same; who is inside has won, who has left has not; the lock from the beginning; a tumor of one run comes back when another is lost. New: the table of §6; the number of tumors 1 and 2; a monster of another kind, or a Devourer outside, in the zone; an arrival after the end |

- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`.
- **`RunsSideBySideTest`** loses its cases of the defence with the task of the defence. Those of the links that go (§6) are dropped.
- **`ScriptPlay` is not changed.**
- **Each script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **The frozen lists** of `archunit-store` are not touched by a task: fewer violations than listed are allowed. The last group cleans them.

> 🤖 Machine decision, 2026-12-26: no delta specs, since no rule of the game changes. Not validated by a human.

## 9. Cost on the world loop

- **An entry** moves the leader at once and up to 26 others in turns. The NPCs appear in one pass, as today: 81 in the attack, 79 in the defence.
- **Attack:** a blow at Ekimus looks for the hounds among the NPCs of the run, some 100, and moves one timer. Two timers for each destroyed tumor.
- **Defence:** once a second over the Devourers that are on their way, as today. One timer for the next of them.
- **Looking for tumors** walks over the NPCs of the run, for a kill, a revival and a click.
- **Nothing grows with the players online** but the question of the common entry whether a player has a run, once for a click at Abyss Gaze.

## 10. What goes

- The arrays of places both classes hold, the two subclasses of `InstanceWorld`, the entry and the way through a tumor in two copies.
- The three links of the defence no page has (§6).
- The two lines of `GraciaLoader`; the loader stays for the scripts that are left. `InstanceWorld.setParameter` still serves other old dungeons.

## Open questions

None.
