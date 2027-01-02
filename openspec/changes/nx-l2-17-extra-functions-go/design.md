# Design

## 1. What goes

> 🤖 Machine decision, 2026-12-25: all 17 functions are deleted, instead of being kept as properties. Not validated by a human.

All are off in the shipped files. "Later" is the second step (§7).

| Function | In plain words | When |
| --- | --- | --- |
| FindPvP | an NPC link brings a player to the biggest fight | now |
| HellboundStatus | `.hellbound` tells level and trust of the island | now |
| PasswordChange | `.changepassword` changes the password of the account in the game | now |
| Banking | `.bank`, `.deposit`, `.withdraw`: adena for gold bars and back, also by itself above a limit | now |
| WalkerBotProtection | a whisper that begins like a command of the program L2Walker is not delivered | now |
| StartingTitle | a new character has a title | now |
| RandomSpawns | a monster appears up to 150 away from its place | now |
| CancelReturn | effects that were cancelled come back after a while | now |
| DelevelManager | an NPC, and a page of the Community Board, take one level away | now |
| NoblessMaster | an NPC makes a player noblesse | now |
| PvpRewardItem | an item for a killed player | now |
| PvpTitleColor | title and its colour by the number of fights won | now |
| FactionSystem | two sides, good and evil, with places, guards, colours and a chat of their own | now, a rest later |
| FakePlayers | NPCs that look and fight like players | now, a rest later |
| FreeMounts | two skills that call a strider or a wyvern | later |
| MerchantZeroSellPrice | a merchant pays nothing | later |
| Rebirth | back to level 1 for tokens that buy skills | later |

## 2. What anybody notices

**Players on a server with the shipped files:** nothing. Where the custom Community Board is on, its menu loses the button "Delevel", whose
pages led to nothing.

**Game masters:** the NPCs 500, 501, 502, 70001, 1002000 and 1003000 no longer exist, so `//spawn` does not find them. With the functions
off, 1002000 and 1003000 only showed a page and the guards 501 and 502 fought like any guard. The faction manager 500 did not ask for the
switch: who chose a side there was given a colour and a title and was sent to the place of the side.

**The owner of a server:** an old file in `config/Custom` stops the start (§3). Who had switched a function on loses it:

- what it has already given stays with the characters: titles, noblesse, levels, gold bars, items;
- gold bars (3470) are an item of the client and stay in the bag, but nobody changes them back into adena.

**Security.** None of the three functions that sound like it guards anything today:

- **WalkerBotProtection** is one comparison of the first word of a whisper. Without it such a line is a whisper like any other, as today. The
  checks of length, pace, jail and chat ban, the list of ignored players and the word filter stand beside it and stay.
- **PasswordChange** does not protect an account, it is the only way to change a password in the game. Without it a player cannot do so, as
  today with the shipped file. No page describes a way for the owner of a server either; that is an issue of its own. Login, the storing of
  hashes and the second password of the character selection do not use the change.
- **MerchantZeroSellPrice** sets the price at which a merchant buys to 0. Without it a merchant pays half of the reference price, as today.
  The limit of adena and the check of the sum are in the sale itself and stay.

## 3. The settings

**Each settings class and its `.ini` go in one task, after the functions.** All of them stand in one list, `ConfigLoader.SETTINGS`; a line in
every task would put all the tasks in a row. Until then a class that nobody asks is loaded, which harms nothing. That task is long, 41 files,
but 28 of them are only deleted.

> 🤖 Machine decision, 2026-12-25: the settings files and the texts are cleaned by one last task each, instead of by the task of each function.
> Not validated by a human.

**An old file stops the start,** as every file that has moved (`moved-settings.txt`, spec 002 §4): an owner who believes in a function that is
gone runs another server than they think. Nothing is built for it: the table already has settings without a successor (`TerritoryWar.ini |
PlayerMinLevel | (no setting any more, ...)`), and these files get lines of the same kind, one for each switch, not for each key. The line
names the switch, since the message shows only this text and the value; where the key is only `Enabled`, it names `DelevelManager` or
`NoblessMaster` instead:

`Custom/Banking.ini | BankingEnabled | (no setting any more, the function of BankingEnabled is gone) | False`

