# Design

## 1. What the nine files are

| File | In plain words | Runs in the shipped settings | Who calls it | Where it goes |
| --- | --- | --- | --- | --- |
| `CastleChamberlain` | the window of a lord into the castle | yes | the nine chamberlains | stays a script (§3) |
| `ClassMaster` | changes a class without the quests, for a price | no: `classChangeEnabled` is false in `config/ClassMaster.xml`; its two NPCs stand nowhere | - | stays a script (§4) |
| `EchoCrystals` | two maestros turn a score and 200 adena into an echo crystal | yes | the first pages of Kantabilon and Octavia | stays a script (§5) |
| `ShadowWeapons` | tells what a coupon for a shadow weapon is good for | yes | 102 pages in `villagemaster` | stays a script (§6) |
| `RaidbossInfo` | shows on the map where a raid boss stands | yes | 76 pages in `adventurer_guildsman` | stays a script (§7) |
| `Transmog` | gives a worn item the look of another one the player has had | no: `l2nx.item.transmog.enabled` is false; its NPC stands nowhere | - | stays a script; what it remembers goes to `item` (§8) |
| `SubClassSkills` | looks over the certificates of a character that enters the game | yes: `l2nx.skill.check.enabled` | each entry | no script: into `skill` (§9) |
| `SellBuffBypassHandler`, `SellBuffCommandHandler` | the links and the command of a player who sells buffs | no: `l2nx.trade.buff-sale.enabled` is false | the pages in `mods/SellBuffs`, `.sellbuff` | no scripts: to the handlers (§10) |

The six that stay: `Script` with `register(ScriptRegistration on)`, the services in the constructor, no `main`, the header and the authors of the
file stay. No loader names any of them, and each has a folder of its own already.

An old script answers a link at every NPC whose page has it, a new one only where it is registered. So the NPCs of each script are those of its
list and those whose pages link to it; the difference is told where there is one (§6, §7).

## 2. What the common code gets

**The script API** (`script`):

| What | Meaning | For |
| --- | --- | --- |
| `Click.input()` | what the player has typed into the link, `null` for nothing; the text the link is registered by does not hold it | `CastleChamberlain` |
| `Click.open(String page, Map<String, String> values, Map<String, String> markup)` | as the present one, and `markup` fills places with text that keeps its tags | `CastleChamberlain`, `ClassMaster` |
| `Click.openOnBoard(page, values, markup)` | the same page in the window of the community board; its links still belong to the NPC | `Transmog` |
| `ScriptRegistration.link(String event, Consumer<PageClick> handler)` | a link on a page of no NPC; it does nothing on the page of an NPC | `ClassMaster` |
| `PageClick` | the player, and `open(..)` for a page of no NPC, in the forms `Click` has | `ClassMaster` |
| `ScriptRegistration.players()` with `PlayerHooks` | what happens to any player: `entered`, `levelChanged`, `classTransferred`, `markPressed(int number, ..)`, `itemReceived` | `ClassMaster`, `Transmog` |

- **Typed input.** `FollowScriptLinkHandler` hands `input` on to `Scripts.click`, which gets a second form with it. The form with four arguments
  stays and passes `null`. The link is registered with `link` like any other, so `NpcHooks` does not change for it.
- **Links of no NPC** have a table of their own. The handler calls them when `npc` is `null`; today it does nothing then. `Scripts.eventsOf`
  tells them too.
- **Markup** is written by the script from numbers, item names and texts of its own. What a player has chosen or typed never goes in: the name of a
  player and of a clan is always a value, and a value is shown as text. All places are filled in one go, so markup that holds something like
  `%name%` is not filled again.
- **`PlayerHooks`** wraps the events `ON_PLAYER_LOGIN`, `ON_PLAYER_LEVEL_CHANGED`, `ON_PLAYER_PROFESSION_CHANGE`, `ON_PLAYER_PRESS_TUTORIAL_MARK`
  and `ON_PLAYER_ITEM_ADD` at `Containers.Players()`, guarded like every other hook. `markPressed` gives a `PageClick`, the others the player,
  and `itemReceived` the item as well. A script that is off by its setting does not register them, so nobody is asked.

**The slices:**

