# Community board: memos and favorites

Slice `app.l2nx.highfive.communityboard`. The board window (Alt+B) shows HTML pages; its handlers in the datapack scripts build
them. This slice holds what a player writes there: memos and favorites. Issue [#402](https://github.com/l2nx/nx-l2/issues/402).

## 1. What a player gets

- **Memo:** private notes of the account, seen by all its characters. A memo has a title and a text; the list shows 12 on a page, newest
  first. A memo can be read, edited (the text) and deleted. Before, the tab showed the Homepage page.
- **Favorites:** links to pages of the board, of the character. Adding a page again moves it to the top.
- **Limits:** 50 memos per account, a title of 64 characters, a text of 4,096, both cut at the limit; 50 favorites per character. At 50 the
  player is told to delete one first.

## 2. Decisions

- **D1. Memos and favorites live in the database and are read when the player asks.** Nothing of them is in memory, nothing in `Player`,
  and no write-behind compares them. Before, every forum of the server was one aggregate, which each save window built and compared
  whole, and the favorites were loaded with every character. Both are data that few players open. The stock home page of the board shows the number of favorites, so it asks the database too;
  nothing else in the game reads them.
  Rejected: a component loaded with the character, which costs every login for a page few open.
- **D2. The operations of one owner run one after another** (`OwnerQueries`): a click waits for the answer to the one before it, so a list
  never shows a state older than the click that asked for it. Other owners do not wait. At most five
  clicks wait; one above that is dropped, so a slow database does not pile up the clicks of a player. The in-flight registry of the world is not
  used: it would hold back the save of the character. The packet that opens the board (`RequestShowBoard`) counts for the same flood
  limit as a link and a form.
- **D3. The limit is a condition of the insert statement.** With D2 no second insert of the owner runs beside it.
- **D4. A failed query and a dropped click tell the player** that the board does not answer; nothing is tried again by itself
  ([persistence §4.7](003-engine-core/persistence.md#47-world-state-off-the-loop), interactive creates).
- **D5. The forum engine is gone:** `communitybbs`, the tables `forums`, `topics` and `posts`, the forum of a clan. No page showed anything of it.
  A clan forum, if it is ever built, starts from its own design.
- **D6. A memo belongs to the account alone.** It does not name the character that wrote it, so deleting a character keeps the memos.
- **D7. Who may use the board is asked for each deal,** not only when a page opens (`BoardAccess`): a shop opened from the board stays on the screen
  when its player enters a fight, and each exchange, purchase and sale asks again. With the shops of the board switched off its lists are refused. The rules are `in-peace-zones-only`, `never-in-combat` and `never-with-karma` of `l2nx.community-board`.

## 3. Safety

The attacker is a player with a changed client: he controls the ids in links and forms, and every text. An id is only ever used together with
the account or character of the session. Texts are stored without markup changes and escaped where a page shows them (`HtmlUtil.playerText`), so a text
cannot add a link or a form to the page.

## 4. Known limits

- An answer shows its page when it comes. With a slow database a page asked earlier can replace one that needs no query (the form of a new memo, the
  clan list). The links of the shown page always work, since the server keeps those of the page it sent last.
