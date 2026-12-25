# Design

## 1. What the scripts are

| Script | In plain words | Remembers |
| --- | --- | --- |
| `ManorManager` | sells seeds and harvesters, buys crops and shows what the lords have planned | nothing |
| `FortressSiegeManager` | the merchant before a fortress who signs a clan up for its siege | nothing |
| `OracleTeleport` | the ways into the Dimensional Rift and to the Festival of Darkness, and back to where one came from | the NPC that led the player in |
| `SiegeGuards` | the guards of castles and fortresses do not wander, and who fights with neither sword nor pole keeps the place | nothing |

All: `Script` with `register(ScriptRegistration on)`, the services in the constructor, no `main`, the header and the authors of the file stay.
No loader names any of them. All NPCs, pages and lists named below exist in the data.

Whatever shares a package with a new script is judged by the rules of the new API. `SiegeGuards` lies in `ai/others` beside files that are
no scripts of its own, so it moves into `ai/others/SiegeGuards/` first. The other three have their folders.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `NpcHooks.manorMenu(Consumer<ManorRequest>)` | the player chose a line of the manor menu at the NPC; listens to `ON_NPC_MANOR_BYPASS` | `ManorManager` |
| `script.ManorRequest` | a record: `player`, `npc`, `number`, `target`, `nextPeriod`, taken from `OnNpcManorBypass` | `ManorManager` |
| `Talk.openNothingToSay()` | `data/html/npcdefault.htm`, the page of an NPC that has none of its own | `ManorManager` |

`target` of a `ManorRequest` is the `state` of the link: a castle, -1 for the one of the NPC, and for the request 9 the crop.

Everything else exists: `Items`, `Shops`, `Movements`, `NpcAi`, `CharacterValue`, `SoundPlayed`, `SevenSignsDungeon`, `QuestLog.startedBy`.

## 3. ManorManager

The 14 NPCs of the old list. `CastleManorManager` and `Shops` come through the constructor.

- **First talk:** the manor is off (`GameSettings.MANOR`): `openNothingToSay()`. A clan leader whose clan holds the castle of the NPC
  (`manor_id` of its parameters), unless a game master: `manager-lord.htm`. Everybody else: `manager.htm`.
- **Pages:** `manager-help-01.htm`, `-02`, `-03`.
- **The menu.** During the maintenance of the manor: the message `THE_MANOR_SYSTEM_IS_CURRENTLY_UNDER_MAINTENANCE` and nothing else. The castle
  is `target`, or that of the NPC for -1. Then by `number`:

| Number | Shows |
| --- | --- |
| 1 | `SeedsForSaleShown.of(player, castle)`; for another castle than its own the message `HERE_YOU_CAN_BUY_ONLY_SEEDS_OF_S1_MANOR` with its own |
| 2 | `CropsToSellShown.of(player, castle)` |
| 3 | `SeedProductionShown.of(castle, nextPeriod, false)` |
| 4 | `CropProcurementShown.of(castle, nextPeriod, false)` |
| 5 | `ManorBasicsShown.of(false)` |
| 6 | the shop with the list 300000 + the id of the NPC, `ShopTerms.MERCHANT` |
| 9 | `CropBuyersShown.of(target)`: here it is a crop |

Another number does nothing; the line it wrote to the log goes, since only a changed client can send one.

- With the manor off the page says "%npcname%:" and not the name of the NPC. It stays so.

## 4. FortressSiegeManager

The 21 NPCs of the old list. `FortSiegeManager` comes through the constructor. The pages are `FortressSiegeManager-NN.html`, by number below.

- **First talk:** a fortress without an owner: `FortressSiegeManager.html`; else 01 with `clanName`, the clan that owns it.
- **Pages:** 11, 13, 14, 15, 16.
- **`warInfo`:** 20 while no clan has signed up, else 21.
- **`register`** and **`cancel`:** the first line that holds decides.

| `register` | Page |
| --- | --- |
| no clan | 02 |
| the clan owns this fortress | 12, with `clanName` |
| no right `CASTLE_SIEGE` | 10 |
| the clan is below `getSiegeClanMinLevel()` | 04 |
| the clan holds the castle of the NPC, and the fortress is bound to a castle by contract (`getFortState()` is 2) | 18 |
| the clan holds another castle, and only the own territory may be attacked (`canRegisterJustTerritory()`) | 17 |
| the rebels come within 7,200 seconds (`getTimeTillRebelArmy()` from 1 to 7,200) | 19 |
| `getSiege().addAttacker(player, true)` answers 1, 2, 3 | 03, 07, 06 |
| it answers 4 | 05, after the message `YOUR_CLAN_HAS_BEEN_REGISTERED_TO_S1_S_FORTRESS_BATTLE` with the name of the fortress |

| `cancel` | Page |
| --- | --- |
| no clan | 02 |
| the clan owns this fortress | 12, with `clanName` |
| no right `CASTLE_SIEGE` | 10 |
| the clan is not signed up here (`checkIsRegistered`) | 09 |
| else `getSiege().removeAttacker(clan)` | 08 |

The first three lines are the same for both, so they are one method.

## 5. OracleTeleport

It remembers the NPC that led the player in: `CharacterValue.named("OracleTeleport", "gatekeeper")`, 0 for nobody, as `TeleportToRaceTrack` does.
One table gives each of the 64 NPCs of `TELEPORTERS` its place of `RETURN_LOCS`; the two lists of the old class belong together by position.

