# The quests of the territory war on the script API

## Why

Nineteen quests and the class above them still extend the old `Quest` class (l2nx/nx-l2#384). Together they are one feature, and what it is is hard to see:

- `TerritoryWarSuperClass` is four things in one class: the quest for a territory, the quest to protect an NPC, the quest to slay enemies, and the outposts. Which of them an object is, its number tells.
- The nineteen classes below it hold nothing but numbers. A loader puts them into three static maps, and the superclass asks the maps.
- `TerritoryWarManager` finds the script by its name to tell it that a war begins or ends, and the server plans its wars only because the script asks for it at the start.
- A begin, an end and the first blow at a protected NPC each walk over everybody online. The experience for a fallen catapult goes out in one pass of the world loop, which may take 50 ms at most.
- The death of a player reaches the script by a list each player carries for it, and nothing else uses that list.

## What Changes

- One script `TerritoryWarQuests` with three tables replaces the twenty-one classes (design §3). The names and numbers of the nineteen quests stay, since the characters keep them.
- The slice `territory` tells two facts, `TerritoryWarBegan` and `TerritoryWarEnded`, and answers what the script asks: who fights, for which territory, who gets a point (design §2).
- A script may keep quests in the log of the client that no NPC gives (`Quests.defineForTheLog`, found by `Quests.byName`), and begin and end them by itself (design §2).
- A script hears of a death by the fact the server publishes already, `CreatureDied`. The list each player carried for it goes (design §2, §12).
- The server takes up its wars at the start by itself (design §2).
- The experience for a fallen catapult and for a captured ward goes to the fighters in turns.

Chances, numbers, places, lines and times stay as they are. The rules of the war a player can rely on are in design §9.

## Impact

- **Code:** `chronicles/high-five/scripts` (`quests/TerritoryWarScripts`), `chronicles/high-five/server` (`territory`, `TerritoryWarManager`, `mechanics/siege/TerritoryWard`, `WorldLoader`, `quest`, `world/combat`, the NPC type `TerritoryStructure`, `Playable`, the old `Quest` and
  `QuestState`).
- **Data:** the catapults and the Supplies Safes are NPCs of the type `TerritoryStructure`.
- **API, database, settings, other repositories:** none. The names of the quests and the day of their rewards are stored as before; the numbers of a hunt are kept with the character (design §3).

## Out of scope

- The marks of the tutorial for the territory war (`Q00255_Tutorial`): design §8 says what they can use.
- The quests 147, 148 and 176, which count enemies and catapults: they are on the script API already, and their steps are moved as today.
- `MercenaryCaptain` and `TerritoryManagers`, who register the fighters and pay the badges, and the course of the war itself.
- Any other rule of the war than those of design §9: that is a change of the game, with an issue of its own.
