# Design

## 1. What the scripts are

| Script | In plain words | Remembers |
| --- | --- | --- |
| `MercenaryCaptain` | nine captains, one for each territory: who wants to fight in the territory war registers, and buys striders and goods for badges and certificates | nothing |
| `TerritoryManagers` | nine managers pay for what a player did in the last territory war, sell goods for its badges and make a noble for a hundred of them | nothing |
| `Minigame` | in two rooms of the Monastery of Silence nine furnaces light up in some order; who lights them in the same order gets a treasure chest | the game, on Sumiel |
| `NewbieGuide` | the guides of six villages and three towns bless, teach, teleport and equip a newcomer, give four errands and pay for them | the errands and the gifts, with the character |
| `LoveYourGatekeeper` | an event: a stick that turns a player into a gatekeeper, one a day for an account | the next day of sale, with the character |
| `WatermelonNinja` | an event: a seed drinks nectar, grows, and is cracked open for a prize | nothing |
| `SavingSanta` | the Christmas event: trees and hats at Santa's helpers, and Santa, whom Thomas D. Turkey has caught | the event, on its life; the last gift, with the character |
| `Wedding` | Andromeda marries two engaged players for a price | nothing: who has asked whom is known to `Couples` |

Each is a `Script` with `register(ScriptRegistration on)` and its services in the constructor. `main` goes, header and authors of the files stay. Each has its package to itself.

**State.** What belongs to an NPC lies on it (`ScriptState`) and ends with it. What belongs to an event lies on the life of the event (§2). A state class keeps handles, never an NPC or a player.

**Links.** Each link of a page is registered by its text: a link with a number or a name at its end is one registration for each of them, made from the table of the script.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `event.EventRegistration` | `begun(Runnable handler)`: each time the event begins, also when the server starts within its period, after its drops. Its NPCs come in turns and may not all stand there yet. `life()`: the `Life` of the event as it runs now; outside of the period one that is over. `LongTimeEvent` begins it in `startEvent` and ends it in `stopEvent`. `RunningEvent` of the tests begins with the start of the script | `SavingSanta` |
| `item.Items` | `giveEnchanted(Player player, int itemId, int enchantLevel)`: one, as `give`, with the level on it before the player sees it. `Bag` remembers the level | `SavingSanta` |
| `script.Messages` | `showToEverybody(MessageKey key, MessageParam... params)`, as `Speech.showToEverybody` does for a line of an NPC | `SavingSanta` |
| `script.NpcHooks` | `allPages()`: each page of the script's folder opens by a link of its name. `HtmCache` lists the pages of a folder for it | `NewbieGuide`: some 640 pages link to one another |
| `script.Click`, `script.PageClick` | `openFor(Player other, String page, Map<String, String> values)`: another player gets the page, as one of no NPC | `Wedding` |
| `quest.Quests` | `complete(Player player, Class<?> quest)`: the quest counts as done, whether it was begun or not; its quest items go, nothing is paid, no sound. Nothing for one that is done | `TerritoryManagers` |
| `territory.TerritoryWars` | `rewardOf(Player player)`: a `WarReward(int castleId, String castle, int badges)` of the last war, `null` for who fought for nobody. It asks `TerritoryWarManager.calcReward`, which stays | `TerritoryManagers` |
| `couple.Weddings` | `hold(Player player, Player partner)`: both pay the price of `l2nx.couple.price` and are married in one move of the store, or nothing happens and the answer is `false`. It is `marry` and `payForTheWedding` of the old script | `Wedding` |
| `world.combat.Fighters` | `visitPlayers(Consumer<Player> visit)`: the players in a fight now, known from `AttackStanceTaskManager`, each as a piece of `MassWork` | the rescue of Santa |

Everything else exists:

- `Items` (`exchange`, `exchangeForOneLotOf`, `give`, `take`, `takeAll`, `has`, `count`), `Multisells.open`, `NpcServices.open`, `Casting` (`cast`, `castThemselves`, `castThemselvesBeside`, `strike`, `levelOn`, `end`),
  `Movements` (`teleport`, `immobilize`), `NpcAi` (`pause`, `takeSide`, `aimAt`), `Death` (`prevent`, `allow`, `kill`), `Spawns` (`spawn`, `spawnNear`, `findAll`, `despawn`), `Scenes` (`changeLook`), `Speech` (`say`, `shout`, `announce`),
  `Neighbours` (`of`, `forEach`), `Drops.drop`, `Messages` (`show`, `showPause`), `AccountValues` (`findStored`, `latest`), `Nobility.grant`, `Quests.rewardExperience`, `Timers`;
- without a service, as other converted scripts call them: `Health.setHp`, `Radar.mark`, `Radar.clear`, `World.getPlayer`, `World.findObject`, `Replication.emit`, `Shapes`, `Ranks.isNoble`, `Couples`,
  `WarPointsOfPlayers.take`, `GameSettings.<name>.get()`.

> 🤖 Machine decision, 2027-01-02: the event has a life of its own, instead of a flag each timer asks for: timers and state end with it, as with a reflection. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: `allPages` takes the pages from the folder, instead of a list in the script: the guides have some 640 pages that differ from village to village, and a list would only repeat the folder. Not validated by a
> human.

## 3. MercenaryCaptain

**The captains** 36481 to 36489 belong to Gludio, Dion, Giran, Oren, Aden, Innadril, Goddard, Rune and Schuttgart; their badges are 13757 to 13765 in the same order. The castle is that of the NPC (`npc.getCastle()`).

| The click of | Page |
| --- | --- |
| who is below level 40 or has not done the second class transfer | `36481-08.html` |
| the lord of the castle; while its siege or the territory war is on | `36481-04.html`; `36481-05.html` |
| everybody else; while one of the two is on | `<number>-01.html`; `36481-06.html` |

