---
topic: Products
checked: no
---

# How to change a script and prove that nothing else has changed

**When you need it:** a quest, boss, instanced zone or event gets another behaviour or another shape, or code that many quests share is changed.

**Result:** two records of the quest, before and after, and every difference between them has a reason.

**Who can do it:** anyone with a clone of this repository, JDK 25 and Docker.

**Downtime:** none, the record plays on a server of its own. **Time:** a run costs about two minutes for the build and the start of the
server, and then plays 100 to 150 cases a second: half a minute for a short quest (2,800 cases), three to four minutes for a long one
(23,000). Quest 421 takes 20 minutes, all quests together take hours.

## Before you start

1. Read [spec 015](../specs/015-script-api.md) §3 once before the first script: the design and its reasons are there.
2. Choose a model to copy from, in `chronicles/high-five/scripts/src/main/java/app/l2nx/highfive/scripts`:

   | Script                              | Shows                                                                                                                                         |
   | ----------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------- |
   | `quests/Q00003_WillTheSealBeBroken` | a short quest: start, talks, kills                                                                                                            |
   | `quests/Q00230_TestOfTheSummoner`   | a long quest: equal parts as a table, state and timers of an NPC                                                                              |
   | `instances/MithrilMine`             | an instanced zone that belongs to a quest                                                                                                     |
   | `events/MasterOfEnchanting`         | a shop and an event with a period                                                                                                             |
   | `ai/bosses/Antharas`                | an epic boss: phases, scene, restart                                                                                                          |
   | `ai/bosses/Sailren`                 | a raid without a field in the script: it lives on the NPC that began it, each beast knows its raid, a stored date is asked instead of awaited |