| Where | What | For |
| --- | --- | --- |
| `residence.CastlePayments` | what a lord pays and gets at the chamberlain, each in one commit with what it is for (§3.2) | `CastleChamberlain` |
| `siege.CastlesAtWar.isFoughtOver(Castle)` | its siege is in progress, or a war of the territories; a script may not ask `TerritoryWarManager` | `CastleChamberlain` |
| `TeleportLists.send(Npc gatekeeper, Player player, String name, int place)` | one place of a list, with the checks and the price of `TeleportHolder.doTeleport` | `CastleChamberlain` |
| `subclass.ClassMasterTerms`, `ClassMasterServices` | what the class masters offer, and doing it (§4) | `ClassMaster` |
| `RaidBossSpawnManager.bossIds()`, `placeOf(int bossId)` | every NPC of the type `RaidBoss`; any spawn of it, `null` without one | `RaidbossInfo` |
| `item.CollectedLooks` | the looks a player has collected, giving and removing one (§8) | `Transmog` |
| `skill.CertificateCheck` | §9 | - |

`NpcHooks.manorMenu` with `ManorRequest` comes with the change `nx-l2-384-siege-npc-scripts`, `FortContracts.answerOf(int fortress)` with
`nx-l2-384-dungeons-2`. Everything else exists: `Items`, `Casting`, `Shops`, `Spawns`, `ScriptState`, `Radar`, `NpcServices`, `SevenSigns`,
`CastleManorManager`.

> 🤖 Machine decision, 2026-12-26: the click tells what was typed, instead of a hook of its own with two arguments: it is still apart from the text
> of the link, as spec 015, D2 wants it, and there is one way to register a link. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: tags go in through an argument of their own, instead of a value that is not escaped: whoever fills a place sees
> which of the two it is. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: hooks for any player at the script API, instead of a new `WorldFact` for each of the five: the events are
> there, and `NpcHooks` wraps those of the NPCs the same way. A `WorldFact` is about the whole world and is published whether a script listens or
> not, which each item a player gets is too often for. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: a link names all it is about and is registered as a whole ("upgrade_doors 1 2 19210001 19210002"), instead of
> links with free arguments: what a script does not know cannot be asked of it, and nothing is parsed. Not validated by a human.

## 3. CastleChamberlain

### 3.1 The castles

One table with a row for each chamberlain, in a package-private type beside the script (`CastleGrounds`), since it is data. The doors are the
last digits behind the first number.

| Chamberlain | Castle | Own fortresses | Border fortresses | Doors | Opened and closed | Outer | Inner | Walls |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 35100 | 1 Gludio | 101, 102 | 112, 113 | 19210000 | 1+2, 5+6, 8 | 1+2 | 5+6 | 3+4 |
| 35142 | 2 Dion | 103 | 112, 114, 115 | 20220000 | 1+2, 5+6, 8 | 1+2 | 5+6 | 3+4 |
| 35184 | 3 Giran | 104 | 114, 116, 118, 119 | 23220000 | 1+2, 5+6, 8 | 1+2 | 5+6 | 3+4 |
| 35226 | 4 Oren | 105 | 113, 115, 116, 117 | 22190000 | 1+2, 5+6, 8 | 1+2 | 5+6 | 3+4 |
| 35274 | 5 Aden | 106, 107 | 117, 118 | 24180000 | 1+2, 13+12, 14+15, 5+4, 8+7, 9+10, 16, 19, 18, 21, 20 | 1+2 | 13+12, 14+15, 5+4 | 11+6, 3 |
| 35316 | 6 Innadril | 108 | 119 | 23250000 | 2+1, 6+5, 8 | 2+1 | 6+5 | 3+4 |
| 35363 | 7 Goddard | 109 | 117, 120 | 24160000 | 10+9, 11+12, 13+14, 15+16 | 10+9 | 11+12, 13+14 | 21+22 |
| 35509 | 8 Rune | 110 | 120, 121 | 20160000 | 2+1, 4+3, 6 | 2+1 | 4+3, 6 | 7+8, 9 |
| 35555 | 9 Schuttgart | 111 | 121 | 22130000 | 2+1, 7+6, 9+8, 15+14 | 2+1 | 7+6, 9+8 | 5+4 |

The order in a cell is that of the links on the pages. The pages do not change, and neither does the text of a link: the load tool of the server
plays the lord with them. The script registers for each chamberlain, with its own doors only:

- `operate_door 1 ..` and `operate_door 0 ..` for each group and once for all groups together, in their order;
- `manage_doors <part> ..`, `upgrade_doors <part> <level> ..` and `upgrade_doors_confirm <part> <level> ..` for each group of the last three
  columns, part 1, 2, 3 and level 2, 3, 5;
- `manage_trap <tower>`, `upgrade_trap <tower> <level>` and `upgrade_trap_confirm <tower> <level>`, tower 0, 1 and level 1 to 4.