| Link | What happens |
| --- | --- |
| `36481-02.html` | the page |
| `36481-03.html` | the page with the prices: `strider` and `gstrider` from `l2nx.territory-war.badges` |
| `territory` | the window of the territory war (`NpcService.TERRITORY_WAR_REGISTRATION`, `TerritoryWarShown`) |
| `strider 0`, `1`, `2`, `3` | a strider 4422, 4423 or 4424 for the one price, a Guardian Strider 14819 for the other, paid with the badge of this captain: `36481-09.html`, without enough of them `36481-07.html` |
| `elite`, `top-elite` | with the certificate 13767 or 13768 the multisell 676 or 685 plus the number of the castle, else `36481-10.html` |

**The call.** As long as a captain stands there he shouts every hour: `CHARGE_CHARGE_CHARGE` while the territory war is on, else one of two lines by chance. He comes with the owner of his castle and goes with it.
`TerritoryWarManager` brings the captains before the scripts react, so `whenLoaded` begins the hour of those who stand there already, and `spawn` that of each later one.

A price of 0 is left out of the exchange, here and in §4.

## 4. TerritoryManagers

**The managers** 36490 to 36498, in the same order: badge 13757 to 13765, castle 1 to 9, multisell 364900001, each next one 10,000 more.

A click: below level 40 or the second class transfer `36490-08.html`, else `<number>.html`.

| Link | What happens |
| --- | --- |
| `36490-03.html`, `reward-3.html` | the page |
| `36490-04.html` | the page with the price of a noble (`badge`) |
| `BuyProducts` | with a badge of this territory in the bag its multisell, else `36490-02.html` |
| `MakeMeNoble` | the first that holds: a noble already `36490-05.html`; below level 75 `36490-06.html`; not enough badges of this territory `36490-02.html`; else see below |
| `CalcRewards` | the war is on, or the player fought for nobody: `reward-0a.html`; for another territory: `reward-0b.html` with the name of its castle; no badges earned: `reward-0a.html`; else `reward-1.html` with castle, badges and 5,000 adena for each |
| `ReceiveRewards` | the same questions; then badges and adena, the war points go (`WarPointsOfPlayers.take`), `reward-2.html` |

**A noble is made.** The badges go and a Noblesse Tiara (7694) comes in one exchange. Then:

1. The items of the quests 241 (7587, 7588, 7589, 7597, 7598, 7599), 242 (7595) and 246 (7678, 7591, 7592, 7593) go, each only when that quest is not done yet.
2. The quests 241, 242, 246 and 247 count as done, and Seeds of Chaos (236) for a Kamael, Mimir's Elixir (235) for everybody else (`quests.complete`).
3. The player is a noble (`nobility.grant`).
4. The letters 7678, 7679, 1239, 1246 and the Star of Destiny (5011) go.
5. `36490-07.html` congratulates.

`Nobility.grant` shows the player the new rank (`updateUserInfo`), which this script did by itself and quest 247 does not.

## 5. Minigame

Sumiel (32758) and his nine furnaces (18913) stand twice, each group within 1,000 of him. A furnace is found by its place (`neighbours.of(sumiel, 1000, FURNACE)`), when a game begins. It takes the side `DUMMY` when it appears, so that the torch may be aimed at it.

**The game** lies on Sumiel: the order, nine furnaces drawn one by one out of all of them, so that one may come twice; how many are lit; the attempt, 1 to 3; whether he listens; its timers. Who plays is his target, as today
(`ai.aimAt`): who leaves the game or his sight is not it any more.

| The click | Page |
| --- | --- |
| nobody plays; a game is on whose player is gone | `32758.html`; `32758-08.html` |
| the player of the game, in the 1st, 2nd, 3rd attempt | `32758-07.html`, `32758-02.html`, `32758-03.html` |
| another one | `32758-04.html` |

`32758-06.html` is opened by its link; `teleport1` and `teleport2` lead to (113187, -85388, -3424) and (118833, -80589, -2688).

**`restart`.** Somebody else plays: `32758-04.html`. No Unlit Torchlight (15540): `32758-05.html`. Else it becomes a Torchlight (15485), the game before is over with its timers, and a new one begins:

| After | What happens |
| --- | --- |
| at once | `THE_FURNACE_WILL_GO_OUT_WATCH_AND_SEE` |
| 1 s | all nine light up for 2 s |
| 5 s, then every 3 s | the furnaces of the order light up for 2 s, one after the other |
| 32 s | `NOW_LIGHT_THE_FURNACE_S_FIRE`, all light up for 2 s, and he listens |
| 120 s, 180 s | `THERE_S_ABOUT_1_MINUTE_LEFT`, `THERE_S_JUST_10_SECONDS_LEFT` |
| 190 s | `TIME_IS_UP_AND_YOU_HAVE_FAILED_..`, the game is over |

**A torch** (9059) of the player at a furnace, while he listens. Each of the nine hears of every skill around, so only the one the torch is aimed at answers. The client shows the bar of the cast and the gesture as today; the furnace lights up
at their end, no longer at their begin.

| The furnace | What happens |
| --- | --- |
| is the next of the order | it lights up for 2 s |
| is the last of the order | a treasure chest (18911) comes near the player, `OH_YOU_VE_SUCCEEDED`, all light up for 2 s, the game is over after 4 s |
| is another one, in the 1st or 2nd attempt | `AH_IS_THIS_FAILURE_..`, all light up for 2 s; the next attempt begins with the first of the order |
| is another one, in the 3rd attempt | `AH_I_VE_FAILED_..`, all light up for 2 s, the game is over after 4 s |