3. Read [the mistakes made before](#if-something-goes-wrong).

Only quests are recorded. For a boss, an instanced zone or an event begin at [What the record does not see](#what-the-record-does-not-see).

In the commands `Q00010_.*` stands for the name of your quest, and `<before>` for the absolute path of a folder outside of `build`.

## Steps

1. **Record the quest before you touch it:**

   ```sh
   ./gradlew :chronicles:high-five:boot:recordQuests "-Pquest.names=Q00010_.*"
   ```

   `quest.names` is a regular expression for the whole name of the quest. Take several quests in one run:
   `"-Pquest.names=(Q00010|Q00011|Q00012)_.*"`. Without it every quest is played.

2. **Copy `chronicles/high-five/boot/build/quest-records` to `<before>`.** Each run empties that folder first.

   | File           | Holds                                                                                                                                                                         |
   | -------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
   | `<quest>.json` | the plan: the steps, items, levels, classes and NPCs to play the quest with                                                                                                   |
   | `<quest>.txt`  | the record: one line for each case, with the point it begins at, the moves and the answers                                                                                    |
   | `quests.txt`   | every quest of the server, whichever were asked for: number, name, title, daily or not, whether the player may give it up, items, the NPCs where it begins and where it talks |
   | `summary.txt`  | the counts, the time, and what was not recorded, not reached or cut short                                                                                                     |

3. **Read "links and timers not reached" in `summary.txt`.** No page leads to such a link, or it needs a test.
4. **Change the script.** Write down what is meant to be different for a player.
5. **Play the same cases again:**

   ```sh
   ./gradlew :chronicles:high-five:boot:recordQuests "-Pquest.names=Q00010_.*" "-Pquest.plans=<before>"
   ```

6. **Compare the two folders.** The time in `summary.txt` always differs, so the command leaves it out:

   ```sh
   diff -r -I '^time: ' <before> chronicles/high-five/boot/build/quest-records
   ```

   Two plays on one tree are equal, so each difference comes from the change.

7. **Explain each difference** in one line: was, is, reason. A difference without a reason is a mistake.
8. **If the change adds a step, an item, a level, a class or an NPC, record once more without `quest.plans`:** the kept plan does not know
   it. Read the new lines.
9. **Test what the record does not see** ([the list](#what-the-record-does-not-see)), and break the script once to see the test fail.

### A change of what many quests share

Record a few quests of each kind the change can reach, not all of them, and compare `quests.txt`, which covers every quest. This set has
one or two of each kind: a short quest (3), a saga (70), two that help each other (118, 123), the title of another quest (146), a long one
(230), helpers and a daily quest (334, 454), one that remembers an item (421), one begun by an item (464), a clan (503), an instance (10286):

```sh
./gradlew :chronicles:high-five:boot:recordQuests "-Pquest.names=Q(00003|00070|00118|00123|00146|00230|00334|00421|00454|00464|00503|10286)_.*"
```

## When the API lacks something

1. Do not work around it in the script. A comment that explains why the script does something odd marks the place where the API is wrong.
2. Open an [issue](https://github.com/l2nx/nx-l2/issues) with the script and the place. A new method comes with the first script that needs it.

## Verification

- The run recorded every quest it was asked for. **A run that did not is red** and names them; the others are recorded all the same. Never
  hide its exit code in a script or a CI step: a comparison with half a record finds nothing.
- Every difference of the two folders has its line: was, is, reason.
- The tests of what the record does not see pass, and failed when the script was broken.

## Rollback

Revert the commit of the change. When it changes what the steps of a quest mean, the players who are on it keep the step they have: say in
the commit what becomes of them, for the change and for its revert.

## If something goes wrong

| What you see                                                     | Why                                                                                    | What to do                                                               |
| ---------------------------------------------------------------- | -------------------------------------------------------------------------------------- | ------------------------------------------------------------------------ |
| The run is red and names quests                                  | they were not recorded, the others were                                                | do not compare half a record; repeat the run for them                    |
| "is not recorded after 60 min"                                   | a quest is given up after an hour; the message names the move it was at                | look for links or kills without an end there                             |
| "no case gives or takes an item"                                 | the script deals in items, and no case came that far                                   | look at the plan: a step or an item is missing in it                     |
| "names a party in a way QuestSources does not know"              | the recorder cannot tell how the script chooses among a party, and would play it alone | teach `QuestSources` the call                                            |
| "its plan cannot be read"                                        | the kept folder has no plan of this quest                                              | record the quest before the change                                       |
| A note "no hit and no skill is answered by" with numbers of NPCs | the script listens to hits at them, and no case got an answer                          | test them: [What the record does not see](#what-the-record-does-not-see) |

Mistakes made with scripts before:

- **Two registrations for one link.** A link belongs to an NPC once: name all its steps in one `atStep(..)`.
- **A kill that counts later too.** The monster a player has called may die after the quest has moved on or back: name every step at
  which the kill is still paid for.
- **Progress outside a handler.** In a timer ask `quests.of(player, getClass())` with the player `World.getPlayer(id)` finds: the one of
  the click may have left and come back as another object.
- **The step goes back.** A task that can be repeated runs after the last step and sets an earlier one. Before `advanceTo`, ask whether the
  player can be further already, and let what they hold decide the reward.
- **A name that lies.** The skills "regeneration" of Antharas slow its recovery down. Look at the data before you describe a change.
- **Two calls for a trade.** Who takes and then gives has to think of the full bag alone. `items.exchange` does both sides or neither.
- **An event object in a timer.** Take the NPC and the player out of it first: `final Player player = talk.player();`.
- **A world object in a state class.** Keep `getObjectId()`; a test refuses the object.
- **`.htm` or `.html`.** The ending chooses the window: `.htm` is the quest window. Keep the names of the pages.
- **A condition asked in the turn, not at the death.** A raid of more than nine is answered player by player, up to seconds after the kill.
  Who was there and in the raid is settled by the choice of the credit (`byRaidOnly`), never by a question in the handler.
- **A table of rewards in a `HashMap`.** With rising bounds it is not walked in order, and some rewards never come: use a `TreeMap`.
- **A second change hidden in the first.** A bug found on the way gets a commit of its own, with what the player saw before and sees after it.

## What the record does not see

The recorder plays talks, links, double clicks on an item, kills, hits and skills cast at an NPC. It asks the script itself, and each case
begins at a point it makes: every step of the plan without the items of the quest and with them, and every point a player reaches from the
start.

- It writes down pages, messages, sounds, the quest log and the mark of the client, items, experience, place, progress and the NPCs that
  came. Of the NPC it writes down what the player hears it say, the skill it casts, its death and that it is gone.
- An answer by chance is the set of the answers of 64 draws, so the order in which a script draws does not matter.
- A hit is played at 100, 75, 35, 25 and 5 % of health, with each weapon among the items, each skill the script asks for and one it does not
  ask for.
- Where the script asks for it, the quest is also begun by a clan of the levels around the limit, at the stage of the Seed of Infinity it
  names, and by a clan that holds the fort or the castle.

Everything below needs a test. `ScriptPlay` and `QuestPlay` (`server`, test fixtures) play a script without a server; `Bag` stands for the
items of the one player of a test.

| Not in a record                                                                                | Checked by                                                                      |
| ---------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------- |
| timers: none runs in a case                                                                    | `play.pass(Duration)`: what runs, and nothing after the owner is gone           |
| hits by a summon, hits on an NPC the script has brought                                        | `play.attack(player, npc, bySummon)`                                            |
| the range in which an NPC attacks, the end of a way or a route                                 | `play.approach(..)`, `play.finishMove(npc)`, `play.finishRoute(npc)`            |
| what one NPC tells another, a fact of the world                                                | `play.hear(..)`, `play.happens(fact)`                                           |
| state of an NPC                                                                                | a second NPC of the kind and a respawn begin fresh                              |
| what an NPC says that the script has just brought, gestures, camera, lines on the screen       | a test of the script                                                            |
| a link with typed input                                                                        | a test that clicks with the input, as `ScriptLinksTest` does                    |
| the list of quests of an NPC, the limit of 40 quests, the full bag                             | `QuestWindowTest`, `quests.txt`                                                 |
| the rows of a quest in the database, the entry into the game, a quest the server does not know | `QuestLogTest`                                                                  |
| a quest given up in the log, a quest that exists in the log alone                              | `QuestLogTest`, `QuestProgressTest`                                             |
| the order of a sound among the other events, the date of a daily quest                         | `QuestProgressTest`                                                             |
| the orders of a game master                                                                    | `QuestEditsTest`                                                                |
| the order in which scripts react and spawn at the start                                        | `ScriptLoaderTest`, the started server                                          |
| a boss                                                                                         | a test of each phase: entry, begin, idle, death, restart in each status         |
| an instanced zone                                                                              | a test of the entry, each stage, the end, a kill outside                        |
| a shop or an event outside a quest                                                             | a test of the price, one adena less, a second click, a click outside the period |