### 3.2 CastlePayments

A bean of the slice `residence`, with `Items` and `SevenSigns`. Each method that takes or gives runs in `WorldPartition.writeBehind().move(..)`,
as the old script does it, with `Items.take` and `Items.give`, so the player reads the same messages and the audit log the same type.

| Method | Does |
| --- | --- |
| `long priceOf(CastlePart part, int level)` | `ResidencePrices.ofUpgrade`; three times as much while Dusk holds the Seal of Strife, 0.8 of it, cut off, while Dawn does |
| `boolean reinforce(Player, Castle, CastlePart, int level, List<Integer> doors)` | `false` when the player has less adena than the price; else one move: takes it, and only then `setDoorUpgrade` for each door |
| `boolean layTrap(Player, Castle, int tower, int level)` | the same with `setTrapUpgrade` |
| `void deposit(Player, Castle, long amount)` | nothing for an amount of 0 or less, or a castle without an owner. Else the first that holds: more than the vault has room for (`maxAdena` less the treasury): `YOU_HAVE_EXCEEDED_THE_STORAGE_CAPACITY_OF_THE_CASTLE_S_VAULT`; the player has less adena than the amount: `YOU_DO_NOT_HAVE_ENOUGH_ADENA`; else one move: takes it, and only then `castle.deposit` |
| `boolean withdraw(Player, Castle, long amount)` | nothing and `true` for 0 or less; `false` when the treasury holds less; more than the player has room for (`maxAdena` less `getAdenaIncludingPending`): `YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT` and `true`; else one move: `castle.withdraw`, and only when it has paid the adena is given, and `true` |
| `RentTerms termsOf(int function)` | the fee and the days of a function of a castle |
| `boolean rent(Player, Castle, int function, int level)` | `castle.updateFunctions` with the fee and the period, "added" when nothing of the kind is rented; level 0 ends it with 0, 0, 0, `false`. `false` when the player could not pay |
| `boolean buyCertificates(Player, Castle)` | `false` when the player has less adena than a bundle costs; else one move: takes it, and only then gives the bundle and `setTicketBuyCount` one higher |

- `reinforce`, `layTrap` and `buyCertificates` answer `true` as soon as the player has the adena, whether the move then took it or not, as today.
- A price may be 0 by the settings or the file of the prices: each is taken with `items.take(player, List.of(Items.adena(price)))`, which allows
  that; the form with a count does not.

> 🤖 Machine decision, 2026-12-26: one bean for all a lord pays, instead of the moves in the script or `ResidenceFunctions.payFor` for each: a
> script may not reach the loop, and `payFor` writes another type into the audit log. Not validated by a human.

### 3.3 Who may

- **A lord:** a game master, or whose clan holds the castle. Where the table names a right, the player needs it as well (`player.hasAccess`), a
  game master too.
- **The lord in person:** `npc.isMyLord(player)`.
- Whoever may not gets `chamberlain-21.html`. That is asked first, unless the table says otherwise.
- Pages are named by their number: 08 is `chamberlain-08.html`.

### 3.4 The links

First talk: a lord gets 01, everybody else 04. `chamberlain-01.html` and `manor-help-01.html` to `-04.html` are pages for everybody.

**Report and siege**

| Link | Who | Then, the first that holds |
| --- | --- | --- |
| `receive_report` | in person | siege in progress 07; else 02 with the lord, the clan, the castle (1001000 + its id), the period of the Seven Signs (recruiting 1000509, competition 1000507, the other two 1000508) and who holds each seal (Dawn 1000511, Dusk 1000510, nobody 1000512) |
| `fort_status` | in person | 28 with a line for each fortress, own ones first: its name 1300`<id>`, 1300133 for an own and 1300134 for a border one, and what it has said: `SIGNED` 1300124, `REFUSED` 1300122, `NONE` 1300123 |
| `list_siege_clans` | `CASTLE_SIEGE` | `NpcService.SIEGE_REGISTRATION`, `listRegisterClan` |
| `list_territory_clans` | `CASTLE_SIEGE` | `NpcService.TERRITORY_WAR_REGISTRATION`, `TerritoryWarShown.of(castle, player)` |

**Gates, walls, traps** ("fought over" is `CastlesAtWar.isFoughtOver`)