After the last two rows that end the game he listens no more. "Lights up" is the look 1, and the look 2 afterwards (`scenes.changeLook`). A chest does nothing by itself and vanishes after 3 minutes.

> 🤖 Machine decision, 2027-01-02: a torch counts when its cast is through (`skillSeen` on the furnaces), up to 2 seconds later than today (less with a high attack speed), instead of a new event for the begin of a cast: every other script hears
> of a skill so, and a cast that is broken off counts for nothing. The next torch could not begin before the end of this cast anyway, so the nine torches of an attempt take as long as today: with the way from furnace to furnace some 30 of
> the 158 seconds. Only the end of an attempt comes later, by one cast. Not validated by a human.

**Not taken over:** the skill 5144, which a furnace casts at its target and never has one; `setWalking` on a furnace, which never runs.

## 6. NewbieGuide

| Guide | Stands for | A click |
| --- | --- | --- |
| 30598, 30599, 30600, 30601, 30602, 32135 | the villages of Humans, Elves, Dark Elves, Dwarves, Orcs and Kamael | the errands, below |
| 31076, 31077, 32327 | Gludin, Gludio, the Adventurers' Guide | `<number>.htm` |

A player without the quest `Q00255_Tutorial` gets no answer at a click, as today.

### The errands

The guide knows four errands of a newcomer. What is done and what is paid is one number with the character, `CharacterValue.named("NewbieGuide", "errands")`, with the digits of today:

| Errand | Done | By | Paid |
| --- | --- | --- | --- |
| a first help in the village | 1 | quests 1, 2, 4, 5, 166, 174 (`finishErrand`) | 10 |
| a weapon coupon, and a hunt for shots | 100 and 1,000 | the link `-1000;1`; quests 257, 260, 265, 273, 281, 293 | 10,000 |
| the weapon of the race | 100,000 | quests 101, 103 to 108 and 175 | 1,000,000 |
| a last hunt | 10,000,000 | quests 151, 169, 261, 276, 283, 296 | 100,000,000 |

Which quest reports which number stands in that quest and is not changed. `finishErrand` counts an errand once and shows its line on the screen for 5 seconds. `finishErrand` and `takesTheFirstShots` stay static methods with the same
parameters: they need the character only, and the quests no longer go through `ScriptManager`, which knows no script of the new API.

The payment, adena at the rate of a quest reward (`items.rewardAdena`), experience and SP (`quests.rewardExperience`), by the level of the player:

| First | Second | Third | Last |
| --- | --- | --- | --- |
| to 2: 1,240, 5,970, 239 | 6: 12,928, 42,191, 1,753 | 10: 43,054, 206,101, 9,227 | 15: 13,648, 285,670, 58,155 |
| 3: 1,186, 5,675, 227 | 7: 11,567, 36,942, 1,541 | 11: 38,180, 183,128, 8,242 | 16: 10,018, 208,133, 42,237 |
| 4: 1,041, 4,870, 195 | 8: 9,290, 28,806, 1,207 | 12: 31,752, 152,653, 6,914 | 17: 22,996, 113,712, 5,518 |
| 5: 695, 3,154, 127 | 9: 5,563, 16,851, 711 | 13: 23,468, 113,137, 5,161 | |
| | | 14: 13,002, 62,876, 2,891 | |

**The click at the guide of a village.** The pages are `newbie-guide-<page>.htm`. A page with a letter names somebody, and the map of the player gets a mark at that place (`Radar.mark`):

| Who is named | Letters | By | Places |
| --- | --- | --- | --- |
| the first help | a to f | the guide: Human, Elf, Dark Elf, Orc, Dwarf, Kamael | (-84436, 242793, -3729), (42978, 49115, 2994), (25790, 10844, -3727), (-47360, -113791, -237), (112656, -174864, -611), (-119378, 49242, 22) |
| the hunt | a to f | the guide, as above | (-82236, 241573, -3728), (42812, 51138, -2996), (7644, 18048, -4377), (-46802, -114011, -112), (116103, -178407, -948), (-119378, 49242, 22) |
| the weapon | a to h | the player: Human fighter, Human mage, Elf, Dark Elf fighter, Dark Elf mage, Orc, Dwarf, Kamael | (-71384, 258304, -3109), (-91008, 248016, -3568), (47595, 51569, -2996), (10580, 17574, -4554), (10775, 14190, -4242), (-46808, -113184, -112), (115717, -183488, -1483), (-118080, 42835, 720) |
| the last hunt | a to f | the guide, as above | (-84057, 242832, -3729), (45859, 50827, -3058), (11258, 14431, -4242), (-45863, -112621, -200), (116268, -177524, -914), (-125872, 38208, 1251) |

| Level | State of the errands | First click of a life | Later |
| --- | --- | --- | --- |
| to 5 | the first is done | pays it, unless paid; `02` | pays it, unless paid; `08` |
| | else | `01` and the first help | `07` and the first help |
| 6 to 9 | the second is paid | - | `09g` |
| | coupon and hunt are done | pays the second; `05` and the weapon | pays the second; `10` and the weapon |
| | only the coupon | `04` and the hunt | `09` and the hunt |
| | else | `03` | `08` |
| 10 to 14 | the third is done and paid | `06`, at every level from 10 on | `15` |
| | the third is done | | pays it; `11` and the last hunt |
| | else | | `10` and the weapon |
| 15 to 17 | the last is done and paid | | `13` |
| | the last is done | | pays it; `12` |
| | else | | `11` and the last hunt |
| from 18 | | | after the first class transfer `13`, else `14` |

