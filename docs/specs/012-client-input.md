# 012 — Client input is not trusted

Status: 2026-12-21, delivered for the exchange of two players, private stores, requests between players, dialog
actions and the secondary password
([#323](https://github.com/l2nx/nx-l2/issues/323), [#327](https://github.com/l2nx/nx-l2/issues/327),
[#329](https://github.com/l2nx/nx-l2/issues/329), [#322](https://github.com/l2nx/nx-l2/issues/322),
[#332](https://github.com/l2nx/nx-l2/issues/332)).

## 1. Threat model

**Attacker:** a player with a modified client or a packet tool, often with a second character as an accomplice.
**Controls:** which packets are sent, in which order, how often, and every field in them; what both characters do
between two packets. **Wants:** items or adena of another player, or a service without its price.
**Second attacker,** for §3.7 only: the same client with the login password of someone else's account.
**Out of scope:** the server host, the database, game masters, other players' machines.

**Baseline:** the server decides everything of value, the client only asks. A client that breaks this is refused before
anything changes, and never punished (owner, 2026-12-24): a kick on top of the refusal defended nothing and hit honest
players whose client was a moment behind ([#775](https://github.com/l2nx/nx-l2/issues/775)). What no honest client sends
(`ImpossibleRequest`) leaves a line in the log, one a minute for a player and a reason, with the number of the others
(`RefusalLog`). A flood is cut off by the limits of the network ([spec 008 §5](008-network.md#5-inbound-pipeline)),
which look at no content.

An item enchanted above its limit is taken away when its player enters or puts it on, with a line in `log/audit.log`,
unless `l2nx.item.over-enchanted-taken-away` is off or the player is a game master. Nobody goes to jail for it.

> 🤖 Machine decision, 2026-12-24: the item is taken without a jail, instead of the setting that chose a punishment on top of it. Not validated by a human.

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

A player is part of one request at a time (slice `request`, capability `game/player-request/player-request`). The type of the request says what it is
about; an answer takes only a request of its own type and leaves another one alone, so the real request can still be
answered. What may be asked is asked again when the answer comes.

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
a window like any other: its two packets are the command `FollowTutorialLink`, which looks only at the tutorial's own actions, so an
NPC action cannot lose its range check by coming through them. What follows an offered link there is up to the scripts, which hear of it as
the fact `TutorialLinkFollowed`.

Commands the client builds itself need no page: `_match`, `_diary` and `_olympiad` (they read, or need an Olympiad
manager near), `manor_menu_select` (needs the manor NPC near; what changes a castle's manor checks its owner), `report` (the captcha, only
while one is pending) and the buttons of the community board (exact texts; Homepage, Mail and Friends send one the
client has built in). The tutorial's question mark and client events
carry a number and only open pages.

The event runs with the NPC whose page offered it, not with the one the player clicked last. A page of no NPC (an item,
the board) has none: only a link the script has registered for such pages (`on.link`) answers there.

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
- accepts a quest only when the player may begin it (`QuestProgress.mayBegin`) and finishes it only when it is started, so a
  second click finds another state.

A finished quest has no step: its end empties the step together with the other values, and `QuestProgress.isAtStep` holds only for
a started quest.

### 3.7 An attempt at the secondary password is counted before it is checked

The secondary password guards selecting, deleting and restoring a character: `SecondaryPasswordAuth.askIfMissing` comes
first in each. `SecondaryPasswords` counts the attempt in the database, commits, and only then hashes; a right password sets the count
back to 0. So a connection cut before the answer costs an attempt instead of giving one, and the count belongs to the
account: a second connection shares it. The last attempt allowed bans the account and its address through the login
outbox, and the count starts again in the transaction that stores the ban; until then even the right password is refused.
The banned connection gets no more attempts, since a client that stops reading keeps it open after the ban.
`maxAttempts` of `SecondaryAuth.xml` is at least 1; a lower value is logged and the default of 5 stays.
Setting and changing the password take the same way, and a change needs the old one.

Creating a character does not ask for it, as in the official game: the help of the 267 client names entering the game and
removing a character, and its button for a new character closes the window of the password. So who has the login password
alone can fill the free slots of an account, but can neither play nor remove a character.

- **Stored like the login password,** Argon2id by the same encoder ([008 §9](008-network.md#9-login)). A value in another
  encoding, such as the SHA-1 of Mobius, is a wrong password.
- **Off the world loop,** on the threads of `PasswordHashing`: 18 ms are over a third of the budget of a pass, and a hash must not hold a
  thread that saves characters. The session takes no input until the answer, so one client has one attempt at a time.
- **Too many hashes waiting** refuse the attempt before it is counted, and the client is asked again: it knows no "try
  again later".
- **Limit:** 6 to 8 digits do not survive a stolen database, whatever the hash: a million values take one core about six
  hours. The count and the ban guard against guessing through the game, nothing more. A pepper (a secret outside the
  database) would close this at the price of one more secret for every operator; deferred,
  [#389](https://github.com/l2nx/nx-l2/issues/389).

*Before:* the count was written after the check, so cutting the connection gave free attempts, and the password was an
unsalted SHA-1.

### 3.8 A service is done only at the NPC that opened it

Some windows of the client are answered by a packet that names no NPC: draw this symbol, cancel that augmentation, send these items. The client
is not asked where the player stands, so the server remembers it.

- **An NPC opens a service** (`NpcServices.open`), and the server keeps the service with its NPC in the component `OpenServices`. Each service has an NPC of
  its own: a player may have two windows open, and the second does not take the first away.
- **Each packet of a service asks `NpcServices.admits`** before it touches anything. The service has to be open, its NPC has to be in the world and
  able to serve the player (in reach, the same instance, the player alive, no store), and the player may not be in a trade. Which NPC the player clicked last does
  not count: that can be a monster.
- **What the packet names has to be what this NPC offers:** a bid goes to the auction of the auctioneer who opened the window, a clan registers for the siege of the castle or
  hall whose messenger or chamberlain it talks to, whatever the packet names.
- **A trainer teaches only what it opened a list of:** each kind of skills (class, fishing, clan, subunit and so on) is a service of its own. A merchant lets a player
  try on only the goods of its own lists.
- **A service stays open after it is used,** since a player uses it many times. A teleport and leaving the world end it.
- **A game master needs no NPC.** That exception exists in this one place.
- A refusal is one line in the log with the service, and the player is told to talk to the NPC again. A flood limit is asked first: of transactions, for skills of player actions.
- **No number means "do not check".** A way to a service that has no NPC gets a name of its own, as the shops of the community board have (`BoardAccess`, [016](016-community-board.md) D7).
- `NpcServiceArchitectureTest` lists every packet the NPCs and the handlers of their links send: a new window there is not accepted without its service, and a service not without a packet
  that asks for it. Elsewhere a class may not name a packet it did not name before (`LegacyRouteRules`).

Rejected: checking the NPC the player turned to last (`Talks`), which any click changes; one open service per player, which breaks two windows open at once.

### 3.9 What only an officer or a leader may do asks for that right

The client shows a command only to who may use it, but any member can send its packet.

- **Every packet that changes a clan, an alliance, a party, a command channel or a matching room for others asks for the right on the server,** the same one the window of the client goes by: a war is
  given up by who may declare it, the time of a siege is chosen by the leader of the clan that owns the castle, and nobody chooses it for a castle without an owner.
- `ClanRightsArchitectureTest` refuses a packet that changes one of them and asks nothing. The packets where a player decides only for
  themselves, by answering an invitation, entering or leaving, are listed there.
- `ClanRightsTest` and `PartyRoomRightsTest` (the matching rooms) send each packet of such a right twice, without the right and with it: the first changes nothing, the second
  does. A new packet gets a line there.

### 3.10 A packet that costs more than it takes to send has a limit

The network lets 100 packets a second of one client through. That is no limit for a packet that every viewer gets, that reads the database or that resends
a list to a whole clan.

Every command of both protocols is decided on, and `CommandCostArchitectureTest` fails for a new one without a decision
([#647](https://github.com/l2nx/nx-l2/issues/647)):

- **A price** (`CommandCosts`, and the tables of the protocols for the old packets): it asks the database or sends a whole list again. Over
  the rate it waits its turn, nothing is refused.
- **A limit** (`PacketLimit`, asked for by `FloodProtectors`): what a price would not hold back alone, such as turning, gestures, steps on a deck, a change of a
  party or a room. Each kind has its own, so they do not take from each other, at least twice what the fastest honest client needs. What the viewers get
  has one more limit for all of its kinds together, or a client that uses each of them would still reach what the network lets through. The player is told of
  a refusal, and leaving a party or a room asks for no limit.
  The interval of 13 actions, such as a dropped item or a followed link, is a setting (`l2nx.flood-protection`), and game masters are free of
  those. **Going over a limit costs that action and nothing else:** no kick, ban or jail follows, for an honest client reaches a limit too when its packets
  arrive together after a stall. Who floods is disconnected by the network ([spec 008](008-network.md)).
- **An order of a workshop** by a 557 client holds at most 100 pieces, and one is made every 100 ms; each is checked and paid as if it
  were the first (`CraftOrders`). A purchase in the item mall is admitted once a second, at the pace of every deal.
- **A reason to be cheap,** out of a short list in the test: it changes only its own player, answers only its own client from memory, answers a question that
  is open once, is bounded by the game, is gathered for the viewers, comes once a session, or belongs to game masters.
- **Gathered, not refused:** the steps and the target of a player and the movement of its summon
  ([replication](003-engine-core/replication.md)). A refused target would leave the client with one that the server does not have.
  What a target costs in a crowd is left as it is: 2,500 players in one place who each select once a second take 7 % of the
  loop on top of their fight ([#647](https://github.com/l2nx/nx-l2/issues/647)).

  > 🤖 Machine decision, 2026-12-24: the targets of others go out in the next pass also in a crowd, instead of only on a grid of 50 ms. Not validated by a human.
- **The mail and the community board ask the database one query of a player at a time** (`OwnerQueries`): the next waits for the answer, the other
  commands of the player do not. Five may wait.
- `PacketCostArchitectureTest` refuses an old packet that shows something to others without a limit.
- **A packet reports a broken client through `ClientPacket.warn`,** once in ten seconds for a client and a kind of packet: one client neither fills the log nor hides the others.

## 4. Known limits

**A sold item listed again.** A purchase names an item by handle, count and price. An owner who closes the store, spoils the item and
lists it again at the same price still sells it to a customer whose old window is open. The `trade` slice closes this by
tying a purchase to the list that was shown.

**The body of who lost the connection in a fight** stays in the world for 15 seconds, so that nobody escapes by pulling the plug.

> 🤖 Machine decision, 2026-12-22: 15 seconds, the length of the attack stance, instead of leaving at once. Not validated by a human.

**Input held while the old body fights.** A player who selects a character that still fights waits up to 15 seconds, and
the session keeps what the client sends meanwhile: about 1.2 MB at the network's byte limit, for at most
`connections-per-ip` connections of one address. Accepted, so that an honest player enters without a second click.

## 5. Rejected

- **One object shared by both players instead of two lists.** The better model, but it belongs to the `exchange`
  slice, which rewrites this anyway; the pair check closes the hole now and in one place.
- **One request slot per kind.** Lets several windows open at once, which the client does not show.
- **A one-time token in every action.** Stops a repeated click but not a click after the conditions are gone, which is
  the larger half, and every page and script would have to carry it.
- **Reading the actions with an HTML parser, so that only a real tag offers one.** It must agree with the client's
  parser on every malformed page, and a player's text could still hold a whole tag. Keeping markup out of the text
  needs neither.