| Link | Who | Then, the first that holds |
| --- | --- | --- |
| `manage_functions` | a lord | siege in progress 08; else 23 |
| `siege_functions` | `CASTLE_MANAGE_FUNCTIONS` | fought over 08; no own fortress has signed 27; not `isCompResultsPeriod()` 26; else 12 |
| `manage_doors`, with a group | `CASTLE_MANAGE_FUNCTIONS` | `<npc>-du.html`; with a group 13 |
| `upgrade_doors` | `CASTLE_MANAGE_FUNCTIONS` | 14 with the price |
| `upgrade_doors_confirm` | `CASTLE_MANAGE_FUNCTIONS` | fought over 08; the first door does not exist: nothing; it has this level or more (`getHpRatio`) 15; `reinforce` 16, or 09 when it answers `false` |
| `manage_trap`, with a tower | `CASTLE_MANAGE_FUNCTIONS` | `<npc>-tu.html`; with a tower 17, in Aden 17a |
| `upgrade_trap` | `CASTLE_MANAGE_FUNCTIONS` | 18 with the price |
| `upgrade_trap_confirm` | `CASTLE_MANAGE_FUNCTIONS` | fought over 08; it has this level or more 19; `layTrap` 20, or 09 |
| `doors` | `CASTLE_OPEN_DOOR` | fought over 08; else `<npc>-d.html` |
| `operate_door` | `CASTLE_OPEN_DOOR` | fought over 08; else `openCloseDoor` for each door and 05 for open, 06 for closed |
| `banish_foreigner_show` | `CASTLE_BANISH` | fought over 08; else 10 |
| `banish_foreigner` | `CASTLE_BANISH` | fought over 08; else `banishForeigners` and 11 |

**Tax and vault**

| Link | Who | Then, the first that holds |
| --- | --- | --- |
| `manage_tax` | `CASTLE_VAULT` | siege in progress 08; else `castlesettaxrate.html`. A lord without the right gets 03 |
| `set_tax`, typed | `CASTLE_VAULT` | siege in progress 08; below 0 or above the limit `castletoohightaxrate.html`; else `setTaxPercent` and `castleaftersettaxrate.html` |
| `manage_vault` | `CASTLE_VAULT` | `castlemanagevault.html`; the income of the seeds is what each has sold times its price, 0 with the manor off |
| `deposit`, typed | `CASTLE_VAULT` | `deposit`, always 01 |
| `withdraw`, typed | `CASTLE_VAULT` | `withdraw` 01, or `castlenotenoughbalance.html` when it answers `false` |

- The limit of the tax is 25 while Dawn holds the Seal of Strife, 5 while Dusk does, else 15.
- Of what is typed the first word counts. Nothing typed is 0. What is no number is 0 for the vault and too high for the tax.
- `%next_tax_rate%` of the two pages of `manage_tax` and `%tax_income_reserved%` are 0, with the `TODO` of the old class.

**The rented functions**

| Word | Function | Number | Levels | Line of the effect |
| --- | --- | --- | --- | --- |
| `TP` | teleport | 1 | 1, 2 | 9 |
| `HP` | HP | 2 | 300, 400 | 10 |
| `MP` | MP | 3 | 40, 50 | 10 |
| `XP` | experience | 4 | 45, 50 | 10 |
| `BF` | support magic | 5 | 5, 8 | 9 |

| Link | Who | Then |
| --- | --- | --- |
| `additional_functions` | `CASTLE_MANAGE_FUNCTIONS` | `castletdecomanage.html` |
| `recovery`, `other` | `CASTLE_MANAGE_FUNCTIONS` | `castledeco-AR01.html` with HP, MP and XP, `castledeco-AE01.html` with TP and BF: level, fee and days, the date of the next fee in the time zone of `ClockBridge.wallClock()`, a link to end it. For one that is not rented line 4 instead of level and date, and nothing for the other two |
| `<word> <level>`, `<word> 0` | `CASTLE_MANAGE_FUNCTIONS` | 0: `castleresetdeco.html`; the level it has: `castledecoalreadyset.html`; else `castledeco-0<number>.html` with fee and days |
| `set_func <number> <level>`, with 0 too | `CASTLE_MANAGE_FUNCTIONS` | `rent`; 09 when it answers `false`, else no page |
| `functions` | `CASTLE_FUNCTIONS` | `castledecofunction.html` with the levels of HP, MP and XP, 0 for none |
| `teleport` | `CASTLE_FUNCTIONS` | not rented `castlefuncdisabled.html`; else `<npc>-t<level>.html` |
| `goto <level><place>`, level 1 and 2, place 0 to 9 | `CASTLE_FUNCTIONS` | not rented `castlefuncdisabled.html`; when it has this level `TeleportLists.send` with the list `OTHER`; else nothing |
| `buffer` | `CASTLE_FUNCTIONS` | not rented `castlefuncdisabled.html`; else `castlebuff-0<level>.html` with the MP of the chamberlain |
| `cast_buff <index>`, 0 to 27 | `CASTLE_FUNCTIONS` | not rented `castlefuncdisabled.html`; not on the page of its level (0 to 4 are on both, 5 to 13 on that of level 5, the rest on that of level 8): nothing; costs less MP than the chamberlain has: `casting.cast(chamberlain, player, buff)` and `castleafterbuff.html`; else `castlenotenoughmp.html`. Both with the MP that is left |

