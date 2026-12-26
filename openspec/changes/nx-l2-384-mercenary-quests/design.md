# Design

## 1. What the scripts are

| Script | In plain words | Remembers |
| --- | --- | --- |
| `Q00147_PathtoBecominganEliteMercenary` | a Mercenary Captain makes a player an Elite Mercenary for 10 enemies and a catapult of a territory war | its step |
| `Q00148_PathtoBecominganExaltedMercenary` | the next certificate, for 30 enemies and 2 catapults | its step |
| `Q00176_StepsForHonor` | Rapidus gives a cloak for 9, 18, 27 and 36 enemies slain in territory wars | its step |
| `SkillTransfer` | a healer of the third class gets Holy Pomanders, the price of a skill of another healer class | whether each class got them |

The quests: `Script` with `register(ScriptRegistration on)`, the services in the constructor, no `main`; the header and the authors of the file stay.

**Who counts:** `TerritoryWarSuperClass` moves the steps, as before. It asks for a `QuestState` by the simple name of the class of the quest, and
`Quests.define` registers the quest under that name. So it is not changed. The counters `kills` and `catapult` are its own; the quests do not
read them.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `territory.TerritoryWars` | a bean with `boolean isOn()`: `TerritoryWarManager.isTWInProgress()` | quest 176 |
| `QuestProgress.finishQuietly()` | the new name of `fail()`, which does just that: as `finish()`, without the sound of a finished quest | quests 147 and 148; `Q00457_LostAndFound`, the only caller today |

Everything else exists: `Quests.define` and `of`, `QuestStart.requires`, `offer`, `pages`, `link`, `accept`, `QuestRegistration.talk` and
`talkAfterwards`, `QuestProgress.advanceTo` and `finish`, `Items.has`, `give` and `takeAll`.

> 🤖 Machine decision, 2026-12-26: a bean in `territory`, instead of a call to `TerritoryWarManager`: a script takes services only, and the list
> of exceptions in `ScriptRules` does not grow. No service of today tells it, and `siege.CastlesAtWar` of another open change asks about one
> castle. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: `fail` is renamed, instead of a second method with the same body beside it or a certificate handed over under
> the name `fail`. The new name says what the method does in all three quests, as `advanceQuietlyTo` does beside `advanceTo`. Not validated by a
> human.

## 3. The two certificates (147 and 148)

Both begin at each of the nine Mercenary Captains (36481 to 36489), and any of them ends them. A captain of the list gives the start, the links
and the talks in one loop.

| | 147 | 148 |
| --- | --- | --- |
| Refused, in this order | the clan of the player holds a castle: `castle.htm` | the same; then neither an Elite Mercenary Certificate (13767) in the bag nor quest 147 completed: `exalted-00.htm` |
| Offer | `elite-01.htm` | with the certificate `exalted-01.htm`, without it `exalted-00a.htm` |
| A link that gives | `elite-02.htm`: one Ordinary Mercenary Certificate (13766) and the page; who has one reads `elite-02a.htm` | `exalted-00b.htm`: a new Elite Mercenary Certificate and the page; who has one by now only reads the page |
| Page between | `elite-03.htm` | `exalted-02.htm` |
| Yes | `elite-04.htm` | `exalted-03.htm` |
| Steps 1, 2, 3 | `elite-05.htm` | `exalted-04.htm` |
| Step 4 | takes all of 13766, gives one 13767, `finishQuietly`, `elite-06.htm` | takes all of 13767, gives one Top Elite Mercenary Certificate (13768), `finishQuietly`, `exalted-05.htm` |
| Completed | the common page | the common page |

- Step 2 is "the enemies are slain", step 3 "the catapults are destroyed", step 4 both. The steps get names.
- The certificates are no items of the quest (`items(...)`): the old classes registered none, and they stay with a player who gives the quest up.
- A page a link opens with a condition is not known at the start (spec 015, D13), so the tests open `elite-02.htm`, `elite-02a.htm`,
  `exalted-00a.htm`, `exalted-00b.htm` and `exalted-01.htm`.

