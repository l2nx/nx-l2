# Design

## 1. What the script is

| Script | In plain words | Remembers |
| --- | --- | --- |
| `TerritoryWarQuests` | the quests a fighter of the territory war has without asking for them: one for its territory, five to protect what the enemy strikes, five to slay enemies by their class. And what the fall of the NPCs of a territory brings, and the ward brought to an outpost | of each protected NPC, whether its fighters have been called; of each hunt the number drawn, the count and the day of the reward, stored with the character |

Every other week the clans that hold a castle, and the clans and mercenaries that have registered for one of the nine territories, fight for two hours. Who may fight is `TerritoryFighters.admit` (level 40, second class transfer), and for which
territory a player fights is asked of `TerritoryWarManager` each time. The script keeps no list of them.

It is a `Script` with `register(ScriptRegistration on)` and the services `TerritoryWars` and `Quests` in the constructor. It has no timer. It stands in `quests/TerritoryWarScripts` and takes header and authors of `TerritoryWarSuperClass`.

**One class with rows.** The nineteen quests are rows of three tables in it (§3). No page and no link names any of them, no NPC gives them, and no other script asks for one by its class. What they need of a class is a name and a number for the
log, and that is two columns.

> 🤖 Machine decision, 2027-01-02: one script with three tables, instead of nineteen small classes over a shared component, as quests with a common course have it elsewhere: those have pages, and a page names its script. Here each class would
> register nothing. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: the ward at the outpost stays in this script, instead of one of its own: it is one line here, and the work is done by `TerritoryWars`. Not validated by a human.

## 2. What the common code gets

**`territory.TerritoryWars`**, the bean with `isOn()`. `victors` is worked out here from `territoryOf`; every other method hands over to `TerritoryWarManager`, where the war lives:

| Method | What |
| --- | --- |
| `int territoryOf(Player player)` | 81 to 89, 0 for who does not fight: `getRegisteredTerritoryId` |
| `List<Player> fighters()` | everybody in the game who fights, each once: the clans with a castle, the registered clans, the mercenaries; only whose `territoryOf` is not 0 |
| `List<Player> everybodyInTheGame()` | also who fights no more, or never did |
| `List<Npc> standingNpcs(int territory)` | the NPCs of the territory that have come and have not fallen |
| `List<Player> victors(Creature killer, int beaten)` | who gets the credit when somebody or something of the territory `beaten` falls: of the party of the player behind the killer, everyone within 2,000 of the killer (`LocationUtil.checkIfInRange`, without the height); without a party that player, at any distance from a servitor. Each of them fights for another territory than the beaten one |
| `boolean isVictory(Creature killer, Player fallen)` | whether the fall of a player counts (§5) |
| `void givePoint(Player player, WarPoint point)` | one point of this kind for the territory the player fights for |
| `void countFallen(Player killer, Npc fallen, int territory)` | an NPC of this territory has fallen and does not come back in this war: one more for the territory of the killer, when it fights for another one. The badges of all its fighters count them |
| `void breakCatapult(int territory)` | `territoryCatapultDestroyed`: the NPCs in the castle go, and its gates open unless it has a siege of its own. Only while the war is on (§6) |
| `void announce(ViewEvent line, int exp, int sp)` | `announceToParticipants`: the line for everybody of the clans that take part and for the mercenaries, the experience for the `fighters` |
| `void bringWardHome(Player carrier, Npc outpost)` | §7 |

**`TerritoryWarManager`:**

- It publishes the facts **`territory.TerritoryWarBegan`** and **`territory.TerritoryWarEnded`** (`WorldFact`s without a value) where it called `setOnEnterWorld` of the script, after `isTWInProgress` has changed. A war taken up after a restart
  begins too, and one whose end the server missed ends without having begun.
- `announceToParticipants` sends the line to all in one pass, as every line for a crowd, to each once in whatever way they take part. The experience goes to the fighters in turns: a piece of `MassWork` (`Kind.CROWD`) for each, before they die or
  leave at the latest.