**Items and manor**

| Link | Who | Then, the first that holds |
| --- | --- | --- |
| `products` | `ShopTerms.CASTLE.admit` | 22 |
| `buy <npc>1` | - | `shops.open(.., ShopTerms.CASTLE)`; 21 when it answers `false` |
| `give_crown` | in person, asked second | siege in progress 08, for everybody; has the crown (6841) 24; else 25, and then the crown is given |
| `manors_cert` | in person | siege in progress 08; not of Dawn, or no competition `ssq_notdawnorevent.html`; as many bundles sold as a castle has `ssq_notenoughticket.html`; else `ssq_selldawnticket.html` |
| `manors_cert_confirm` | in person | the same three; then `buyCertificates`: 09 when it answers `false`, else no page |
| `manor` | `CASTLE_MANOR` | the manor is off: the message `MANOR_DISABLED`, for everybody; else `manor.html` |

**The menu of the manor** (`manorMenu`): the questions of the old handler, in its order, are taken over as they are. During the maintenance the
message `THE_MANOR_SYSTEM_IS_CURRENTLY_UNDER_MAINTENANCE` and nothing else. Then by `number`, for the castle the old handler takes:

| Number | Shows |
| --- | --- |
| 3 | `SeedProductionShown.of(castle, nextPeriod, true)` |
| 4 | `CropProcurementShown.of(castle, nextPeriod, true)` |
| 5 | `ManorBasicsShown.of(true)` |
| 7, 8 | `SeedPlanShown.of(castle)`, `CropPlanShown.of(castle)`; once the manor is approved the message `A_MANOR_CANNOT_BE_SET_UP_BETWEEN_4_30_AM_AND_8_PM` instead |

Another number does nothing; its line in the log goes, as it goes from `ManorManager`.

What stays, odd as it is:

- The page 26 speaks of the Seal Validation Period, the check asks for the period of the results before it.
- After renting a function and after buying certificates no page opens.
- A game master without the clan reads that the doors are open, and they are not.

> 🤖 Machine decision, 2026-12-26: one script with a table of its own beside it, instead of a class for each menu: the menus share who may, the
> castle and the pages, and a method of each is short once the payments are gone. Not validated by a human.

## 4. ClassMaster

**`ClassMasterTerms`** is what `config/ClassMaster.xml` says: `enabled`, `spawned`, `reminds` and the offers in their order. It is a bean and an
`IXmlReader`; the script calls its `load()` in the constructor, as the old class does, so the file is read at the start only. An `Offer` has a name,
the groups of classes it is for, the cost, the rewards, and whether it makes noble or a hero. A disabled file has no offers, as today; an unknown
group and an offer without a group stop the start, as today. `offersFor(player)` are those for a group of the player. `letsChoose(player)` is true
when one of them has a cost, or more than one has rewards.

**`ClassMasterServices`** is a bean:

| Method | Does |
| --- | --- |
| `boolean transfer(Player, int classId, @Nullable Offer)` | takes the cost, all of it or nothing (`Items.chargeAll`, type `FEE`), and answers `false` when some is missing; gives the rewards, noble, hero; `ClassTransfers.transfer`; learns the skills when they come by themselves; shows the player to all and the list of skills |
| `makeNoble(Player)` | `RankChanges.setNoble`, and shows the player to all |
| `raiseClan(Clan)` | one level without a price, and shows the clan to its members |
| `classNameOf(int classId)`, `itemNameOf(int itemId)` | the names on `cc_options.html`: a script may not ask the tables of the datapack |

**The script.** `whenLoaded`: 52 class masters at the places of the old class, when `enabled` and `spawned`. First talk of 31756 and 31757:
`test_server_helper001.html`, also when it is off. The links are registered always and do nothing when it is off.