> 🤖 Machine decision, 2026-12-26: two classes, instead of one course with a record for each: they share the captains and the refusal of a castle,
> and their beginnings differ. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: `exalted-00b.htm` opens again on a second click, instead of no answer: it is the page the player has before them,
> so they see no difference, and `Offer.link` always answers with a page. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the conditions of the start stand in `requires`, here and in quest 176, as the runbook has it for every quest,
> instead of a refusal handed out as the page of the offer, which would be asked only once, as today. What differs is in §7. Not validated by a
> human.

## 4. Steps for Honor (176)

Rapidus (36479). From level 80 on, below it `36479-02.html`; offer `36479-03.html`, yes `36479-04.html`; completed `36479-01.html`
(`talkAfterwards`).

While a territory war is on, he says `36479-05.html` at every step and nothing moves on. Otherwise:

| Step | The player | Page | Then |
| --- | --- | --- | --- |
| 1, 3, 5, 7 | has to slay 9, 18, 27, 36 enemies | `-06`, `-08`, `-10`, `-12` | - |
| 2, 4, 6 | has slain them | `-07`, `-09`, `-11` | `advanceTo` the next step, with its sound |
| 8 | has slain the last ones | `-13` | one Sealed Ancient Cloak (14603), `finish()` with its sound |

The question about the war stands once, before the step is looked at. The order of the last row stays: the cloak, the end, the page.

## 5. SkillTransfer becomes HolyPomanders

What it does is a rule of the classes: a healer of the third class has pomanders, one for each skill of another healer class it may learn. So it
is a class of the slice `subclass`, beside `ClassTransfers` and `Subclasses`: `HolyPomanders`, a bean and a `PlayerLifecycle`. It takes `Items`
and `SkillLearning` in its constructor.

| Class | Item | Count | Stored as |
| --- | --- | --- | --- |
| Cardinal | 15307 | 1 | `SkillTransfer`, `givenToCardinal` |
| Eva's Saint | 15308 | 1 | `SkillTransfer`, `givenToEvaSaint` |
| Shillien Saint | 15309 | 4 | `SkillTransfer`, `givenToShillienSaint` |

One table by `PlayerClass`; a class that is not in it is no concern of any of the three:

| Method | Called by | Does |
| --- | --- | --- |
| `classChanged(Player)` | `PlayerLifecycles`: after a class transfer, a new subclass and a change of the class in play | the class in play has not got its pomanders yet: they are marked as given and given, with the line of an item received (`Items.give`) |
| `static takeBack(Player, PlayerClass)` | `Subclasses.replace`, in the place of the event `OnPlayerProfessionCancel`, before anything changes | the pomanders of the class that is replaced are taken without a word (`DESTROY`), and the mark goes |
| `entered(Player)` | `PlayerLifecycles`: the entry of a character | the check below; nothing for a character without a client (`isInOfflineMode`) |

`classChanged` is told by the same three ways as the event `OnPlayerProfessionChange` the script heard, a moment earlier in the same step of the
world, and like the event not for a class that is put right while the character is being read. A character restored after a restart to sell or play
on enters without a client: it is checked when its player comes back, as today.

**The check** runs, as today, only with `l2nx.skill.check.enabled`, and for a game master only with `game-masters`. It starts with the count
of the class and subtracts the pomanders in the bag. Then it subtracts one for each learned skill of the transfer tree of the class (`SkillLearning.transferSkills`),
in the order of the learned skills:

- From the first skill below zero on, each one is written to the audit log and told to the game masters, in the words of today; with `takes-away`
  the skill is forgotten.
- What is left above zero is given: `ItemTransfers.give` with `COMPENSATE`, without a line, as today.

**What goes:** `SkillTransfer` with its folder. On the merged tree (tasks, group 4) goes what only it used: the event `OnPlayerProfessionCancel` with
its `EventType`, which nobody tells any more, and `setPlayerProfessionChangeId` and `setPlayerProfessionCancelId` of the old `Quest`.
`OnPlayerProfessionChange` stays, `ClassMaster` hears it.