**The first click of a life** is one while the step of the tutorial (`getMemoStateEx(1)`) is below 5 and the character has not had the gift yet (`firstGift`). It brings the gift before the page: the voice `tutorial_voice_026`, 200 Soulshots
(5789) and 2 scrolls (8594); for every mage but an Orc Mystic the voice `tutorial_voice_027` and 100 Spiritshots (5790) in place of the Soulshots; 50 SP, and 68 experience at level 1. The step of the tutorial is 5 then.

### The links

| Link | Who asks | Answer |
| --- | --- | --- |
| a page of the folder | | the page (`allPages`) |
| `-7;1`, advice | of another race than the guide | `<number>-003.htm`, for a Kamael always `32135-003.htm` |
| | above level 20, or after the first class transfer | `<number>-002.htm` |
| | a fighter of level 5, 10, 15 at most, above | `<number>-f05.htm`, `-f10`, `-f15`, `-f20` |
| | a mage of level 7, 14 at most, above | `<number>-m07.htm`, `-m14`, `-m20` |
| | a Kamael, by the levels of a fighter | `32135-kmf05.htm` and so on for a male, `32135-kff05.htm` for a female soldier |
| `-7;2`, blessings | below level 6; above 75 | `buffs-low-level.htm`; `buffs-big-level.htm` |
| | after the third class transfer | nothing |
| | everybody else | the blessings of a fighter or of a mage, below |
| `-7;3` | to level 39 and before the third class transfer; else | the guide casts 5182; `pk-protection-002.htm` |
| `-7;4` | without a servitor; the player below level 6 or above 75 | `buffs-no-pet.htm`; `buffs-big-level.htm` |
| | with a servitor | all blessings on it |
| `-1000;1` | level 6 to 19, before the first class transfer; had them; else | 5 coupons (7832), errand 100, its line on the screen, `newbie-guide-002.htm`; `newbie-guide-004.htm`; `newbie-guide-003.htm` |
| `-1000;2` | below level 40, with the first class transfer only; had it; else | a coupon (7833), `newbie-guide-011.htm`; `newbie-guide-013.htm`; `newbie-guide-012.htm` |
| `-303;528`, `-303;529` | whose level and class allow the coupon of the same kind, whether they had it or not; else | the multisell 305986001 or 305986002; `newbie-guide-005.htm` or `newbie-guide-014.htm` |
| `teleport`, `teleport_0` to `teleport_4` | from level 20 on; in the shape 111, 112 or 124 | `teleport-big-level.htm`; `frog-teleport.htm` |
| | everybody else | `<number>-teleport.htm`; the village of `TELEPORT_MAP` |
| `255;10` and above | only at the guide of a village | the pages of a village, below |

The blessings, cast by the guide one after the other:

| On | Skills |
| --- | --- |
| a fighter | 4322, 4323, 5637, 4324, 4325, 4326, and 4327 to level 39, 5632 above |
| a mage | 4322, 4323, 5637, 4328, 4329, 4330, 4331 |
| a servitor | 4322, 4323, 5637, 4324, 4325, 4326, 4328, 4329, 4330, 4331, and 4327 or 5632 by the level of its master |
| a player of level 16 to 34, by themselves | 4338, the Life Cubic (`casting.castThemselvesBeside`) |

**The pages of a village.** `255;10` opens `<number>-04.htm`, `255;11` and above `<number>-04a.htm`, `-04b` and so on: to `i` at 30598 and 30602, to `l` at 32135, to `h` at the others. From `255;31` on a link names a place:
the marks of the player go, the place gets one, `<number>-05.htm` opens. The 206 places stand in a class beside the script, `GuidePlaces` (with the header of `NewbieGuide`), one list for each guide in the order of the links, copied from the six methods `eventGuide..` of the old class:

| Guide | 30598 | 30599 | 30600 | 30601 | 30602 | 32135 |
| --- | --- | --- | --- | --- | --- | --- |
| Places | 35 | 31 | 35 | 36 | 26 | 43 |

**Not taken over:** the second cast of 4322 on a fighter in the same moment.

> 🤖 Machine decision, 2027-01-02: the errands keep their digits in one number, instead of eight values: the quests name them by these numbers, and 26 quests with their tests stay as they are. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: what the old class stored as variables of a quest named `NewbieGuide` is not read any more, instead of being carried over: the baseline is edited in place before 1.0 (spec 006), and earlier
> conversions did the same. Not validated by a human.

A character in the middle of an errand loses this by it, once:

- what is done and not yet paid is not paid. The quests of the first and the third errand are done once in a life, so these two cannot be made up for; the guide goes on sending the player to them until the next border of level;
- who had the coupon has had it (`weaponCoupons` keeps its name), but it no longer counts as an errand, so the second one cannot be paid any more;
- the last errand can be done again by the quests that can be repeated (261, 276, 283, 296).

From level 18 on nothing is lost. The gifts, the shots and the coupons come once, as before. Nobody plays on this version yet.

## 7. LoveYourGatekeeper

The Volunteer (32477). A click opens `32477.htm`; the links between the pages `32477.htm`, `-1`, `-2`, `-4` and `-5` open them.

| Link | What happens |
| --- | --- |
| `transform_stick` | without 10,000 adena `32477-3.htm`. Else the last sale to the account is looked up (`AccountValues.findStored`); the answer comes a pass later, and then the latest of all its characters counts (`latest`) |
| - within 24 hours of it | `S1_WILL_BE_AVAILABLE_FOR_RE_USE_..` (`messages.showPause`) |
| - else | 10,000 adena for a Gatekeeper Transformation Stick (12814); only when that is done the next 24 hours begin |
| `transform` | the player casts 5655, unless transformed already |