- `standingNpcs(int territoryId)`: those of the town, the fort and the castle that have come and have not fallen.
- `givePoint(Player, WarPoint)` takes the place of `giveTWPoint(Player, int, int)` with its numbers 1 to 6 and of `giveTWQuestPoint`. Two uses are not of the script: `TerritoryWard.activate` gives the point for a ward of another territory than
  that of the carrier, and the count of the minutes one to each who fights.
- `isEnemyField(Player, int residenceId)`: a war is on, and the player fights for another territory than that of the castle or the fort. Asked for a ward, a catapult and a Supplies Safe.
- The constant with the name of the script goes, and so does the question to `ScriptManager`.

**`clan.ClanMembershipChanged(Player player)`** is a `WorldFact`: a player in the game has joined a clan or is a member of theirs no more, by leaving, by expulsion or by its end.

**`WorldLoader`** calls `takeUp()` right after the old scripts are loaded, before `scripts.start()`: the moment at which the old script called it. `takeUp` logs the date of the war, which the script logged.

**`quest.Quests`:**

| Method | What |
| --- | --- |
| `defineForTheLog(String name, int questId)` | a quest of the client's log that no NPC gives: known by its name and its number, without pages, talks, kills and items. Only the script ends it |
| `defineAbandonable(String name, int questId)` | the same, but the player may give it up, and its progress goes with it |
| `byName(Player player, String quest)` | as `of(Player, Class)`, by the name; the one with a class calls it |

**`quest.QuestProgress`:**

| Method | What |
| --- | --- |
| `startUnasked()` | begins the quest at step 1 without the word of the player and without a sound, whatever its state was. Nothing for a started one |
| `startForNow()` | the same, and it is not stored that it has begun: whoever leaves the game does not have it when they come back. `setState(STARTED, false)` and `setCond(1)` of today, which store the number of the step alone |

**`world.combat.CreatureDied(Creature creature, Creature killer)`** becomes a `WorldFact`, so that `on.happened` takes it; nothing else of it changes. It is published once for each death, as soon as nothing can refuse it any more and before it costs
anything, for a player in the same call in which `Playable.die` asked the old list. The same deaths are told: a lost duel and a lost match of the Olympiad are none, and a servitor that falls is no player. The killer is the one that struck, a
servitor too; `null` for nobody. The old event `ON_CREATURE_DEATH` and those who listen to it (the events of players, `RestartPoints`, the hooks of NPCs and summons) are not touched.

> 🤖 Machine decision, 2027-01-02: facts, instead of a call to the script by its name: castle sieges, seeds and nightfall are told to the scripts the same way. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: `CreatureDied` is told to the scripts, instead of a second fact for players alone, or of a hook `on.players().died(..)` on the old event `ON_CREATURE_DEATH`: `KrateiCube` and `UndergroundColiseum` count their
> deaths by it already, and the old event comes before the death is certain, and for who is dead already as well. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: `WorldLoader` takes up the wars, instead of `whenLoaded` of the script: the war is a part of the server, and it is planned whether or not its quests are there. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: the experience goes in turns, although the old class did not do so: a war has thousands of fighters, and no pass may take longer than 50 ms. What it took in the old class was not measured. Not validated by a human.

Everything else exists: `on.npc(..).attack`, `.kill`, `.skillSeen`, `on.players().entered`, `on.happened`, `on.runInTurn(hook, player, piece)`, `Quests.rewardExperience`, `QuestProgress` (`isStarted`, `isCompleted`, `isAtStep`, `get`, `set`,
`advanceQuietlyTo`, `finishQuietly`, `drop`), `QuestCounter`, `ScriptState`, `CharacterValue`; without a service, as other converted scripts call them: `ClockBridge.random`, `ClockBridge.wallClock`, `Player.tell` with `ScreenLineShown`.

## 3. The tables

**The territories.** One row for each, with its quest "For the Sake of the Territory":