> 🤖 Machine decision, 2026-12-26: into `subclass`, instead of `skill`, where the setting and the trainers' rules lie: `HolyPomanders` needs the
> stored values of `script`, and `script` reaches `skill` already through other modules, so it would close a circle. No module depends on
> `subclass`. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: a slice and not a script on the API: a script may neither write to the audit log nor talk to the game masters,
> and one call and the hooks every slice has say more than events. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the marks stay a `CharacterValue` under the old names, instead of columns of the slice (spec 015, D7): the
> characters keep what is stored, and the schema does not change for three yes-or-no marks. `Hellbound` keeps its numbers the same way. Not
> validated by a human.

> 🤖 Machine decision, 2026-12-26: a direct call for the class that is replaced, instead of `PlayerLifecycle.classRemoved`: that one gets the
> index when the class behind it is gone already. Not validated by a human.

## 6. How the old behaviour is kept

**The quests are recorded** (`docs/runbooks/script-conversion.md`): all three in one run on the tree before their conversion, the same cases on the
merged tree, and each difference gets its line. A recording starts a whole server, so it belongs to the last group and not to a task. The recorder
kills no players and knows no territory war; the tests pin that:

| Test | Pins |
| --- | --- |
| `Q00147_PathtoBecominganEliteMercenaryTest` | the castle; one Ordinary Certificate, and none for who has one; steps 1 to 3 and 4; what is taken and given; no sound at the end; the same at the first and the last captain |
| `Q00148_PathtoBecominganExaltedMercenaryTest` | the two refusals in their order; the offer with and without a certificate; a new one is given once; step 4; no sound at the end |
| `Q00176_StepsForHonorTest` | level 79 and 80; each of the eight steps in peace; each of them in a war: one page, the step stays, no cloak; the thanks afterwards |
| `WarQuestStepsTest` | the unchanged `TerritoryWarSuperClass` moves the three converted quests: 147 by ten enemies and a catapult in both orders, 148 by thirty and two once 147 is completed, 176 by nine |
| `HolyPomandersTest` | for each of the three classes: given once, taken back, given again; a class without pomanders; the check with 0, 1 and all pomanders gone, a skill for each, one skill too many with and without `takes-away`; the setting off; a game master with and without `game-masters`; nothing for a character without a client; the three stored names |
| `PlayerLoadTest` | the replacing of a subclass asks `HolyPomanders.takeBack` for the old class before the new one is in |

- The quests are played with `ScriptPlay` and `Bag`; a second quest of the same test comes in through `ScriptPlay.register`. **`ScriptPlay` is not
  changed.**
- `TerritoryWars` and `finishQuietly` are one line each and are played by the tests of the quests; they get no test of their own.
- `SkillTransfer` is no quest and is not recorded: its outcomes are read from the old class before it goes. The scene of the pomanders on the started
  server (`CombatScenes`) stays; it tells the login by the event, so its helper calls the new check instead, for a healer with a client (task 4.3).
- **Each converted script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **The frozen lists** of `archunit-store` are not touched by a task: fewer violations than listed are allowed. The last group cleans the lists.

> 🤖 Machine decision, 2026-12-26: no delta specs, since no rule of the game changes. Not validated by a human.

## 7. What players notice

Next to nothing:

- What the script API changes in every quest (runbook, "What the API itself changes"). Here: the conditions of the start are asked again at each
  page and at the yes. No order of the pages breaks by it: each page leads on for whoever still meets what the first talk asked. Who no longer
  does, since their clan has taken a castle between two clicks, they fell below level 80, or they lost the certificate without having completed
  quest 147, reads the refusal there.
- Of the pomanders nothing: the check runs at the end of the entry and not one step of the world later, which nobody can tell apart.

## 8. Cost on the world loop

- **The quests:** a talk or a click costs what it does today; no timers, no state outside the progress.
- **`HolyPomanders`:** a look into a table at each class change and each entry. For the three healer classes an entry also costs one walk over the
  learned skills and the bag, as today.
- **Nothing grows with the players online.**

## Open questions

None.