| File | Switches |
| --- | --- |
| `Banking.ini` | `BankingEnabled`, `BankingAutoConvert` |
| `CancelReturn.ini` | `CancelReturn` |
| `CommunityBoard.ini` | `CommunityEnableDelevel` |
| `DelevelManager.ini`, `NoblessMaster.ini` | `Enabled` |
| `FactionSystem.ini` | `EnableFactionSystem` |
| `FakePlayers.ini` | `EnableFakePlayers` |
| `FindPvP.ini` | `EnableFindPvP` |
| `HellboundStatus.ini` | `HellboundStatus` |
| `PasswordChange.ini` | `AllowChangePassword` |
| `PvpRewardItem.ini` | `RewardPvpItem`, `RewardPkItem` |
| `PvpTitleColor.ini` | `EnablePvPColorSystem` |
| `RandomSpawns.ini` | `EnableRandomMonsterSpawns` |
| `StartingTitle.ini` | `EnableStartingTitle` |
| `WalkerBotProtection.ini` | `L2WalkerProtection` |
| second step: `FreeMounts.ini` | `EnableFreeStrider`, `EnableFreeWyvern` |
| second step: `MerchantZeroSellPrice.ini` | `MerchantZeroSellPrice` |
| second step: `Rebirth.ini` | `RebirthAllow` |

The start names a switch that was on; of a file whose switches are off it says that it holds only the values we shipped.

> 🤖 Machine decision, 2026-12-25: the start refuses these files too, instead of ignoring them. Not validated by a human.

**A file that has moved by parts** is no longer among them once `CommunityBoard.ini` is gone. `GameSettings.STILL_READ`, the second parameter
of `MovedSettings.check` and the lines in `MovedFileException` and its message go in the same task, as their TODO says.

**`FactionSystemConfig` and `FakePlayersConfig`** stay without a file and without `load`, as constants for the code of the second step (§7): four
names of the first (`FACTION_SYSTEM_ENABLED = false`, `FACTION_GUARDS_ENABLED = false`, `FACTION_GOOD_TEAM_NAME = "Good"`,
`FACTION_EVIL_TEAM_NAME = "Evil"`), six of the second, all `false`: `FAKE_PLAYER_AGGRO_FPC`, `FAKE_PLAYER_AGGRO_MONSTERS`,
`FAKE_PLAYER_AGGRO_PLAYERS`, `FAKE_PLAYER_AUTO_ATTACKABLE`, `FAKE_PLAYER_CAN_DROP_ITEMS`, `FAKE_PLAYER_CAN_PICKUP`. A constant cannot be set, so
no test may still assign one: `HostilityTest`, `ChatChannelsTest`, `SelectCharacterHandlerTest` and `DeathTest` lose that with the cases of
their functions.

`ConfigReloadTest` plays its cases with `Rebirth.ini` and `Banking.ini`; `FreeMounts.ini`, which is read before `Rebirth.ini` too, takes the
place of the second, with `EnableFreeStrider = True` as the changed value and `EnableFreeStrider = maybe` as the bad one.

## 4. The change of a password

It reaches through both servers. The way back from the end:

| Where | Goes |
| --- | --- |
| scripts | the command `ChangePassword` and `html/mods/ChangePassword.htm` |
| game server, asking | `LoginService.changePassword`, `LoginPort.changePassword` with its two test ports, sending in `LoginServerLink` |
| game server, answer | `PasswordChangeResult` with its handler, receiving in `LoginServerLink`, the waiting requests in `OnlineAccounts` and `LinkLostHandler` |
| `gslink.proto` | `ChangePassword`, `PasswordChangeResult`, `PasswordChangeOutcome` |
| login server | the case in `GameServerLink`, `AccountService.changePassword` with `servedVariants`, `PasswordChangeOutcome`, `AccountRepository.findPassword`, `LoginVariant.carriesPassword` |

The game server goes first, then the messages with the login server. In between `LoginServerLink.accountOf` still names the case
`PASSWORD_CHANGE_RESULT`, because a `switch` that gives a value has to name every message; it goes with the message.

- **Stays:** `AccountRepository.replacePassword`, by which a login renews a weak hash. `SessionAddress.Request` and
  `OnlineAccounts.requester`, now for a waiting login only. The second password (`SecondaryPasswordAuth.changePassword`) is another thing.
- **The numbers and names in the proto are `reserved`** (8 `change_password`, 5 `password_change_result`), so that nobody gives them a new
  meaning.
- **Both servers are updated together.** A login server of this version reads the request of an older game server as an empty message and ends
  the link. Only a game server with the command switched on sends it.
- `runOnDatabaseLane` no longer needs to say whether it took the work: only the password change asked.
- `AccountRepositoryTest` reads the stored hash by `findPassword` where it tests `replacePassword`; it takes the account by its login instead.
- Two tests of `GameServerLinkTest` use a waiting password change to fill the database lane. What they prove stays, with an access level
  change in its place: a full lane drops the next command and keeps the stream, and a login does not wait behind the lane.

> 🤖 Machine decision, 2026-12-25: the messages leave the link too, instead of a login server that answers a request nobody sends. Not
> validated by a human.

## 5. The functions one by one

**Commands and a link** (`MasterHandler`): `Banking`, `HellboundStatus`, `ChangePassword`, `FindPvP` and the script `BankingAutoConvert`. The
event `OnPlayerItemAdd` stays, `Transmog` listens to it. `PageLinksOfTheDatapackTest` counts the links without an action type: the page
`ChangePassword.htm` held one, so `UNPARSED` goes from 2,675 to 2,674. In the second step it goes to 2,672: the two pages of
  Rebirth hold one each.

