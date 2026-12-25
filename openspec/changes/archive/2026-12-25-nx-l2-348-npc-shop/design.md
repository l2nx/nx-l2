## Decisions

- **The window is a component of the player** (`ShopWindow`): the list object, the terms, the tax in its prices. A deal names a list; it counts only when that is the list shown last. `NpcServices` keeps the
  NPC and forgets it on a teleport.
- **`ShopTerms` says who may buy:** anybody, the clan of a castle with one of two ranks, the clan of a hall with the function that makes items, the board, a game master. The pages of the NPCs ask the same
  value, so a page and its shop cannot differ. It is asked of the player as they are now, when the window opens and at each deal: a castle changes hands while its former lord stands at the merchant.
- **One check for every deal,** `Shops.windowForDeal`. A player who has walked away or lost the right loses the window; that is seen at the next deal, not at the moment itself. One who only casts, sits or
  exchanges is refused and keeps it. A list or a tax that has changed brings the window anew.
- **`Shops` is a bean** with an instance for the pages and scripts that are none. `shop` asks `communityboard` whether the board may sell, one layer up, as the packets did.
- **`ShopPrices` is the only place that knows a price,** for the window and for the deal. No client sends one. The formula is that of the old window, which rounds once; for the first mercenary tickets the old
  deal rounded twice and could differ by 1 adena.
- **The tickets of the mercenary managers are sold without tax:** the 20 % are in the prices of their lists (60,000 for an item of 50,000). The old window said so, the old deal added the taxes again.
- **No punishment.** What the window does not offer changes nothing on the server, so a refusal is enough. It is written to the log once a minute for a player and a reason, with the number of the others.
  A number the player has typed (too many, too expensive) is refused without a line. A body that cannot be read is no deal: it falls under the limit of broken packets every packet has.
- **The lines of a list are written for each player.** The adena of the player stands before them, so a frame cannot be shared, and the second window holds the player's own items. The worst case, measured in
  the test JVM on a machine with other builds running, the cost of the mocks taken off: a list of 228 products 87 µs, a bag of 250 items with attributes 138 µs, together 225 µs and 170 KB of garbage. The old
  packets took 144 µs and 58 KB. 100 such openings in one second are 2.3 % of the loop; the agreed limit for sharing the lines is 100 µs for the list. 557 writes both faster than High Five.
- **557:** the numbers and layouts come from servers of protocols near 557; no real client confirms them.

## Threat model

The attacker is a player with a changed client: they choose the list, the items, the counts, the positions and the moment. They do not choose the price, the tax or the merchant. Forged lists, counts that
overflow, repeated lines, a merchant left behind and a position twice are covered by tests. Out of scope: a game master, who may use any list.