| Territory | Name of the quest | Number | Catapult | Military leader | Religious leader | Economic leader | Supplies Safe | Guards | Line |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 81 Gludio | `Q00717_ForTheSakeOfTheTerritoryGludio` | 717 | 36499 | 36508 | 36510 | 36513 | 36591 | 36509, 36511, 36512 | `THE_CATAPULT_OF_GLUDIO_HAS_BEEN_DESTROYED` |
| 82 Dion | `Q00718_ForTheSakeOfTheTerritoryDion` | 718 | 36500 | 36514 | 36516 | 36519 | 36592 | 36515, 36517, 36518 | `.._DION_..` |
| 83 Giran | `Q00719_ForTheSakeOfTheTerritoryGiran` | 719 | 36501 | 36520 | 36522 | 36525 | 36593 | 36521, 36523, 36524 | `.._GIRAN_..` |
| 84 Oren | `Q00720_ForTheSakeOfTheTerritoryOren` | 720 | 36502 | 36526 | 36528 | 36531 | 36594 | 36527, 36529, 36530 | `.._OREN_..` |
| 85 Aden | `Q00721_ForTheSakeOfTheTerritoryAden` | 721 | 36503 | 36532 | 36534 | 36537 | 36595 | 36533, 36535, 36536 | `.._ADEN_..` |
| 86 Innadril | `Q00722_ForTheSakeOfTheTerritoryInnadril` | 722 | 36504 | 36538 | 36540 | 36543 | 36596 | 36539, 36541, 36542 | `.._INNADRIL_..` |
| 87 Goddard | `Q00723_ForTheSakeOfTheTerritoryGoddard` | 723 | 36505 | 36544 | 36546 | 36549 | 36597 | 36545, 36547, 36548 | `.._GODDARD_..` |
| 88 Rune | `Q00724_ForTheSakeOfTheTerritoryRune` | 724 | 36506 | 36550 | 36552 | 36555 | 36598 | 36551, 36553, 36554 | `.._RUNE_..` |
| 89 Schuttgart | `Q00725_ForTheSakeOfTheTerritorySchuttgart` | 725 | 36507 | 36556 | 36558 | 36561 | 36599 | 36557, 36559, 36560 | `.._SCHUTTGART_..` |

The catapult, the religious and the economic leader and one kind of guard stand in the fort of each territory, a military leader and a Supplies Safe in the castle (`Territories.xml`): the journal of the client names all five as goals in each
territory. Both stand where an attacker is who has broken the outer gate: the leader behind that gate, the safe before the next one. Only the castle of Rune has guards beside them.

> 🤖 Machine decision, 2027-01-02: the places of the military leader and the safe in the eight castles other than Rune follow the ones in Rune: behind the outer gate and before the inner one. The client names no places. Not validated by a human.

The catapults and the Supplies Safes are NPCs of the type `TerritoryStructure`, a `Monster` with a rule of damage: only who fights for another territory hurts them, by a blow, a skill or a servitor, and only while a war is on. A lethal strike asks that rule as every blow does (`Lethal`), and a game master whose `//kill` it refuses is told so, for a ward too. They open no page (`talkable="false"`) and take the multipliers of a monster (`l2nx.npc.multipliers.monster`).

**What is protected.** One row for each quest, and which column of the table above it means:

| Name of the quest | Number | Protects |
| --- | --- | --- |
| `Q00729_ProtectTheTerritoryCatapult` | 729 | the catapult |
| `Q00730_ProtectTheSuppliesSafe` | 730 | the Supplies Safe |
| `Q00731_ProtectTheMilitaryAssociationLeader` | 731 | the military leader |
| `Q00732_ProtectTheReligiousAssociationLeader` | 732 | the religious leader |
| `Q00733_ProtectTheEconomicAssociationLeader` | 733 | the economic leader |

**Who is hunted.** One row for each quest. A class stands for the third class that follows it as well:

| Name of the quest | Number | Classes | Enemies | Line of a kill | Line of the last one |
| --- | --- | --- | --- | --- | --- |
| `Q00734_PierceThroughAShield` | 734 | Paladin, Dark Avenger, Temple Knight, Shillien Knight | 10 to 15 | `YOU_HAVE_DEFEATED_S2_OF_S1_KNIGHTS` | `YOU_WEAKENED_THE_ENEMY_S_DEFENSE` |
| `Q00735_MakeSpearsDull` | 735 | Gladiator, Warlord, Treasure Hunter, Hawkeye, Swordsinger, Plains Walker, Silver Ranger, Bladedancer, Abyss Walker, Phantom Ranger, Destroyer, Tyrant, Bounty Hunter, Berserker, both Soulbreakers, Arbalester, Inspector | 15 to 20 | `YOU_HAVE_DEFEATED_S2_OF_S1_WARRIORS_AND_ROGUES` | `YOU_WEAKENED_THE_ENEMY_S_ATTACK` |
| `Q00736_WeakenTheMagic` | 736 | Sorcerer, Necromancer, Warlock, Spellsinger, Elemental Summoner, Spellhowler, Phantom Summoner | 10 to 15 | `YOU_HAVE_DEFEATED_S2_OF_S1_ENEMIES` | `YOU_WEAKENED_THE_ENEMY_S_MAGIC` |
| `Q00737_DenyBlessings` | 737 | Bishop, Prophet, Elder, Shillien Elder, Warcryer | 3 to 8 | `YOU_HAVE_DEFEATED_S2_OF_S1_HEALERS_AND_BUFFERS` | `YOU_HAVE_WEAKENED_THE_ENEMY_S_SUPPORT` |
| `Q00738_DestroyKeyTargets` | 738 | Overlord, Warsmith | 3 to 8 | `YOU_HAVE_DEFEATED_S2_OF_S1_WARSMITHS_AND_OVERLORDS` | `YOU_DESTROYED_THE_ENEMY_S_PROFESSIONALS` |

These are all 36 second classes, each once (`PlayerClass.equalsOrChildOf`). All lines stand on the screen for 10 seconds.

The names of the quests are stored with the characters and never change. The row of a hunt also holds what is stored with the character outside the quest, by `CharacterValue.named("TerritoryWar", ..)`: the number drawn (`"enemies734"` to `"enemies738"`), the count (`"slain734"` to `"slain738"`) and the day of its reward (`"rewardedOn734"` to `"rewardedOn738"`, as the old class named them).

## 4. A war begins, somebody comes late, it ends

**It begins** (`TerritoryWarBegan`). The script takes `wars.fighters()` in one pass and gives each its quest in a piece of its own (`on.runInTurn(hook, fighter, ..)`): `startForNow` of the quest of the territory the fighter fights for at that
moment, nothing for who no longer does. The client shows the quest in its log and marks it. Nothing is said, no sound is played.

**Who enters the game** while a war is on gets the same, also after a restart, and the quests to protect what has been struck in that territory and still stands.

**Who joins or leaves a clan** in a war (`ClanMembershipChanged`): the nine quests for a territory and the five to protect something end, and the player gets those of the side they are on now, as at an entry. The hunts stay.

**It ends** (`TerritoryWarEnded`). Everybody in the game, each in a piece, since who has such a quest may fight no more, for example with a subclass below level 40: those of the nine quests for a territory and of the five to protect something that are started end by `finishQuietly`. They bring nothing by themselves: the
badges are paid by the Territory Managers, for the points. A hunt goes on: its number of enemies waits for the next war.

**A hunt can be given up** in the log of the client, so that it takes no place there among the quests a character may have. The number drawn and the count stay with the character, and the next enemy of that class brings the hunt back with both. The quests that end with the war are not given up: the client is told that they go on.

| Who | Has |
| --- | --- |
| leaves the game and comes back in the war | the quest of the territory and those to protect what is under attack; the hunts as they were |
| leaves the game and comes back after the war | the hunts |
| gives a hunt up | the hunt again with the next enemy of its class, with its numbers |
| leaves the clan or the registered side in the war | no point and no enemy from then on. Who leaves the clan loses the quests of its side at once, anybody else at the end of the war. The hunts stay |
| joins a clan that fights in the war | points, enemies, the quest of the territory and those to protect what is under attack, at once |

**A restart in a war.** What is stored: the hunts, their numbers, the points, the day of a reward, the fallen NPCs of each territory and its broken catapult. `takeUp` goes on with the war a second after the start and tells `TerritoryWarBegan`.
The NPCs of the territories that had not fallen stand there anew and whole, so the first blow at each calls its fighters again. One that had fallen, the catapult as well as a leader, a Supplies Safe or a guard, does not come back in this war.
Where the catapult had fallen before the restart, the castle is open from the start.

