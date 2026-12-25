# The chamberlains of the castles, the class masters and six scripts of `custom` on the script API

## Why

Nine more files still extend the old `Quest` classes (l2nx/nx-l2#384), and only four of them are scripts of NPCs that stand in the world with the
shipped settings:

- `CastleChamberlain` is the window of a lord into the castle: report, tax, vault, gates, traps, rented functions, items and manor. It is one
  method of 700 lines that reads its links word by word, and it moves adena between the lord and the castle by itself.
- `ClassMaster` reads its own file, pays, rewards and changes classes, all inside a script. It is off in the shipped settings.
- `EchoCrystals`, `ShadowWeapons` and `RaidbossInfo` are small NPC scripts that keep to the old classes for no reason.
- `Transmog` keeps a second copy of what the server knows already. It is off in the shipped settings, and its NPC stands nowhere.
- `SubClassSkills` and the two handlers of `SellBuff` are no NPC scripts at all. They extend `Script` only to be found at the start.

## What Changes

- `CastleChamberlain`, `ClassMaster`, `EchoCrystals`, `ShadowWeapons`, `RaidbossInfo` and `Transmog` are rewritten under their names as `Script`.
- `SubClassSkills` goes. The slice `skill`, which keeps the certificates, looks them over itself when a character enters the game.
- The two handlers of the sale of buffs move to the other handlers, and `MasterHandler` registers them when the setting is on.
- The script API gets what these scripts are the first to need: what a player types into a link, links on a page of no NPC, tags in a place of a
  page, a page in the window of the community board, and hooks for what happens to any player (design §2).
- What a lord pays goes into the slice `residence`, what a class master does into `subclass`, and the looks a player has collected into `item`.

Prices, checks and their order, places, lines and times stay as they are. A player notices nothing.

## Impact

- **Code:** `chronicles/high-five/scripts` (the nine files, `handlers`), `chronicles/high-five/server` (`script`, `residence`, `siege`,
  `subclass`, `skill`, `item`, `raidboss`, `world/movement`, `managers/Transmogs`).
- **Data:** one page of `Transmog`.
- **Settings, API, database, other repositories:** none.

## Out of scope

- The other files of `scripts/custom`: they are deleted or rewritten by changes of their own.
- `SkillTransfer`, `Q00255_Tutorial` and the other old scripts that could use the new hooks: each has a change of its own.
- The windows of the sale of buffs (`SellBuffsManager`) and the links of the old handlers: they move with the slice `trade`.
- Moving `config/ClassMaster.xml` into the properties of the server.
- Repairing what the old scripts do oddly: this change keeps it, a repair is a change of the game with an issue of its own.