**Small switches in the server**

- `SendChatHandler`: the list of commands, `isWalkerCommand` and the question. A whisper goes on to the next check. A dot command is still
  taken out before the ban and the chat log, but no longer because it may hold a password: the comment says only that it is no talk.
- `CreateCharacterHandler`: `setTitle(null)` stays, a new character has no title.
- `Spawn.initializeNpc`: the block that moves the monster. A spawn at a point stands at its point, one in a territory at a random place of it,
  a monster on the height of the ground. `Spawns.spawn` no longer has to put a monster back. `WalkingManager.isTargeted` stays, `Npc` asks it.
- `Spawn.spawnLocation` stays: a place set by `setXYZ` after the first appearance counts for nothing today, and that is not changed here.
  Its reason is another one then, so a comment that names the random places is written anew, and the cases of `SpawnTest` that switch them
  on go, those of #910 included.

**Cancelled effects** (`DispelAll`, `DispelByCategory`, `DispelBySlotProbability`): what stands under "off" today is the whole effect. The
number of draws and their order stay: in `DispelBySlotProbability` one for each type it names, in `DispelByCategory` those of
`Formulas.calcCancelStealEffects`. No test covers the three, so they get one before they are changed.

**Two service NPCs:** the scripts `DelevelManager` and `NoblessMaster`, their pages and the templates 1002000 and 1003000. Neither is in the
spawn data.

**Delevel of the Community Board:** `_bbsdelevel` leaves the commands, the service question and `onCommand` of `HomeBoard`; three pages under
`CommunityBoard/Custom/delevel` and the button in `navigation.html` go. A client that sends the command gets what every unknown one gets.

**Rewards and titles for kills:** the classes `KillRewards` and `PvpTitles` with their callers in `Death`, `Npc`, `Kills`, `PlayerWorldEntry`
and `AdminEditChar` (`//setpvp`). The announcement of kills (`l2nx.pvp.announcements`) stays.

## 6. The two big ones

### FactionSystem

- **Chat.** `ChatRules` and `ScrambledText` go, `ChatChannel` loses `factions`, the audience of a channel hears everything but what the ignore
  list keeps back. The same in `Whispers` and `RoomAnnouncements`, whose `tell` no longer needs the owner. Spec 011 loses the rule in D9,
  the column of the table, the sentence about players without a faction, and the password as a reason in D12.
- **Fights.** `Kills`: whoever kills somebody without a flag is a murderer; the check of what the killer wears stays. `PvpFlag.raiseAgainst` and
  `Hostility` no longer ask for the side. Guards attack who has karma. `FactionSides.areOnOneSide` and `areOpposed` have no caller then and go.
  `Hostility.isOfOtherFaction` stays for `TargetChoice` alone and answers false (§7).
- **The world.** The script with its two pages; the NPC 500 and the guards 501 and 502 with their pages; in `World` the two maps of players by
  side; the limit at the choice of a character with its page; the place of a new character; the welcome at the entry; the place after a death
  in `MapRegionData`; the refusal in `Unstuck`.
- **The list of characters.** `good` and `evil` of `CharacterSummary`, and `faction` where the list reads it.
- The event "faction call" and `addFactionCallId` of the old scripts have nothing to do with it: they tell that an NPC calls its kind for help.

### FakePlayers

With the switch off no template of a fake player is loaded today, so `isFakePlayer()` is false for everything in the world and each branch
behind it is dead.

- **Names.** `FakePlayerData` with its question at the choice of a name and at a whisper.
- **Data.** The templates 80000 and 81001, the spawn file, the route `FPC_Giran_Evi`, the element `fakePlayer` in `npcs.xsd` and its reading.
  An unknown NPC in a spawn file or on a route stops the start, the ids 80000 to 89999 included, which were passed over in silence. The three
  NPCs of the event "capture the flag" (82016 to 82018) lie in that range, have templates and are not touched.
- **`//spawn` with a number no NPC has** fails today at the question for a fake player, and the game master gets the page of the command.
  Without the question it comes to the answer that is there for it: the target cannot be found.
- **Sight.** An NPC is always shown as an NPC: `PlayerShown.of(Npc)`, the view `FakePlayer`, and in `Npc` the packets, the shots, the
  death that counted as that of a player, and `isFakePlayer`. `WorldObject.isFakePlayer` stays and answers false until its last caller goes.
- **Fights.** `Blow`, `Hits`, `Death`, `Hostility`, `Skill`, `CreatureAI`, `EventDropManager` and the script `PvpFlaggingStopTask`.

