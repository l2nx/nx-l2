# 012 — Client input is not trusted

Status: 2026-12-21, delivered for the exchange of two players, private stores, requests between players and
dialog actions
([#323](https://github.com/l2nx/nx-l2/issues/323), [#327](https://github.com/l2nx/nx-l2/issues/327),
[#329](https://github.com/l2nx/nx-l2/issues/329), [#322](https://github.com/l2nx/nx-l2/issues/322)).

## 1. Threat model

**Attacker:** a player with a modified client or a packet tool, often with a second character as an accomplice.
**Controls:** which packets are sent, in which order, how often, and every field in them; what both characters do
between two packets. **Wants:** items or adena of another player, or a service without its price.
**Out of scope:** the server host, the database, game masters, other players' machines.

**Baseline:** the server decides everything of value, the client only asks. A client that breaks this is refused; it is
punished only where an honest client could not have sent the packet.

## 2. What the framework gives and what stays own

- **Spring, Netty:** nothing here. They end at a decoded packet; the rules below are about game state.
- **World loop** ([003, execution](003-engine-core/execution.md)): one packet runs at a time, so a check and the
  action after it cannot be interleaved. No locks, no re-check after the action.
- **Write-behind** (`WriteBehind.move`): both sides of an exchange are stored together.
- **Own:** the checks themselves. Those that decide who gets what sit in the operation that moves the value, so every
  protocol version gets them; a packet keeps only what it can tell the player early.

## 3. Rules

### 3.1 An exchange is a pair of lists that name each other

`TradeList.getCounterpart()` returns the partner's list only when that list names this list's owner. Adding an item,
confirming and cancelling go through it. An exchange starts only when neither side has one open: `Player.startTrade`
refuses otherwise and the open one goes on. A player who leaves the world ends theirs.

*Before:* confirming compared with whatever list the partner had. A player offered a good item to the victim, then
opened a second trade with an accomplice, which replaced the player's list by an empty one, and confirmed that. The
victim, whose window still showed the first offer, confirmed too, and the exchange ran against the empty list.

An item that is no longer what its entry shows (enchant, attributes, count, owner) fails the exchange, which then ends
for both sides. The same check guards a private store: its owner could strip an attribute after listing the item.

### 3.2 A request is answered as what it was

Party, party matching room, command channel, friend, duel and exchange requests share one slot on the asked player. The
slot keeps its `RequestKind`; an answer reads it with `getActiveRequester(kind)` and sees nothing when somebody asked
for something else. The answer then leaves the slot alone, so the real request can still be answered.

*Before:* any answer packet took any request, so a friend invitation could be answered as an exchange and skip
the distance, jail, karma and refusal checks of the exchange request.

### 3.3 A store does only what it lists

- A manufacture store crafts only a recipe on its list, at the listed price, and only if that is the price the customer
  saw: the craft request carries it.
- A package sale is bought whole: the request names every entry with the listed count and price.

Neither refusal punishes: the owner may have changed the store, or destroyed the recipe, after the customer opened it.

### 3.4 A dialog action runs only when the server offered it

The server keeps the actions of every page it sends, per window, and runs a bypass or a link only when it finds it
there (`DialogWindows.follow`); an action of an NPC page also needs that NPC within reach. The tutorial window is
a window like any other: its two packets look only at the tutorial's own actions (`DialogWindows.follow` with the scope of the tutorial), so an
NPC action cannot lose its range check by coming through them.

Commands the client builds itself need no page: `_match`, `_diary` and `_olympiad` (they read, or need an Olympiad
manager near), `manor_menu_select` (needs the manor NPC near and checks the castle's owner), `report` (the captcha, only
while one is pending) and the buttons of the community board (exact texts; Homepage, Mail and Friends send
one the client has built in). The tutorial's question mark and client events
carry a number and only open pages.

The event runs with the NPC whose page offered it (`Player.processScriptEvent`), not with the one the player clicked
last. Only a page of no NPC (an item, the board) falls back to the last one clicked.

*Before:* the tutorial packets passed any text to the scripts, so a client could call any event that listens to them. An
event got the last clicked NPC, so an action of one NPC's page could kill or remove another.

### 3.5 A text a player wrote stays text

The offered actions are read from the finished page, so whatever stands in it counts, a player's text included. Such a
text goes through `HtmlUtil.playerText`, after which no tag and no quoted attribute can start in it. As a second line,
an action without a command (all input) is never offered: its empty prefix would match every command.

The same holds for what the client itself reports: the names of its processor and graphics card a game master sees are
as free as any text. The MAC address is also a key of punishments and an argument of admin commands, so only one word
of letters, digits, `:` and `-` is accepted; with anything else the client counts as one that reported no hardware.

*Before:* a clan notice could add an action to the community board page of every member; a petition or a forged MAC
address could add one to the page of the game master who opened it.

### 3.6 An event that gives value checks what its page checked

An offered action stays valid until its window shows another page. A player can meet the conditions, open the page, get
rid of the items and click; or click twice when the event answers in the other window (`.htm` opens the quest window,
`.html` the NPC window) or with no page. So an event that gives items, adena, experience, a class or a paid teleport:

- repeats the condition of the page that offers it: step, items, class, clan leadership;
- gives only when the price is there: the take succeeded, or the whole amount was counted in the same event. A quest
  item the player can only destroy needs no count when the step is checked: its absence costs the player, not the
  server;
- accepts a quest only from `isCreated()` and finishes it only when it is started, so a second click finds another
  state.

A finished quest has no step: `QuestState.exitQuest` resets it together with the variables. It used to stay until relog,
so `isCond` of the last step held for a completed quest.

## 4. Known limit

A purchase names an item by handle, count and price. An owner who closes the store, spoils the item and
lists it again at the same price still sells it to a customer whose old window is open. The `trade` slice closes this by
tying a purchase to the list that was shown.

## 5. Rejected

- **One object shared by both players instead of two lists.** The better model, but it belongs to the `exchange`
  slice, which rewrites this anyway; the pair check closes the hole now and in one place.
- **One request slot per kind.** Lets several windows open at once, which the client does not show.
- **A one-time token in every action.** Stops a repeated click but not a click after the conditions are gone, which is
  the larger half, and every page and script would have to carry it.
- **Reading the actions with an HTML parser, so that only a real tag offers one.** It must agree with the client's
  parser on every malformed page, and a player's text could still hold a whole tag. Keeping markup out of the text
  needs neither.