| Link | Then, the first that holds |
| --- | --- |
| `setnoble` | is noble 025b; below level 75 025a; else `makeNoble`, 025 |
| `firstclass`, `secondclass` | the page by group, level and class, from the two tables of the old class |
| `thirdclass` | third group and level 76: below; fourth group 011; else 024 |
| `setclass <class>`, `setclass <class> <offer>` | below |
| `clanlevel` | a clan leader 022, else `pl014.html` |
| `clanlevelup` | no clan leader `pl014.html`; level 10 022a; else `raiseClan`, 022c |
| `learnskills` | `ClassSkills.learnAll(player, true, true, true)`, no page |
| `test_server_helper001.html` | itself, only at a class master |

Pages by number: 011 is `test_server_helper011.html`. A link of `setclass` is registered for each `PlayerClass`, alone and with the number of
each offer.

- **`setclass`** does nothing unless there is an offer for the player and the class passes the question of the old class. That question is taken
  over case by case, in its order, as one method of the script: the group of the player, the level with its borders 20, 40 and 76, the group of the
  class, and that the class is the player's own or grows out of it (`equalsOrChildOf`). The four groups are `PlayerClass.level()` 0 to 3.

  Without the number of an offer, when `letsChoose`: `cc_options.html`. Else `transfer` with that offer, or without one: an offer for another
  group does nothing, `false` is the message `NOT_ENOUGH_ITEMS`. Then the sound `ItemSound.quest_fanfare_2` and 021.
- **`thirdclass`** takes the first class that grows out of the player's; without one nothing. When `letsChoose`: `cc_options.html`. Else
  `transfer` with the first offer for the player, or without one, the sound and 021.
- **`cc_options.html`** lists the offers for the player with cost and rewards, each with its link; the rows are markup with the texts of the old
  class, the name of the class is a value.
- **The reminder,** when `reminds`: `entered`, `levelChanged` and `classTransferred` show the mark 1001 to who has an offer and is far enough: level
  20 in the first group, 40 in the second, 76 in the third. `markPressed(1001, ..)` asks the same and opens the page of `firstclass`, that of
  `secondclass` or `qm_thirdclass.html`, on a page of no NPC. Therefore `setclass` and `thirdclass` are also links of no NPC; each closes the window
  of the tutorial first.

The rewards of a single offer without a cost are given by `thirdclass` and not by `setclass`; that stays.

> 🤖 Machine decision, 2026-12-26: the file is read by the slice `subclass`, instead of a reader beside the script: `ClassMasterServices` takes an
> offer, and the slice may not know the script. The file stays where it is: a new form of the settings is another change. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the item log names the player as the reference of the fee in both ways, instead of the NPC in one of them.
> Nobody in the game sees it. Not validated by a human.

## 5. EchoCrystals

The NPCs 31042 and 31043. Talk: `1.htm`. A link is the id of the score; the pages are `<npc>-NN.htm`:

| Score | Crystal | Done | No adena | No score |
| --- | --- | --- | --- | --- |
| 4410 | 4411 | 01 | 02 | 03 |
| 4409 | 4412 | 04 | 05 | 06 |
| 4408 | 4413 | 07 | 08 | 09 |
| 4420 | 4414 | 10 | 11 | 12 |
| 4421 | 4415 | 13 | 14 | 15 |
| 4419 | 4417 | 16 | 05 | 06 |
| 4418 | 4416 | 17 | 05 | 06 |

First the score, which the player keeps, then the adena: with less than 200 the page for it. Else `items.take` of 200 adena, `items.give` of the
crystal, and the page "done". The crystal is given with a full bag too, as today.

## 6. ShadowWeapons

Talk: with the coupons 8869 and 8870 `exchange_both.html`, with the first alone `exchange_d.html`, with the second alone `exchange_c.html`, with
none `exchange_no.html`.

It is registered for the 93 NPCs of the old list and for nine more whose pages link to it: 30508, 30594, 31279, 32209, 32210, 32217, 32218,
32225, 32226. The old script answers them too, though its list lacks them.

## 7. RaidbossInfo

Talk: `info.htm`. Pages: `level20.htm`, `level30.htm` to `level80.htm`. A link with the id of a raid boss, one for each of `bossIds()`:
`placeOf(id)`, and `Radar.mark` there; nothing for one without a spawn.

It is registered for the 76 adventurer guildsmen whose pages link to it: 31729, 31732 to 31734, 31738, 31775 to 31841 and 32337 to 32340. No page
of the other 38 of the old list names the script, so nobody could ask them.

> 🤖 Machine decision, 2026-12-26: the ids come from the server, instead of the 193 of the pages as a table in the script: a boss that is added to
> a page works at once. Not validated by a human.

