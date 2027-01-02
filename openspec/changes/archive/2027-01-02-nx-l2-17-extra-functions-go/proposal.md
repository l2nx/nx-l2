# Seventeen functions no High Five server has are deleted

## Why

- `config/Custom` still holds settings of 17 functions that came with L2J Mobius and that no original High Five server has: a bank, rebirth,
  fake players, two factions and others (design §1).
- All of them are off in the files we ship, but their code stands in the middle of combat, chat, spawning, the entry into the world and the
  character rows. Whoever changes one of these has to read it and to keep it working.
- They are also the last settings that still live in `.ini` files. #17 asks which of them stay: none.

## What Changes

- These functions go, with their settings, scripts, NPCs, pages, texts and tests: FindPvP, HellboundStatus, MerchantZeroSellPrice,
  PasswordChange, WalkerBotProtection, FreeMounts, StartingTitle, RandomSpawns, Banking, CancelReturn, DelevelManager, NoblessMaster,
  FakePlayers, PvpRewardItem, FactionSystem, PvpTitleColor, Rebirth.
- With DelevelManager goes the delevel of the Community Board: `CommunityEnableDelevel`, `CommunityDelevelPrice`, three pages, one button.
- An old file of such a function in `config/Custom` stops the start and says that the function is gone (design §3).
- It happens in two steps. Twelve functions and most of FakePlayers and FactionSystem go in the first; the rest of these two, FreeMounts,
  MerchantZeroSellPrice and Rebirth in the second (design §7).

The game behaves as it does today with the shipped files. What an owner, a game master or a player can notice is in design §2.

## Impact

- **Code:** `chronicles/high-five/server`, `chronicles/high-five/scripts`; `login/server` and `libs/gslink` (the change of a password);
  `libs/boot` (a check nobody needs any more).
- **Data:** NPCs, one spawn, one route, pages, texts in four languages.
- **Link between the servers:** two messages go. The game server and the login server are updated together (design §4).
- **Database:** nothing in the first step. In the second the column `characters.faction` and the table `character_rebirths`.
- **Client protocol, HTTP API, other repositories:** none.

## Out of scope

- The other additions of Mobius that became properties with #17: champions, premium, the shared part of the Community Board, auto play.
- A new way to change the password of an account.