| Who | On | Does |
| --- | --- | --- |
| 11 priests of Dawn, 11 of Dusk (`TOWN_DAWN`, `TOWN_DUSK`) | talk | remembers, the sound `ItemSound.quest_accept`, to the Oracle of Dawn (-80157, 111344, -4901) or of Dusk (-81261, 86531, -5157), inside |
| 10 Festival Guides (`TEMPLE_PRIEST`) | `Dimensional` | to the rift, `oracle.htm` |
| | `Return` | back |
| 6 Rift Posts (`RIFT_POSTERS`) | `Return` | back |
| | `Festival` | `oracle1.htm`, always |
| 14 Dimensional Gate Keepers (31494 to 31507) | talk | the first that holds: below level 20 `1.htm` and forgets; more than 23 quests `1a.htm` and forgets; no Dimensional Fragment (7079) `3.htm`; else `4.htm` and forgets |
| | `5.htm` | remembers, to the rift, `5a.htm` |
| | `6.htm` | forgets, `6.htm` |
| 28 ziggurats (31095 to 31110, 31114 to 31125) | talk | the first that holds: below level 20 `ziggurat_lowlevel.htm`; more than 40 quests the message `YOU_HAVE_TOO_MANY_ONGOING_QUESTS`; no fragment `ziggurat_nofrag.htm`; not enough adena `ziggurat_noadena.htm`, all four forget; else `ziggurat.htm` |
| | `zigurratDimensional` | takes what the page names, remembers, the sound `ItemSound.quest_accept`, to the rift, `ziggurat_rift.htm` |

- The rift is (-114755, -179466, -6752). "Inside" is `SevenSignsDungeon.setInside(player, true)`. Quests are `QuestLog.startedBy(player).size()`.
- **Back:** to the place of the remembered NPC, which is then forgotten. A guide sets "inside" to false and shows no page; a post shows
  `rift_back.htm` and leaves "inside" as it is. For whom nobody is remembered, both send to one of the 64 places, each as likely as the others,
  set "inside" to false and show `rift_back_unknown.htm`.
- **The price** by level: 20 to 29 2,000 adena, to 39 4,500, to 49 8,000, to 59 12,500, to 69 18,000, from 70 24,500.
- Every place is in the open world: `movements.teleport(player, place, 0)`. A page is opened after the teleport.

What stays, odd as it is:

- `Festival` never leads to the Blood Offering: the old class looks for the id of an NPC where it has kept an index.
- `5.htm` itself is never shown, always `5a.htm`.
- Who returns from a Rift Post stays "inside", also in a town.

> 🤖 Machine decision, 2026-12-25: a number of the character, instead of the state of a quest that is none. The quest journal was told of each
> change and shows nothing of it. What the old class has stored is not carried over. Not validated by a human.

## 6. SiegeGuards

`spawn` of the 504 NPCs of the old lists: `ai.letWander(guard, false)`, and `movements.immobilize(guard)` unless the attack of its template is of
the type `SWORD` or `POLE`. The four lists stay as they are, with their comments: they say which castle or fortress a number belongs to.

The first call matters for the 21 monsters among them: the others are of classes that never wander by themselves. So it changes nothing that the
two commanders each of Giran (35148, 35149) and Oren (35190, 35191) are missing from the lists: they are of the class `Defender` and carry
swords. The lists stay without them.

## 7. What players notice

- **Who is in the rift or at an oracle during the update** returns to a random one of the 64 places, once.
- Nothing else.

## 8. How the old behaviour is kept

The recorder of the runbook plays quests only, so nothing is recorded here. The outcomes are read from the old class **before** it is replaced, and
the test of each script pins them with `ScriptPlay`. The old class stands in the worktree of the task until then; the tables above were read from
it, and where the two disagree the class is right and the task says so.

| Test | Pins |
| --- | --- |
| `ScriptsTest` | the new hook: who hears, what is told, nothing outside the scope; the page of `openNothingToSay` |
| `ManorManagerTest` | the four first talks; every number of the menu, with -1 and with another castle; maintenance |
| `FortressSiegeManagerTest` | every line of the two tables of §4 and that the first one decides; the three borders: clan level, 0, 7,200 and 7,201 seconds |
| `OracleTeleportTest` | all 64 ways back; each talk and link of the table; the borders of level, quests and adena; the way back of whom nobody is remembered |
| `SiegeGuardsTest` | one NPC of each attack type of the data: none wanders, who can move |

- **`ScriptPlay` is not changed.** It has no method for the new hook. Its tests hand the event to the listeners of the template of
  `play.npc(id)`, and `play.pass(Duration.ZERO)` afterwards shows that no handler failed.
- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`, as `PlainsOfLizardmanTest` does.
- **Each converted script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **The frozen lists** of `archunit-store` are not touched by a task: fewer violations than listed are allowed. A script that has only been moved
  is a new name on the list of the old scripts, so group 1 never goes out without task 3.1. The last group cleans the lists.

> 🤖 Machine decision, 2026-12-25: no new scene on the started server. Its start already checks that every NPC and page a registration names
> exists. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: no delta specs, since no rule of the game changes. Not validated by a human.

## 9. Cost on the world loop

- **The three that talk:** nothing until somebody clicks. A click costs a few look-ups. `register` before a fortress walks over the 21 fortresses, as
  today.
- **`SiegeGuards`:** two calls for a guard that appears, as today, and one more entry in the life of one that keeps its place. A siege brings
  its guards as before.
- **Nothing grows with the players online.**

## Open questions

None.