Other servers in the feature map still have these functions. Its entries stay; nx-l2 leaves their column of builds and its paths, and the
notes say that it has dropped them. Where something else of ours stands in the same entry, as the script `RandomSpawn` or the chat, nx-l2 stays
with that. The paths of the settings file and class go together with the others, before the files do; only `character.md` and the rewards in
`pvp.md` wait for the task of the settings, since other tasks change these pages.

> 🤖 Machine decision, 2026-12-25: the entries of the feature map stay without nx-l2, instead of being deleted: the map compares several
> servers. Not validated by a human.

## 7. The second step

What is left of five functions, and one name, goes in a step of its own (group 8 of the tasks). In between the tree compiles, and what the
first step has touched cannot be switched on.

| Function | Second step |
| --- | --- |
| FreeMounts | all of it: the grant of the skills 49991 and 49992, the skills, the settings |
| MerchantZeroSellPrice | all of it: one question in the price of a merchant, the settings |
| Rebirth | all of it: the bypass, the manager, NPC 70001, pages, texts, settings, the rows of a character |
| WalkerBotProtection | the reason "a command of a walker" of the log of refusals, which nobody writes any more |
| FakePlayers | the branches behind `isFakePlayer()` in the AI, the attack, the drop and the report of bots, dead by then; `FakePlayerHolder` |
| FactionSystem | `Hostility.isOfOtherFaction` and what asks the same for a guard, dead by then; the stored side, `FactionSides` and `Faction` |
| pages | the line about random places of monsters and the note on moved files in `operations.md` (en, ru); the change of a password in spec 006 |

Until then `operations.md` names a file that is gone. Who follows it is stopped by the start (§3).

> 🤖 Machine decision, 2026-12-25: FreeMounts, MerchantZeroSellPrice and Rebirth go as a whole in the second step, and FakePlayers and
> FactionSystem are split, instead of all five waiting for it: the first step takes the two out of 43 classes. Not validated by a human.

After them `ServerConfig` with `hexid.txt` is the only one that uses `ConfigReader`. `ConfigLoader.SETTINGS`, the `.ini` half of
`ConfigReload` and `ConfigFiles`, and in `ConfigReader` everything `ServerConfig` does not call go with the last `.ini`.
`ConfigLoader.init` and `reload` would only hand the call on, so their callers ask `ServerConfig.load` and `ConfigReload` themselves.

**A reload of the settings puts nothing back any more.** It used to assign static fields one by one and had to undo them when a later value
was bad. What is left is checked before the swap: the values as they are read, the items they name right before they are put in place.

**What only these functions asked goes with them,** though no task names it: the getters of three skill trees in `SkillTreeData` (Rebirth), the
clan of an NPC by its name in `NpcTemplate` and `NpcData` (FactionSystem), the sex of an NPC in `NpcTemplate` with `Sex.ETC` (FakePlayers; the
data files keep the element, nobody reads it).

## 8. Saved data

The baseline is edited in place (spec 006); no migration is written.

| What | Step | Who had it filled |
| --- | --- | --- |
| nothing | first | - |
| column `characters.faction` with its check, the enum `Faction` | second | a server with the factions on; one whose game master had called the NPC 500 (§2) |
| table `character_rebirths` (`character_id`, `rebirth_count`, `selected_skill_ids`) with its check | second | a server with rebirth on |

Both leave `held-constraints.txt` too. Between the steps the column is read and written as today, `NULL` for a character without a side.

## 9. How the kept behaviour is proved

A deletion gets no test that the deleted thing is absent. The tests of the kept half are there already, but for these places:

| New | Pins |
| --- | --- |
| `DispelTest` (scripts) | written against the old classes first: which effects go for each of the three, that a raid and a dead one keep theirs where they do today, the chance at its border, the transformation that ends |
| `UnstuckTest` (scripts) | `/unstuck` begins the escape for an ordinary player and refuses in jail |
| a case of `BotReportTableTest` (second step) | a report on an NPC counts for nothing |
| a case of `ConfigReloadTest` (second step) | a reload puts the settings and the words of the chat filter in place, and names what needs a start |
| a case of `SpawnTest` | a monster of a point spawn stands at its point at every respawn, with a fixed and with a random heading |

- Cases that switch a function on go with it. Where such a case is the only one that proves something else, it is rewritten: the two of §4.
- `MapRegionData` has no unit test; the scenes of the started server play a death and the way to town.
- The outcome of an unknown NPC in a spawn file is a scene of the started server (`ScriptScenes`), which loses its exception for 80000.

> 🤖 Machine decision, 2026-12-25: no delta specs, since no living spec names any of these functions and the game with the shipped files stays
> the same. Not validated by a human.

## 10. Cost on the world loop

Only less: a question in every blow, every flag, every line of chat and every look of a guard falls away, and a filter over the audience of
each line. Nothing new runs.

## Open questions

None.