The value keeps its name, `LoveYourGatekeeper`, `againAt`. `AccountValues` comes by the constructor.

## 8. WatermelonNinja

Buzz the Cat (31860): a click opens `31860.htm`, a link `31860-1.htm`.

| Kind | Seed | Small ones | Large one | Opened by |
| --- | --- | --- | --- | --- |
| watermelon | 13271 | 13272, 13273 | 13274 | small: any weapon; large: an instrument |
| honey watermelon | 13275 | 13276, 13277 | 13278 | an instrument |

The instruments are 4202, 5133, 5817, 7058 and 8350, in the hand of the player.

Only Buzz is registered at the event. The seeds and the watermelons are registered at `on.npc`: one that was planted before the end grows and is cracked open after it too, as today.

- **Any of them appears:** it does not move (`movements.immobilize`), does nothing (`ai.pause`), nothing hurts it (`death.prevent`), and it says a line, a seed one of `INITIAL_SPAWN_TEXT`, the others one of `EVOLVE_SPAWN_TEXT`.
- **A seed gets Nectar** (2005) from a player who has it as the target: with 80 % it says one of `NECTAR_TEXT`, and one roll of 100 decides: 0 to 4 the large one, 5 to 9 the second
  small one, 10 to 29 the first small one of its kind, else nothing. The new one stands where the seed stood, the seed is gone, and the player hears `ItemSound3.sys_sow_success`. A large one vanishes after 30 seconds, a small one after 3 minutes.
- **A blow,** also one that does no damage. Each line is said with 80 %:

| At | By | Line of | What happens |
| --- | --- | --- | --- |
| a seed | anybody | `INITIAL_WATERMELONS_TEXT` | nothing |
| the large one, a honey one | a player with an instrument | `CHRONO_TEXT` | it loses 30 HP; with less than 1 left it dies, and the player has killed it |
| the large one, a honey one | anybody else, a servitor too | `NOCHRONO_TEXT` | nothing |
| a small watermelon | a player with a weapon, or a servitor of theirs | `WATERMELON_TEXT` | it can be hurt from now on (`death.allow`) and loses 30 HP, down to 1 |
| a small watermelon | a player without a weapon | `NOCHRONO_TEXT` | it loses 30 HP, down to 1, and does not die of it |

- **Its death:** it says one of `DIE_TEXT` and drops at most one thing. The list of its kind (`DROPLIST` of the old class, six lists) is gone through once from a place drawn by chance, and the first entry whose own chance hits is dropped for the
  player (`drops.drop`).

The lists of lines and of drops are copied as they are; the lists of drops stand in a table with the three columns item, chance, count.

## 9. SavingSanta

**The conversion takes over what runs today.** That is less than the old class holds (§11): the game against the turkey is never decided, so nobody rescues Santa, and he visits nobody.

**Santa's helpers** (31863): a click opens `savingsanta.htm`.

| Link | Cost | Gives | Link of the button |
| --- | --- | --- | --- |
| `Tree` | 4 Star Ornaments (5556), 4 Bead Ornaments (5557), 10 Fir Tree Branches (5558), 1 Flower Pot (5559) | a Christmas Tree (5560) | `buyTree`, "Get the tree" |
| `SantaHat` | 10 Christmas Trees (5560) | Santa's Hat (7836) | `buyHat`, "Get the hat" |
| `SavingSantaHat` | 50,000 adena | Saving Santa's Hat (20100) | `buySavingHat`, "Get the hat" |

- **An offer** opens `savingsanta-offer.htm`, one new page for the three: title, icon, a row for each part of the cost with the name, how many the player has, and OK or NO; below the button, or "You do not have enough items." ("Adena."). Today
  the script puts these pages together out of strings; the page looks the same.
- **The button:** the sound `ITEMSOUND_QUEST_MIDDLE`, then the exchange. Not enough: `INCORRECT_ITEM_COUNT` for the tree and Santa's Hat, `YOU_DO_NOT_HAVE_ENOUGH_ADENA` for Saving Santa's Hat.
- **`HolidayFestival`:** while Santa is free the helper shows 23017 on the player, who is under it then (`casting.strike`); else `savingsanta-nobuff.htm`. Santa is free from the begin of the event until Thomas comes for the first time,
  one second later.
- **`getWeapon`:** who has both kinds of tickets (20107, 20108) gets `savingsanta-noweapon.htm`, everybody else `savingsanta-weapon.htm`. It is the wrong way round; §11 repairs it.
- **`weapon_1` to `weapon_14`:** with a better ticket (20108) it goes, and the weapon comes with +10 and the message `INCORRECT_ITEM_COUNT`, which §11 takes away; else with a ticket (20107) it goes, and the weapon comes with +4 to +16, each
  as likely. The weapons are 14621, 14622, 14625, 14623, 14624, 14630, 14631, 14628, 14627, 14626, 14674, 14632, 14634, 14633.

**The Special Christmas Tree** (13007), which a player puts up: every 9 seconds, as long as it stands, 2139 works on each player within 60 of it along both axes, whoever they are. `NpcBuffers` does the same beside it, at any
time of the year and every 10 seconds, for the friends of its owner within 200; that stays as it is.

**Thomas D. Turkey** (13183) comes one second after the begin of the event and then every 4 hours, at (117935, -126003, -2585), heading 54625, for 30 minutes. Everybody reads `THOMAS_D_TURKEY_HAS_APPEARED_PLEASE_SAVE_SANTA`, and Santa is not
free any more. After 15 seconds he casts 6116, 4 seconds later his choice 6100 with level 1 to 3 by chance, and 13 seconds after that he begins again. With each cast he says one of the first six lines of `NPC_STRINGS`. His timers belong to the event.