## 8. Transmog

**`CollectedLooks`** in the slice `item` takes over what the script remembers. The looks are in `managers.Transmogs` already, which loads and
saves them with the character; the second copy in the script goes. `Transmogs` gets a method that reads them.

| Method | Does |
| --- | --- |
| `boolean collect(Player, Item)` | a weapon or armor that is not only for NPCs; worn between `R_HAND` and `HAIRALL`; not one of `never-items`; a look the player does not have yet: keeps the display id and answers `true` |
| `List<Look> of(Player, BodyPart)` | id, name and icon of the looks for this part of the body; none while the setting is off |
| `Outcome give(Player, BodyPart, int look)` | takes the item off; nothing worn there; a look the player has: takes `give-price`, sets it; puts the item on again and shows the player |
| `Outcome remove(Player, BodyPart)` | the same with `remove-price`, when the item has a look |

- An `Outcome` says which it was and names the look: given, removed, nothing worn, not paid, unchanged. When the price is not paid the item is
  put on again and nothing is shown to others.
- It is a `PlayerLifecycle`: when a character leaves with the setting and `shared-in-account` on, its looks are stored for the account
  (`TransmogManager.addForAccount`). With the setting off it does nothing.

**The script.** The NPC 900009: first talk `900009.html`, `menu` opens `900009-01.html`. With the setting on, `on.players().itemReceived(..)`:
for a new look the whisper `TRANSMOG_COLLECTED`.

- Each of the twelve links of the parts (`R_HAND` to `HAIR`) opens the first page of its looks in the window of the board, or `900009-02.html`
  when there is none.
- What the player is looking at is a `ScriptState` of the player: part, page, and the looks on it. The links are `look 1` to `look 16`, `remove`,
  `previous` and `next`; the last three stand in `900009-03.html` itself.
- After `look` and `remove`: the message for the outcome (`TRANSMOG_SET`, `TRANSMOG_REMOVED`, `TRANSMOG_SLOT_EMPTY`), and the same page again.
- A page has room for 16 looks, and there are as many pages as 16 goes into their number, rounded up. The first page shows the looks 1 to 16, page n
  after it those from 16(n - 1) on: the second 16 to 31, the third 32 to 47. So the look 16 stands on two pages, and with 32, 48 and so on the last
  look stands on none. That stays.

> 🤖 Machine decision, 2026-12-26: the looks the character entered the game with are listed by item id, then the new ones in the order they were
> collected, instead of the order of a hash table. The order of collecting is not stored, so after the next entry all of them stand by item id. Not
> validated by a human.

> 🤖 Machine decision, 2026-12-26: links by the place on the page, instead of ids in the link: they can be registered, and the page belongs to its
> NPC, so nothing has to guess which one the player talks to. Not validated by a human.

## 9. SubClassSkills becomes CertificateCheck

`skill` keeps the certificates (`Certificates`) and the setting (`SkillCheckSettings`), so the check belongs there: `CertificateCheck`, a bean and a
`PlayerLifecycle`, in `entered`. That is a little later in the same step of the world, and still before the client gets the list of its skills.
Characters that the server restores after a restart to sell or play on offline are skipped there and checked when their player enters, as with the
old script. Nothing with the setting off, nor for a game master unless `game-masters` is on.

- **With a subclass in play:** each learned skill of a certificate is written to the audit log, and forgotten with `takes-away`.
- **With the main class in play** the record is held against what the character has:

| Compared | Written to the audit log | Taken away |
| --- | --- | --- |
| a certificate a skill was taught for | the skill is not there; the skill is none of that level | - |
| a certificate with its book | the very book is not in the bag; it is none of that level | - |
| a learned skill of a certificate | its level is higher than the number of certificates for it: none "invalid", some "level too high" | the skill, with `takes-away` |
| the same | its level is lower | - |

The books in the bag are held against the record as the old script does it.

The numbers of the skills and books by level are those of the old class (65 and 70 the same, 75, 80); the books of all levels are
`Certificates.BOOKS`. The words in the log stay. The state of a quest that the old script made for each character goes: nothing reads it.

> 🤖 Machine decision, 2026-12-26: into `skill` beside `Certificates`, instead of `subclass`: the record, the setting and the skills lie there,
> and `subclass` stands above. Not validated by a human.

## 10. The sale of buffs

What is sold, by whom and at what price is in `trade.BuffSales` already, the windows in `SellBuffsManager`. The two files only answer links and
the command, as the classes in `handlers` do. So they move there:

