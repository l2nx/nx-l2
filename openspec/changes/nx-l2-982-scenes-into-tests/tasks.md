# Tasks

Each group is a batch of its own, and each task follows design §1: for each of its points the test is red with the fault and green without it, and the report says so. Every batch ends with its
check: the whole test suite is green, `boot:test` too, and the scenes of the batch have been played red and green.

Groups 1 and 9 come first, beside each other. Groups 2, 3 and 4 need nothing of group 1 and can go beside it. Groups 5 and 6 come after group 1, group 7 after the four changes it names. Group 8 comes after groups 1
to 6 and 9.

In a group, tasks that share a file go in the order of their numbers: 1.1 and 1.2 (`RecordedFight`), 1.3 to 1.7 (`PlayerScenes`), 4.1 and 4.2 (`HuntsTest`), 5.7 to 5.9 (`SiegeScenes`), 6.4 and 6.5
(`ScriptScenes`), 7.1 to 7.3 and 7.5 (`GraciaScenes`). All others are independent of each other.

**Files that group 9 shares with groups 1 to 6.** Group 9 edits them only where an assertion is missing, the others add to them:

| Task | File | Also edited by |
| --- | --- | --- |
| 9.3 | `PlayerLoadTest` | 3.3 |
| 9.13 | `CombatScenes` | 6.1 |
| 9.14 | `SiegeScenes` | 1.1, 5.7 to 5.9 |
| 9.15 | `FortSiegeTest` | 5.2 |
| 9.16 | `PlayerScenes` | 1.3 to 1.7 |
| 9.16 | `RaidScenes` | 6.2 |
| 9.17 | `ReflectionScenes` | 6.3 |

So group 9 goes to main before groups 3, 5 and 6. Between it and group 1 whichever is ready first goes, and the other is rebased over it: they meet in `PlayerScenes` (9.16) and `SiegeScenes` (9.14) alone.
Tasks 9.1, 9.2, 9.4 to 9.12, 9.18 and 9.19 share no file with groups 1 to 7.

## 1. The tools, and the player on the started server

- [ ] 1.1 `RecordedFight` follows a link of the last page, puts a character through its whole entry and says whether a player was told a message; `ClanOfAScene` in `SiegeScenes`, which `PathOfALord` uses at
      once (design §2.1). Before all others of the group
- [ ] 1.2 At the end of every scene each system message has the parameters of its text (design §2.2). After 1.1. The scenes that turn red are read one by one
- [ ] 1.3 `ComingBack`: who comes in dead, the hardware of the account, the window of the languages (design §3). After 1.1
- [ ] 1.4 `WhatOthersSee`: the gait, the other shape and the sign of a store (design §3)
- [ ] 1.5 `ServitorsOfThePlayer`: a golem with its window, and a wolf by its collar (design §3)
- [ ] 1.6 `FightsOfPlayers`: two duels in a row; `LoadCarried`: the icons of load and weapon (design §3)
- [ ] 1.7 `PlacesBeyondTheWorld` and `LineInTheWater`; `InventoryDecodersTest`: counts below zero are read (design §3)

## 2. Clans, parties and the chat

- [ ] 2.1 The answer to a clan: no keeps out, yes brings the window and tells the others (design §4.1)
- [ ] 2.2 The reputation reaches every member; a crest comes as it was sent (design §4.1)
- [ ] 2.3 With a database: who has joined is stored in the clan, and who is dismissed while leaving stays out (design §4.1)
- [ ] 2.4 Who hears a shout, the general chat, a clan line and the chat of a room (design §4.1)
- [ ] 2.5 A drop during an invitation, and the windows of a party when one goes (design §4.1)
- [ ] 2.6 Both are told why a duel does not begin (design §4.1)
- [ ] 2.7 A blow at a pet flags (design §4.1)

## 3. Goods, services and vehicles

- [ ] 3.1 The auction of items: who cannot pay, the difference, one return, the end at its time (design §4.2)
- [ ] 3.2 With a database: the things of a dead pet are there once, whenever its master leaves (design §4.2)
- [ ] 3.3 The list of the classes after each change (design §4.2)
- [ ] 3.4 The empty airship, and who sees a passenger leave a boat (design §4.2)
- [ ] 3.5 A fish bites (design §4.2)
- [ ] 3.6 The certificates of 65 to 80 (design §4.2)
- [ ] 3.7 A recipe is learned from its item (design §4.2)
- [ ] 3.8 The link of the freight (design §4.2)
- [ ] 3.9 `.lang` (design §4.2)
- [ ] 3.10 The hourglass once in twenty hours, and the price of the stick of the gatekeeper (design §4.2)
- [ ] 3.11 Two players, each in a mine of its own (design §4.2)

## 4. Quests by hunting