A click at Thomas, Santa (104) or the sled (105) opens nothing.

**With the last old event** goes what only old events used: the constructor of `LongTimeEvent` without a name, and `protected` where nobody inherits any more; `AccountValues.current()`, the bridge its TODO names.

> 🤖 Machine decision, 2027-01-02: the offers are one page of the datapack with places for what differs, instead of pages out of strings: a translation can reach it. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: the choice a player shows (23019) comes from the hat alone: its skills 21014 to 21016 lay it by their own effect `CallSkill`. The script laid it a second time. Not validated by a human.

**Not taken over:**

- the offer of the Special Christmas Tree, and `santa.htm`, the only page with its link: it opens only when a constant of the old class says that Santa is not caught. The page goes;
- the blessings of the helpers by themselves (`SantaBlessings`), which another constant switches off, with the stored value `blessedAt`;
- the line for somebody who comes near Thomas: the old class has the method and never asks to hear of it.

## 10. Wedding

Andromeda (50007). A click opens `Start.html` with the price (`fee`). She is not in the spawn data: whoever runs the server places her, as the settings of `l2nx.couple` say. Nobody is engaged while `l2nx.couple.enabled` is off, as shipped, and then each link opens `NoPartner.html`.

The links `ask`, `accept` and `decline` work at Andromeda; the last two also on a page of no NPC, which is what the partner gets, wherever they are. Before each of them the first that holds: not engaged `NoPartner.html`; the partner not in the game
`NotFound.html`; married `Already.html`; the player has asked and waits `WaitForPartner.html`.

| Link | What happens | The player reads | The partner gets |
| --- | --- | --- | --- |
| `ask`, `accept` | one of the two is not in formal wear (6408), where `formal-wear` asks for it | `NoFormal.html` | `NoFormal.html` |
| `ask` | the partner has asked already | `Ask.html` | - |
| `ask` | the player has asked now (`Couples.giveVow`) | `Requested.html` | `Ask.html` |
| `accept` | the partner has not asked, or has taken it back | `PARTNER_HAS_TO_ASK_AGAIN` | - |
| `accept` | one of the two cannot pay (`weddings.hold`) | `Adena.html` | `Adena.html` |
| `accept` | married | `MARRIED`, `Accepted.html` | `MARRIED`, `Accepted.html` |
| `decline` | neither has asked any more | `MARRIAGE_DECLINED`, `Declined.html` | `MARRIAGE_DECLINED_BY_PARTNER`, `Declined.html` |

`accept` asks for the vow of the partner before it looks at the wear. At a wedding both show 2230 and cast the large firework (2025), and everybody reads `WEDDING_CONGRATULATIONS` with both names.

## 11. The repairs

Three follow l2nx/nx-l2#887, the fourth its last line, "each event does what its own pages say".

**The fully grown watermelon** (13274, 13278) stays for 90 seconds, in place of 30: Buzz promises "a minute and 30 seconds".

**The weapons of Santa's helper.**

- `getWeapon` opens `savingsanta-weapon.htm` for who has a ticket of either kind, and `savingsanta-noweapon.htm` ("First get a Santa Claus Weapon Exchange Ticket!") for who has none.
- The better ticket brings its weapon without the message "Incorrect item count". Without any ticket a link of the list opens `savingsanta-noweapon.htm`.

**Santa can be rescued.** The page of the helpers says "Go defeat the evil Thomas D. Turkey to save Santa!", and a hat for 50,000 adena is sold for it. Nobody ever could:

- a round is decided in `onSpellFinished` of Thomas. A script hears of a skill of an NPC only when its first target is a player or a summon (`Npc.tellScriptsOfTheSkill`), and Thomas casts his choice (6100) at himself;
- all that hangs on it never came either: the wins, the sled, Santa's visits, the gifts, and with them the tickets for a weapon and the Holiday Festival of the helpers;
- the word that Thomas has gone with Santa is never told: the timer that would tell it ends with him.

The rules are those of the old class. Whoever wears Saving Santa's Hat and has Thomas as the target shows him scissors, rock or paper, which takes 2 seconds: 23019 with level 1, 2 or 3, for 30 seconds, in which the player cannot walk.
A new choice takes the place of the one before. A round begins every 17 seconds, so a choice that is not changed plays two rounds at most, and after an answer there are 14 seconds to choose anew.

| When | What happens |
| --- | --- |
| Thomas begins his choice | who within 600 of him shows a choice at this moment plays this round with it |
| 3 s later, when his cast is through (a timer: no script hears of the end of this cast) | each of them has drawn, lost or won: scissors beat paper, paper beats rock, rock beats scissors |
| drawn | `OH_I_M_BORED` |
| lost | one of `NOW_THOSE_OF_YOU_WHO_LOST_GO_AWAY` and `WHAT_A_BUNCH_OF_LOSERS`; the player shows 23023, and the wins are gone |
| won | the player has a win more, which counts for 2 minutes, shows 23022 with the number of wins in a row as its level, and is under it |
| - the 1st, the 2nd | one of `AH_OKAY`, `AGH_I_WASN_T_GOING_TO_DO_THAT`, `YOU_RE_CURSED_OH_WHAT` |
| - the 3rd | `STOP_IT_NO_MORE_..`, and the player is under 23018 |
| - the 4th | Santa is rescued, below; the others of this round get no answer |
| his 30 minutes are over, and nobody has won | everybody reads `YOU_DID_NOT_RESCUE_SANTA_AND_THOMAS_D_TURKEY_HAS_DISAPPEARED` |