| Was | Is |
| --- | --- |
| `custom/SellBuff/SellBuffBypassHandler` | `handlers/bypass/npc/SellBuffLink` |
| `custom/SellBuff/SellBuffCommandHandler` | `handlers/chat/commands/voiced/SellBuff` |

They lose `extends Script`, `main` and the constructor; `MasterHandler` lists both with `GameSettings.BUFF_SALE.get().enabled() ? .. : null`.
Nothing else in them changes. The move is a commit of its own; between it and the next the sale
does not work, so the two go out together. The two lines in `MasterHandler` stand at the end of their lists.

> 🤖 Machine decision, 2026-12-26: handlers, instead of commands of the slice `trade`: all links of this kind are still handlers, and they move
> together. Not validated by a human.

## 11. How the old behaviour is kept

The recorder of the runbook plays quests only, so nothing is recorded here. The outcomes are read from the old class **before** it is replaced,
and the test of each script pins them with `ScriptPlay`. The old class stands in the worktree of the task until then; the tables above were read
from it, and where the two disagree the class is right and the task says so.

| Test | Pins |
| --- | --- |
| `ScriptLinksTest` | typed input, also none; a link of no NPC there and on the page of an NPC; the board; two handlers for one text |
| `ScriptPagesTest` | markup keeps its tags, a value beside it does not: a name with `<a action=..>` is shown as text |
| `PlayerHooksTest` | each of the five; another mark; a handler that fails |
| `CastlePaymentsTest` | everything of the present `CastleChamberlainTest` about money; both sides in one move; what stays when nothing was taken; each border of adena, vault and purse; the three holders of the seal; certificates for 0 adena |
| `CastlesAtWarTest` | siege, war of the territories, peace |
| `CastleChamberlainTest` | for each link who may and each line of §3.4 in its order; for each chamberlain that the links of every page it shows are registered, filled in as the player sees them; the 28 buffs by level; the menu of the manor |
| `ClassMasterTermsTest` | the shipped file; the same with everything on; the two mistakes that stop the start |
| `ClassMasterServicesTest` | cost missing, paid, rewards, noble, hero, skills |
| `ClassMasterTest` | off; each link; the borders 19, 20, 39, 40, 75 and 76; every group of the player with every group of the class; the class of another tree; choosing; the reminder and its page |
| `EchoCrystalsTest` | the seven rows at both NPCs; 199 and 200 adena; no score; with a full bag the crystal is given all the same |
| `ShadowWeaponsTest` | the four pages; the 102 NPCs against the pages of the data |
| `RaidbossInfoTest` | a boss with and without a spawn; the 76 NPCs and the ids against the pages of the data |
| `CollectedLooksTest` | what is a look; each outcome, with the item worn again; the account, and nothing with the setting off |
| `TransmogTest` | off; 0, 16, 17, 32 and 33 looks; each link; the message of each outcome |
| `CertificateCheckTest` | each line of §9; what the present `SubClassSkillsTest` pins |
| `SellBuffLinkTest` | what it pins today, at its new place |

- **`ScriptPlay` is not changed.** A small fixture beside it, `PlayerPlay`, follows links with input or without an NPC, and tells the listeners
  for any player.
- **Each converted script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **The test on the started server** that holds the links of all pages against the scripts skips a link with a place in it (`%`), as it skips one
  with input: such a link is only known when the page is filled. `CastleChamberlainTest` checks those.
- **The frozen lists** of `archunit-store` are not touched by a task: fewer violations than listed are allowed. The moved handlers would be new
  names on the list of the old scripts, so group 1 never goes out without group 6. The last group cleans the lists.

> 🤖 Machine decision, 2026-12-26: no new scene on the started server. Its start already checks that every NPC and page a registration names
> exists. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: no delta specs, since no rule of the game changes. Not validated by a human.

## 12. What players notice

Nothing.

## 13. Cost on the world loop

- **Links:** a click is a look into a table, as today. The tables are made at the start: some 170 links for each chamberlain, and some 350 for
  each of the 76 guildsmen, about 27,000 small entries together, a few megabytes.
- **The chamberlains:** a click costs what it does today. `banishForeigners` walks over who is in the castle, as today.
- **`CertificateCheck`:** at each entry one walk over the learned skills and the bag, as today.
- **`PlayerHooks`:** only scripts that are on listen. With the settings turned on, `itemReceived` looks at each item a player gets, as today.
- **Nothing grows with the players online.**

## Open questions

None.
