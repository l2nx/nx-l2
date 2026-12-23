## Decisions

- **The window is a component of the player** (`MultisellWindow`): the list object of the loader, the terms, the tax rate, the lines as shown. A deal counts only against it; a reload of the lists or a new tax rate
  brings the window anew. A new owner of the castle with the same rate changes no price: the deal goes on, and the tax goes to the one who owns the castle now.
- **A line is dealt as it is shown.** `MultisellOffer` is both. In "my items" (`exc_multisell`) of a list that keeps the enchant the price names one item of the player. That item goes, or nothing: when it is gone,
  worn, or has another enchant, augmentation or attributes by now, the window comes anew. The product gets its augmentation and attributes. None of the 11,110 such entries has a second weapon or armor in its price.
- **Elsewhere the plainest item goes first:** by enchant, then without augmentation, then without attributes. Worn items never go.
- **Points** are asked before anything is taken, and paid after the transfer of the items, in the same move. What fits partly is filled up to the maximum and the rest is lost; what does not fit at all refuses the deal.
- **The right to the lists of a residence** is a value of `ShopTerms` too: the blacksmith of a castle (rank for the manor), its court magician and the support unit captain of a fortress (every member of the clan that
  owns it). Their pages asked it, the links behind them did not. Now the link calls the script, and the script opens the list with its terms. The blacksmith also served the leader of the clan that holds the nearest
  fortress; all nine blacksmiths stand in castles (`data/spawns/Castles`), so he no longer does. A game master needs no rank at the blacksmith; the other two ask for the clan of game masters too, as before.
- **NPC service `MULTISELL`:** the NPC in reach, in the same instance, the player standing and in no other deal, as for a shop. Before, five lists for any NPC could be used from anywhere once open. A game master
  has to be near too, but may open any list.
- **The bag is walked once** for "my items": the longest list has 3,805 entries. Measured on a CI runner, 80 different items: 3,290 µs before, 1,310 now. The longest list opened whole, 380 entries: 285 µs before, 377
  now, and 378 KB of garbage instead of 221. Preparing the lists when they are loaded was planned and dropped: it helps only lists opened whole, needs a second way for taxed ones and keeps 25,016 lines in memory.
- **557:** window and request come from servers of protocols near 557; no real client confirms them.

## Threat model

The attacker is a player with a changed client: they choose list, line, amount and the moment, and change the shown item in between. They do not choose the price, the item or the NPC. Out of scope: a game master.