**The skills of the hat** (21014 to 21016) work on the player and ask that Thomas is the selected target. `PlayerAI` selected the one a skill is cast on for the moment the cast begins, here the player, so the server refused each of
them without a word. For a skill on oneself (`TargetType.SELF`) the selection now stays; these three are the only ones of that kind that ask for a target.

**The wins in a row belong to one visit of Thomas.** They lie on him, by the handle of the player, each with a timer for its 2 minutes; the effect 23022 only shows them. When Thomas begins a choice,
the effect ends on everybody within 600 of him who has no wins with him: it is stored with the character, and what it shows has to be true. It goes from the player who has rescued Santa as well.

**Who shows a choice and is not in the game when it is answered** hears no word of Thomas, and the round is worked out all the same. Lost: the wins are gone. Drawn or won: the wins stay as they are, for what is left of their 2 minutes. A win is shown on
the player, who is under it then, so for who is absent none is added.

**Each player of a round is a piece** (`inTurn` of his timers), since a whole crowd may stand around him and each answer is shown to all of it. The pieces end with Thomas, so after the rescue nobody else gets an answer.

**The rescue.** Everybody reads `YOU_HAVE_DEFEATED_THOMAS_D_TURKEY_AND_RESCUED_SANTA`. Thomas says one of `I_HAVE_TO_RELEASE_SANTA_..` and `I_HATE_HAPPY_MERRY_CHRISTMAS` and vanishes. The sled (105) stands in his place for 12 seconds: it shouts
`MESSAGE_FROM_SANTA_CLAUS_MANY_BLESSINGS_..` with the name of the player, says `OH_HO_HO_MERRY_CHRISTMAS`, and makes the gesture 1 after 7 seconds. The player gets a gift (20101), with 9 % the better one (20102). Santa is free until Thomas comes again.

**Santa's visits.** 2 minutes after the rescue, and then every 2 minutes while he is free, he comes to each player of level 20 and above who is in a fight, outside of a peace zone and not on a flying mount, when no character of the account has had a visit for
12 hours. The visit counts from the moment he comes (`rewardedAt`, as stored today). Santa (104) appears 50 beside the player along each axis, in the reflection
the player is in, facing them, for 30 seconds:

| After | What happens |
| --- | --- |
| 0.5 s | the gesture 3 |
| 10 s | the gesture 1, `MERRY_CHRISTMAS_THANK_YOU_FOR_RESCUING_ME_..` |
| 15 s | `I_HAVE_A_GIFT_FOR_S1` |
| 20 s | the gesture 2 and a gift (20101), `TAKE_A_LOOK_AT_THE_INVENTORY_I_HOPE_..`. After a rescue that brought the better one the first visit brings a better one too (20102), `TAKE_A_LOOK_AT_THE_INVENTORY_PERHAPS_..` |

- **Who is in a fight** comes from `Fighters`, one by one: no walk over everybody in the game, and never many Santas in one pass.
- **The last visit to the account** is asked of the store (`AccountValues.findStored`) until it has answered, and kept by `accountId` on the life of the event, where each visit is noted too. So all characters of an account get one visit in 12 hours, whether they are in
  the game together or one after the other. Without an answer the store is asked again two minutes later. Many answers may come in one pass, so with each of them the player only joins the queue: the visit is a piece of mass work (`inTurn` of the
  timers of the visits), which looks at the player anew, and asks anew whether Santa is free: Thomas may have come back before the answer.

**The end of the event** (`life`). Thomas comes no more and plays no more; one who is there stands silent until his 30 minutes are over, and nothing is told of it. Santa comes to nobody any more; a visit that has begun goes on to its gift. The
helpers go with the event, so a ticket, which lasts 12 hours, is worth nothing once they are gone. With the shipped dates (21 December 2019 to 11 January 2020) the event does not run; its file takes a
period for every year too, and nothing here names a date.

> 🤖 Machine decision, 2027-01-02: at the end of the event Thomas stands silent for the rest of his time, as today, instead of vanishing with a word: his visits begin with the event, so only a server that was started anew within the period can end it
> in the middle of one. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: the rescue follows the rules of the old class, in a commit of its own after the conversion, instead of being left out: the pages, the hat and the tickets are about nothing else. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: the choice of a player counts that is shown when Thomas begins his, instead of when his cast is through. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: the lines of Thomas are those the comments of the old class name. Its numbers for the answers to a win, and only these, are one too high, so the third win would have been answered with
> "I have to release Santa". The comment names one line more for the first two wins, about rock-paper-scissors, which `NpcStringId` lacks: it is left out. Not
> validated by a human.

## 12. What players notice

- **Inner names of links** (`teleport1`, `transform` and the like) no longer stand in the chat when a link has nothing to do, as in every converted script.
- **A full bag** keeps a trade from happening, and nothing is paid. Today the striders, the torch, the tiara of a noble and the gatekeeper's stick come all the same. A gift (the coupons, the shots, a reward of the war) is never refused.
- **The furnaces** of the monastery answer a torch when it is through, up to 2 seconds later than today, and not at all when it is broken off.
- **The links of the wedding** on the page the partner gets work wherever the partner stands, no longer only beside the NPC the partner talked to last.
- **After the game** of the furnaces is won, a further torch in the last 4 seconds does nothing.
- **The newbie guides** do not forget a weapon coupon that was taken in Gludin or Gludio before the first talk in the village and the first errand. Today whichever of the two comes first wipes it, and the second errand is never paid.
- **A Special Christmas Tree** works for the first time 9 seconds after it is put up, where that was up to 9 seconds, and until it goes, at most 20 minutes beyond the end of the event. One that is put up before the
  event begins does not join it. What `NpcBuffers` does with the tree is not touched.
- **Repairs:** those of §11.