> 🤖 Machine decision, 2027-01-02: at the end all fourteen quests are looked at, since a fighter may have changed the side in the war. Not validated by a human.

## 5. A player dies

`CreatureDied` counts while the war is on (`wars.isOn()`), when a player has fallen who is level 61 or higher and fights for a territory, by a player or a servitor (`killer.controller()`), unless the killer is the fallen one itself, and when it is a victory (`wars.isVictory`): the player behind the killer fights for another territory and is not of the party of the fallen one, and the
rules for a victory in PvP (`l2nx.pvp.anti-feed`) count it. Then:

1. **The point** `PLAYER_KILL` goes by `givePoint` to each of `wars.victors(<the player behind the killer>, <territory of the fallen>)`.
2. **The enemy** is credited to each of `wars.victors(killer, <territory of the fallen>)`: the same players, but for a kill by a servitor, where the 2,000 are measured from the servitor, as today. The player behind the killer, when credited, counts an enemy in its quests of the mercenaries:

   | Quest | At step | Enemies | Then |
   | --- | --- | --- | --- |
   | 147, until it is completed | 1 or 3 | 10 | 2 or 4 |
   | 148, when 147 is completed | 1 or 3 | 30 | 2 or 4 |
   | 176 | 1, 3, 5, 7 | 9, 18, 27, 36 | the next step, and the count begins anew |

   The counter is `kills` in each of them, the steps move by `advanceQuietlyTo`.
3. **Each one credited** counts the enemy in the hunt of the class the fallen one plays, unless that hunt has given its reward on the same day of the server:
   - A hunt that is not in the log begins (`startUnasked`). Where no number of enemies is stored, it is drawn, each from the fewest to the most of its row as likely as the others.
   - Below the number: the line of a kill, with the number first and the slain second.
   - At the number: the day is noted, `givePoint` of the kind `QUEST`, `rewardExperience` of 534,000 and 51,000 SP, the number and the count are cleared, the hunt is over without a sound and can begin again (`drop`), and the line of the last one.

The day is the year times 1,000 plus the day of the year, by `ClockBridge.wallClock`. It ends at midnight.

> 🤖 Machine decision, 2027-01-02: who the fallen one is, is asked at the death, instead of being noted at the begin of the war or at the entry. Nothing has to be kept for thousands of players, and the quest counts who has
> really fallen. Not validated by a human.

## 6. An NPC of a territory

**The first blow** in its life that hurts it, by a player or a servitor, at one of the five protected kinds, told while the war is on and the NPC stands: every fighter of its territory (`wars.fighters()` with this `territoryOf`) gets the quest to protect it, `startForNow`, each in a piece of its own, unless they have changed the side by then; nothing
for who has it already. Who comes to the territory after the blow gets it then, as long as the NPC stands (§4). Nothing is said. `ScriptState` on the NPC remembers the blow, so healing it and striking it again calls nobody.

**Its kill,** 2.5 seconds after the death as every kill a script hears of:

| Who has fallen | What happens, in this order |
| --- | --- |
| the catapult | `breakCatapult`, when the war is still on; the point `CATAPULT_KILL` to each of `victors(killer, <its territory>)`; `announce` with the line of the row, 135,000 experience and 13,500 SP; the killer, when it fights for another territory, counts a catapult in its quest of the mercenaries; `countFallen` |
| one of the three leaders or the Supplies Safe | the point `NPC_KILL` to each of `victors(killer, <its territory>)`; `countFallen` |
| a guard | `countFallen` |

`countFallen` also notes the NPC itself: it does not come again in this war, after a restart neither (§4).

The killer is the player of the kill (`Kill.player`), also when a servitor has struck.

A catapult falls only in a war (§3), so its fall counts by the time of its death, also when the kill is told after the end: points, experience, the quests of the mercenaries and the badges. Only the gates of the castle, which the end has shut, stay shut.

A catapult counts for quest 147, until it is completed, and for 148 after that (`catapult`): at step 1 or 2, one of them for 147 and two for 148, then step 3 or 4.

The quests to protect something have no other end than that of the war, whether their NPC lives or not.

## 7. The outpost

An outpost (36590) sees the skill Ward Transport (847) that is meant for it: `wars.bringWardHome(caster, outpost)`. In this order:

1. Who fights for nobody by now reads `INVALID_TARGET`.
2. Nothing when the outpost is not that of the territory of the carrier, or the player carries no ward.
3. A ward the territory of the carrier still owns, because whoever struck it down has not brought it home, stands at its place there again.
4. Every other ward goes to the territory of the carrier (`addTerritoryWard`, with the announcement), belongs to its castle from then on, and the territory has one captured ward more.

The body is that of the old script, in `TerritoryWarManager`. Step 3 is there already, in `dropCombatFlag`: both call one private method.

**Not taken over:** the answer to Outpost Demolition (845). The skill removes the outpost by its own effect (`OutpostDestroy`) before any script sees it, and only the leader of a clan with a castle has it.

## 8. What the tutorial can use

`Q00255_Tutorial` keeps marks of its own for the same war and is not touched. When it is converted:

- `TerritoryWars.territoryOf` and `isOn` are its `getDominionSiegeID` and `getDominionWarState`;
- the number of the quest of a territory, which is the number of the mark, is 636 plus the territory;
- `TerritoryWarBegan` and `TerritoryWarEnded` tell the moment, where it looks at each entry into the game today;
- `Quests.byName(player, <name>)` tells whether the player has one of the nineteen quests, in place of its own notes of them.

## 9. The rules of the war

What a player can rely on, each pinned by a test:

- An enemy counts as what they are when they fall: level, class and territory are asked at the death (§5).
- The quests for a territory and to protect something end with the war, also for who has changed the side in it (§4).
- A catapult and a Supplies Safe are hurt by who fights for another territory, in a war, and a lethal strike follows the same rule (§3).
- The experience of a war goes to who may fight in it (`TerritoryFighters.admit`), and everybody who takes part is told and rewarded once, in whatever way they take part.
- A death counts when an enemy of the fallen one has struck who is not of its party, and by the rules for every other victory in PvP (§5).
- A hunt goes on until its last enemy: given up, it leaves the log, and its number and its count wait for the next enemy of that class (§4).
- The quests for a territory and to protect something are ended by their script alone.
- A mercenary needs a catapult of another territory, for 147 and 148 alike.
- What falls in the war counts, also in its last moments. After its end no blow begins a quest and no gate opens (§6).
- The experience for a catapult or a captured ward comes in turns, as a rule within a fraction of a second.

> 🤖 Machine decision, 2027-01-02: who fights for nobody does not hurt a catapult, as it does not hurt a ward: who may take part in the war is told by the Mercenary Captains. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: the quests for a territory and to protect something end with the word of the script alone, a hunt can be given up: the first go with the war, a hunt has no such end. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: the number and the count of a hunt are a `CharacterValue`, as the day of its reward, instead of counters of the quest, which go with it. Not validated by a human.

## 10. How the old behaviour is kept

The recorder of the runbook kills no players and knows no war. So the outcomes are read from the old class **before** it is replaced, and the tests pin them with `ScriptPlay`, `PlayerPlay.enter`, `ScriptPlay.happens` and a `TerritoryWars` over a
mocked `TerritoryWarManager`. The rules of the war are those of §9; what this design leaves open, the class answers.