- [ ] 4.1 `HuntsTest` with its course and Q00036, Q00157, Q00277, Q00278, Q00291, Q00295, Q00297 and Q00303 (design §5)
- [ ] 4.2 `HuntsTest`: Q00313, Q00319, Q00356, Q00379, Q00431, Q00432 and Q00623 (design §5). After 4.1
- [ ] 4.3 `TrophiesForSaleTest`: Q00317, Q00338, Q00661 and Q00688 (design §5)
- [ ] 4.4 The News Informer settles Q00640 (design §5)

## 5. Sieges and wars

- [ ] 5.1 The two lines of the combat zone (design §6)
- [ ] 5.2 A fort is besieged again after its siege (design §6)
- [ ] 5.3 The gates of a hall and of a castle are whole when a siege begins (design §6)
- [ ] 5.4 Headquarters that are struck and broken (design §6)
- [ ] 5.5 The ward and the catapult of a territory (design §6)
- [ ] 5.6 A healer heals a guard that fights (design §6)
- [ ] 5.7 `GuardsOfASiege`: archer, captain, healer, the blow back, the way home, who comes later (design §6). After group 1
- [ ] 5.8 `GuardsOfASiege`: the end of the siege of a fort; `HeadquartersAtACastle` (design §6)
- [ ] 5.9 `WarOfTheTerritories`: begin, kill and end (design §6)

## 6. Monsters, instances and the world

- [ ] 6.1 `MonstersOfTheDatapack` and the blink of `HitsNobody` (design §7)
- [ ] 6.2 Valakas after a restart, before and after his time (design §7)
- [ ] 6.3 The Dimensional Rift: its price, and one of two who leaves the game (design §7)
- [ ] 6.4 `HuntOfANewQuest` by the packets of a client (design §7). After group 1
- [ ] 6.5 `AdminReloadTest`: the menu and the usage; `FileReloads`: the listing and the access level (design §7)
- [ ] 6.6 Swimming away from an edge and up a steep slope, on cells built by hand (design §7)

## 7. Dungeons whose scripts are rewritten

After `nx-l2-384-gracia-halls`, `nx-l2-384-heart-of-infinity`, `nx-l2-384-seed-of-destruction`, `nx-l2-384-tower-of-naia` and group 1.

- [ ] 7.1 `AttackOnTheHallOfSuffering`: the entry, the five rooms, the twins, the way back and the second visit (design §8)
- [ ] 7.2 `AttacksOnTheHeartOfInfinity`: the tumor at the entrance, and the word of the second leader (design §8)
- [ ] 7.3 `BattleOfTheMountedTroops` (design §8)
- [ ] 7.4 `FloorOfRanku` (design §8)
- [ ] 7.5 The held points of the halls of Gracia (design §10.2)

## 8. Held points: the other areas

After groups 1 to 6 and 9. Each task proves the points of its area by faults of its own choice (design §10), and adds an assertion only where a test stays green.

- [ ] 8.1 Clans
- [ ] 8.2 Parties, requests and duels
- [ ] 8.3 Whispers and the trade channel
- [ ] 8.4 Sales of buffs, stores that stay behind and the own warehouse
- [ ] 8.5 The bag and the ground
- [ ] 8.6 Classes, effects and the load
- [ ] 8.7 Fights, flags and deaths
- [ ] 8.8 Monsters and raid bosses
- [ ] 8.9 Sieges
- [ ] 8.10 Quests and the scripts of NPCs
- [ ] 8.11 Instances
- [ ] 8.12 Movement, views and vehicles
- [ ] 8.13 Entry, exit and saving
- [ ] 8.14 Alliances and clan wars
- [ ] 8.15 Rooms
- [ ] 8.16 Crafting, auctions and services
- [ ] 8.17 The scripts of sieges and of the war of the territories
- [ ] 8.18 The login server and pets

## 9. Held points: what waits for nothing

First, beside group 1, and before groups 3, 5 and 6. Each task as in group 8 (design §10.1).

- [ ] 9.1 Friends, stored for both
- [ ] 9.2 Who is blocked
- [ ] 9.3 Questions and their answers, and the row of the player
- [ ] 9.4 The rows of items: by mail, and on the ground
- [ ] 9.5 Enchanting, and a cursed weapon
- [ ] 9.6 Private stores
- [ ] 9.7 The seat of an owner of a store
- [ ] 9.8 Shops
- [ ] 9.9 Exchange by a list, and the lottery
- [ ] 9.10 Exchanges between players
- [ ] 9.11 Warehouses
- [ ] 9.12 Casts, scrolls and trainers
- [ ] 9.13 Casts as others see them, and effects taken off
- [ ] 9.14 A hall that clans fight for by flags
- [ ] 9.15 The registration for a fortress
- [ ] 9.16 The cavern of Zaken
- [ ] 9.17 Minions that come back, and the elpy of the Tower of Naia
- [ ] 9.18 The gift of the newbie guide
- [ ] 9.19 A connection that is cut in a fight