> 🤖 Machine decision, 2027-01-02: the guide remembers the coupon, instead of forgetting it as today: the old class keeps a second mark beside the number, and the new one would need it only to lose the first. Not validated by a human.

## 13. How the old behaviour is kept

The recorder of the runbook plays quests only. For the tasks the outcomes are read from the old class **before** it is replaced, and the test of each script pins them with `ScriptPlay`. An outcome is taken over only when the server gets there: the old tests of
`MinigameTest`, `NewbieGuideTest`, `WatermelonNinjaTest` and `SavingSantaTest` call handlers by hand. Where the tables above and the old class disagree the class is right, but for §9, §11 and §12, and the task says so.

| Test | Pins |
| --- | --- |
| `EventRegistrationTest`, `ItemsTest`, `ScriptPagesTest`, `ScriptLinksTest` | `begun` at a start within the period and at the begin of one that lies ahead, `life` over after the end and new in a next run; the enchant level; every page of a folder and none of another; a page for another player |
| `MercenaryCaptainTest` | each page of a click at its border; each strider, one badge less; each certificate; the hour of a captain who stood there before the scripts and of a later one, in a war and outside; none once he is gone |
| `TerritoryManagersTest` | each refusal in its order; a noble, with each quest done, begun and never begun, and what stays in the bag; each answer about a reward; a second click on "now"; a price of 0 |
| `MinigameTest` | the cases it has today, asked by clicks and skills; the times of the order; a furnace that comes twice in it; each attempt with its page; the time that is up; a torch of a stranger, one while the order is shown, one at the other room; the chest and its 3 minutes |
| `NewbieGuideTest` | the cases it has today; each row of the errands at each border of level; each payment once; the first click for each class; the coupon of Gludin; each link by who asks; every guide with its first and its last place; the cases of the quests, which mock the two static methods, stay untouched |
| `LoveYourGatekeeperTest` | the cases it has today, asked by links; 9,999 adena; the day begins only with a sale |
| `WatermelonNinjaTest` | the cases it has today; each border of the roll for each seed; Nectar at another one, another skill; each row of a blow; a blow of a servitor; the drop from the last entry of a list on to its first, and none; 30 seconds and 3 minutes; a seed after the end of the event |
| `SavingSantaTest` | each offer with enough and with one less; each weapon and its number; both kinds of tickets; the visits of Thomas with their times over 5 hours, and the end of the event in the middle of one; the tree at 59 and 60 |
| `SavingSantaTest`, with the repairs | `getWeapon` with none, each and both tickets; each pair of choices; who shows a choice too late, who stands at 601; wins in a row that run out; the third and the fourth; two who win the fourth in one round; who leaves the game before the answer, with a round lost, drawn and won; the effect of wins that do not count; a choice that plays two rounds; the end of the event within a visit of Thomas and within one of Santa; the visits row by row: level 19 and 20, 12 hours less a minute, two characters of an account at the same time and one after the other, a player who leaves; a store that does not answer; an answer that waits for its turn, and one after Thomas has come back; the better gift once |
| `WeddingTest` | the cases it has today, asked by links; each row of §10; the partner far away |

- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`: the last number that hits and the first that misses.
- **Events** run by `RunningEvent`.
- **Each script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **On the started server** (`ScriptScenes`) the scene of the newbie guide asks by links, with the same outcomes. Three new ones play what the unit tests cannot know:
  - a newcomer clicks the guide of Talking Island and gets the welcome, does the quest Letters of Love, which reports its errand, and is paid for it;
  - in both rooms of the monastery nine furnaces stand around Sumiel; who uses the torch at them in the order they were shown sees each light up and gets the chest;
  - the event of Santa runs by the clock of the scene: 81 players buy the hat at a helper and answer Thomas by its skills, each in another way, so that one of them wins four times in a row, whatever he chooses; the one who
    has rescued Santa gets a gift, and another one from Santa in the next fight.
- **The frozen lists** of `archunit-store` are not touched by the groups 1 to 5: fewer violations than listed are allowed. Group 6 cleans the lists.

> 🤖 Machine decision, 2027-01-02: no delta specs: no living spec describes these NPCs and events, and the repairs make them do what their pages say. Not validated by a human.

## 14. Cost on the world loop

| Script | At most at once | Besides |
| --- | --- | --- |
| `MercenaryCaptain` | one shout | nine timers, one an hour each |
| `TerritoryManagers`, `NewbieGuide` | a click: the blessings are eleven casts at most | nothing |
| `Minigame` | nine furnaces change their look | two rooms; a skill within 1,000 of a furnace is told to it, as it is to other NPCs |
| `LoveYourGatekeeper` | a click | one query for a sale, off the loop |
| `WatermelonNinja` | one watermelon | a skill is told to the seeds around, as today |
| `SavingSanta` | Thomas or a shout to everybody, six times a day | a round every 17 seconds asks who stands within 600 of him and answers each of them in a piece of mass work; a tree looks around every 9 seconds |
| - Santa's visits | one Santa: each visit is a piece of mass work | every 2 minutes while he is free, those who are in a fight, and one query for each account, again when the store has not answered |
| `Wedding` | a click, a line to everybody | nothing |

The visits grow with those who fight, not with those who are in the game, and they come in turns. With the shipped files no event runs.

## 15. What goes

- The six methods with the places of `NewbieGuide`; the rooms and the skill listener of `Minigame`; the static lists and maps of `SavingSanta`; `santa.htm`.
- The constructor of `LongTimeEvent` without a name, and `AccountValues.current()`.
- The stored value `blessedAt` of `SavingSanta`, which nobody reads. Rows of it that exist are left alone.

## Open questions

None.
