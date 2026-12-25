# Tasks

Groups 1 to 6 are independent of each other but for the tasks named in brackets, which change the same files. Group 7 comes after them,
group 8 is the second step, group 9 comes after each of the two. After every task the tree compiles and the light tests of
what it touched are green. In the feature map a task removes the paths of the function, those of its settings included (`FeatureMapPathsTest`),
and says that nx-l2 has dropped it; `character.md` for titles and `pvp.md` for rewards wait for 7.2.

## 1. Commands, and the change of a password

- [ ] 1.1 `Banking` with `BankingAutoConvert`, `HellboundStatus`, `ChangePassword` with its page, and `FindPvP` are deleted and leave
      `MasterHandler`; `UNPARSED` of `PageLinksOfTheDatapackTest` is one less (design §5)
- [ ] 1.2 The game server no longer asks for a change of password: `LoginService`, `LoginPort`, `LoginServerLink` and the two test ports
      (design §4) (1.1)
- [ ] 1.3 The answer goes in the same step: `PasswordChangeResult` with its handler, `OnlineAccounts`, `LinkLostHandler`, `LoginServerLink`
- [ ] 1.4 The login server and `gslink.proto`: the messages, `AccountService.changePassword` and what only it used; the numbers are reserved;
      two tests of the database lane use another command; the last case in `LoginServerLink` and its test; spec 008 (1.3)

## 2. Small switches

- [ ] 2.1 WalkerBotProtection, StartingTitle and RandomSpawns leave `SendChatHandler`, `CreateCharacterHandler`, `Spawn` and `Spawns`; a case
      of `SpawnTest` for the point spawn (design §5)
- [ ] 2.2 `DispelTest` against the old effects, then CancelReturn leaves the three (design §5, §9)

## 3. Services

- [ ] 3.1 The NPCs `DelevelManager` and `NoblessMaster`: script, pages, template
- [ ] 3.2 The delevel of the Community Board: `HomeBoard`, three pages, the button (design §5)

## 4. Kills

- [ ] 4.1 `KillRewards` and `PvpTitles` with their callers (design §5)

## 5. FactionSystem

- [ ] 5.1 The chat: no channel, whisper or announcement asks for a side; spec 011 (design §6)
- [ ] 5.2 The fights: `Kills`, `PvpFlag`, `Hostility` but `isOfOtherFaction`, two methods of `FactionSides` (4.1, 5.1)
- [ ] 5.3 In the same step the script, the NPCs 500 to 502, their pages, the refusal in `Unstuck` with `UnstuckTest` (1.1)
- [ ] 5.4 `World`, `MapRegionData`, the choice, the creation and the entry of a character (2.1, 4.1, 5.3)
- [ ] 5.5 In the same step the list of characters no longer reads the side

## 6. FakePlayers

- [ ] 6.1 The names: `FakePlayerData`, `CharacterNames`, `Whispers` (2.1, 5.1)
- [ ] 6.2 In the same step the data and its reading: templates, spawn, route, schema, `NpcData`, `SpawnData`, `WalkingManager`, `AdminSpawn`
- [ ] 6.3 The sight: `Npc`, `PlayerShown`, the view `FakePlayer`, the clicks, `Kills.canBeMurder` (4.1, 5.2, 6.2)
- [ ] 6.4 The fights: `Blow`, `Hits`, `Death`, `Hostility`, `Skill`, `CreatureAI`, `EventDropManager`, `PvpFlaggingStopTask` (4.1, 5.2, 6.3)

## 7. Settings and texts

- [ ] 7.1 The texts nobody shows any more leave `ServerText`, `ScriptText` and the four languages (1.3, 3.2, 5.1, 5.3, 5.4)
- [ ] 7.2 The 13 settings classes and 15 `.ini` files, `ConfigLoader`, the lines of `moved-settings.txt`; `FactionSystemConfig` and
      `FakePlayersConfig` become constants; `ConfigReloadTest` takes `FreeMounts.ini`; spec 002 and the feature map (design §3) (1.1, groups 2
      to 6)
- [ ] 7.3 In the same step no file moves by parts any more: `GameSettings.STILL_READ`, `MovedSettings.check`, `MovedFileException` and its message

## 8. The second step

- [ ] 8.1 FreeMounts: the grant, its source, the two skills in `mount_skills.xml`, settings, feature map
- [ ] 8.2 MerchantZeroSellPrice: the question in the price, the case that switches it on, settings, feature map
- [ ] 8.3 Rebirth, the function: the bypass, `RebirthManager` and its callers, NPC 70001 with its two pages, 23 texts, settings, feature map
- [ ] 8.4 Rebirth, the saved half: `Rebirths`, `CharacterRebirth` with its repository, the part in `CharacterParts`, the two fields of
      `StoredCharacter`, the table and its line in `held-constraints.txt`, `rebirth` in spec 003 (8.3)
- [ ] 8.5 FakePlayers, the rest: every caller of `isFakePlayer`, then `WorldObject.isFakePlayer` itself; the drops left for a fake player;
      `FakePlayerHolder` with its two fields in `NpcTemplate`; `FakePlayersConfig`; the cases in `TargetChoiceTest` and
      `BotReportsAggregateWriteTest`
- [ ] 8.6 FactionSystem, the rest: the guards of a side with `Hostility.isOfOtherFaction`; the stored side: `FactionSides` with its slice and
      its name in `SliceLayoutRules`, `Faction`, `CharacterEntity`, `CharacterRepository`, the column and its line in `held-constraints.txt`;
      `FactionSystemConfig`; the cases in `PlayerScenes` and `CharacterRepositoryTest`; guards of a side and fake players leave spec 003
- [ ] 8.7 The reason "a command of a walker" of the log of refusals
- [ ] 8.8 The last `.ini` is gone: `ConfigLoader.SETTINGS`, the `.ini` half of `ConfigReload` and `ConfigFiles`, what `ServerConfig` does not
      call in `ConfigReader`, the folder `config/Custom`; every page and spec that still names one of the files or functions, among them
      `operations.md` (en, ru: random places of monsters, the rest of `Custom/`, the note on moved files) and spec 006 (8.1 to 8.6)

## 9. On the merged tree, after groups 1 to 7, and again after group 8

- [ ] 9.1 The architecture tests of `chronicles/high-five/boot`: `BankingAutoConvert`, `DelevelManager`, `NoblessMaster`, `FactionSystem` and
      `PvpFlaggingStopTask` leave the frozen list of old scripts in `archunit-store`; the pinned counts are set to the numbers found
- [ ] 9.2 The lists by name: `FactionSystem` and `FindPvP` in `PlayerWalkArchitectureTest`, `FactionSystem` in `ServerTextArchitectureTest`,
      `NoblessMaster` in `ScriptRules`, and whoever else the tests no longer find
- [ ] 9.3 The tests with a database: `CharacterRepositoryTest`, `AccountRepositoryTest`
- [ ] 9.4 The server starts with the shipped files (`boot:test`), and refuses to start beside an old `Custom/Banking.ini` with
      `BankingEnabled = True`, naming it