| Test | Pins |
| --- | --- |
| `TerritoryWarManagerTest` | each fact once, with `isTWInProgress` as it is then; at the begin, at the end, after a restart in the war and for an end that was missed; `fighters`: a clan with a castle, a registered clan, a mercenary, one who is both, one below level 40; `givePoint`, each kind; `countFallen` for the own and another territory; `bringWardHome` row by row; the experience in turns (`BusyMassWork`), before a player leaves, for who may fight, and the line for all at once, to each once; `isEnemyField`; the point for a minute |
| `TerritoryWarsTest` | `victors`: alone, also far from the servitor; the own side, nobody's side; a killer who does not fight and a party that does; 2,000 from the killer and beyond, from a servitor too; another instance |
| `QuestProgressTest` | `startUnasked` and `startForNow` from a fresh, a completed and a started quest; no sound; what is stored of each, read from the rows; only the script ends a quest of the log |
| `TerritoryStructureTest`, `HostilityTest` | who hurts a catapult, and whom a click attacks |
| `LethalTest` | a lethal strike asks the rule of its target |
| `AdminKillTest` | `//kill` and the button of the menu strike, or tell of the refusal |
| `NpcTemplateTypeTest`, `NpcMultipliersSettingsTest` | the structures of the territories open no page and count among the monsters |
| `TerritoryWarQuestsTest` | **tables:** all nineteen names and numbers; each NPC with its row; every class of the second and third transfer in exactly one hunt. **Course:** each fighter in its turn; who leaves before the turn; the entry in a war and in peace, and before and after a first blow; who joins and who leaves a clan; the end, also for who has changed the side or fights no more; what stays of a hunt, also of one given up; a second war in one session. **Deaths:** every row of §5; level 60 and 61; the own side, a fallen one without a side, a killer of the own side or of none, alone and in a party that fights; a fallen one of the party of the killer; one that died just before, with `anti-feed`; a war that is over; an NPC, nobody and the fallen one itself as the killer; an NPC and a servitor that fall; the party near, far and of the own side; a servitor as the killer, with a member near it and far from its owner, who gets the enemy and no point; the fewest and the most of each draw; the last kill and the one before; the same day, midnight; the class at the death. **NPCs:** each of the five kinds calls its own territory only, in turns, once, also after it was healed; each row of the table of kills with the order of the calls; a blow that is told after the end, and a fall, which counts and opens no gate. **Outpost:** 847 meant for it, meant for another one, and another skill |
| `WarQuestStepsTest` | its cases of today: 147, 148 and 176 by deaths and catapults, now through the new script |
| `QuestLogTest` | the case of the list that goes, goes with it |
| `SiegeScenes`, `WarOfTheTerritories` | on the started server: two castles, a war at its hour, a catapult that only the enemy hurts, a real death, the end; and the begin, the first blow, the fall of a catapult and the end with 300 fighters in one place, no pass over 50 ms |

- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`.
- **The script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **The frozen lists** of `archunit-store` are not touched by a task: fewer violations than listed are allowed. The last group cleans them.

> 🤖 Machine decision, 2027-01-02: no delta specs: no living spec describes these quests, and what a player notices stands in §9. Not validated by a human.

## 11. Cost on the world loop

| When | In one pass | In turns |
| --- | --- | --- |
| a war begins | the list of the fighters: one look at each online member of the clans that fight and at each mercenary | one piece for each fighter: a quest and three packets, and a look at the NPCs of its territory |
| a war ends | the list of the players in the game | one piece for each: fourteen looks into its quests |
| the first blow at a protected NPC, five times at most for a territory and a war | the same list, and which of them fight for the territory | one piece for each of them |
| a catapult falls or a ward is captured | the line to all who are told, encoded once | the experience, one piece for each |
| a player dies | a party of nine at most, with one look at three quests of the killer | |
| another creature dies | one question: is it a player | |
| a player enters the game, or joins or leaves a clan | one question: is a war on; in one, a look at the NPCs of the territory | |

Measured with 300 fighters around one catapult on the started server (`PassWatch`, the better of two runs): the longest pass of the begin took 13 ms, of the first blow 1.4 ms, of the fall 7 ms, of the end 17 ms.

The old class walked over everybody online at the begin, at the end and at each first blow, in one pass. Now that is done at the end only, in turns, and no death, kill or entry grows with the players online. Nothing runs by a timer.

## 12. What goes

- `TerritoryWarSuperClass`, `TerritoryWarSuperClassLoader` with its three static maps, and the nineteen quests.
- `TerritoryWarManager`: the name of the script, `giveTWPoint` with its six numbers, `giveTWQuestPoint`.
- The list of quests that learn of the death of a player, which only the superclass used: `QuestLog.askOfDeath`, `forgetDeathOf` and `askingOfDeath`, the set in `QuestStates`, the loop in `Playable.die`, the calls in `QuestState.exitQuest` and
  `QuestLog.remove`, and `onDeath` of the old `Quest`.
- `setOnEnterWorld` of the old `Quest` stays: the tutorial uses it.
- The state of the superclass itself was never stored; nothing in the database changes.

## Open questions

None.
