# Design

Ten tasks, one for each repair. Each repair sits where the fault is. Each has a test that is red before it. No file is touched by two tasks, and no text is added.

Paths are below `chronicles/high-five/server/src/main/java/app/l2nx/highfive/`, those of the board below
`chronicles/high-five/scripts/src/main/java/app/l2nx/highfive/scripts/handlers/bypass/communityboard/`.

## 1. The character list and subclasses

### 1.1 A restore right after an entry (#985)

**Wrong.** `RestoreCharacterHandler.handle` asks for `PacketLimit.CHARACTER_SELECT` (`character/command/RestoreCharacterHandler.java:54-56`), one in three
seconds, and `SelectCharacterHandler` takes from the same limit. When it is refused, the handler returns without a word.

**Who gets there.** A player enters with one character, goes back to the list and restores another one within three seconds. The restore is dropped, the character
stays marked for deletion, and the list goes on counting it down.

**Repair.** The handler asks for `PacketLimit.COSTLY_READ`, as `DeleteCharacterHandler` beside it does, and shows the character list when the limit refuses.

> 🤖 Machine decision, 2026-12-26: the limit of the deletion, instead of a new one. A restore costs what a deletion costs, a write and the list, and
> `settings.md` describes `character-select` as a limit for entries alone. Not validated by a human.

**Test.** `RestoreCharacterHandlerTest`: the limit refuses: the list is shown and nothing is restored. Red before. `CHARACTER_SELECT` refuses and `COSTLY_READ`
admits: the character is restored. Red before. The case about the secondary password moves to the new limit.

### 1.2 The news about the festival

**Wrong.** `RestartHandler.restart` tells the party that a member is out of the coming Festival of Darkness (`character/command/RestartHandler.java:113-118`).
Then it asks `Player.canLogout`, which tells the party the same in English (`entity/actor/Player.java:1794-1798`). The handler also speaks before `canLogout` has let the
player go: one who is registered for an event stays, and its party has read that it is out.

**Who gets there.** A member of a party that is registered for the coming festival goes back to the character list.

**Repair.** The block in `RestartHandler` goes; its refusal while the festival runs stays, for it has a text of its own. `canLogout` tells the party with
`ServerText.REMOVED_FROM_UPCOMING_FESTIVAL`, the key the handler has used, so everybody reads it in the own language. It takes the party by `getParty()`.

> 🤖 Machine decision, 2026-12-26: the line stays in `canLogout`, instead of in the handler. A logout, a lost connection and the offline trade ask only there.
> Not validated by a human.

**Test.** `RestartHandlerTest`, with the real `canLogout` of the mocked player (`thenCallRealMethod`, as in `EnchantsTest`) and a mocked `SevenSignsFestival`:

- the festival has not begun: the party is told exactly one thing, the key with the name of the player. Red before;
- the player is registered for an event too: it stays, and the party is told nothing. Red before;
- the festival runs: `CANNOT_RESTART_IN_FESTIVAL`, and the party is told nothing. Green before.

**Noticed.** A logout tells the party in its own language too.

### 1.3 A click in the subclass window

**Wrong.** `SubclassDialog.add`, `change` and `replace` return no page when `PacketLimit.SUBCLASS`, one in two seconds, refuses
(`subclass/SubclassDialog.java:219-221, 234-236, 274-277`). Nothing else is said. `replace` has the limit and a class that is not offered in one condition, so it says
neither.

**Who gets there.** A player changes to a subclass and clicks on another one within two seconds.

**Repair.** All three tell `ServerText.DOING_THAT_TOO_FAST` when the limit refuses, as the other handlers with a limit do. In `replace` the condition is split: a class
the village master does not offer is answered with `replacements(trainer, player, classIndex)` (`:253-271`): the list as it is now, or `ServerText.NO_SUBCLASSES` when there is
nothing to choose. Nothing has changed at that point, so `ServerText.SUBCLASS_NOT_ADDED` would be untrue: it tells the player that it has been reverted to its base class.

Only these clicks get an answer. `change` still says nothing when `Subclasses.change` refuses, when the village master does not teach the class, or when the place is empty.

**Test.** `SubclassDialogTooFastTest`, a new class, for `SubclassDialogTest` is being changed by other work: each of `Subclass 4 5`, `Subclass 5 1` and `Subclass 7 1 5` with
the limit refusing: the text, no page and no change. Red before. `Subclass 7 1 5` for a class that is not offered: the page `SubClass_ModifyChoice1.htm` with the class that is offered now, or `NO_SUBCLASSES` when there is none; in both
cases no change and no `SUBCLASS_NOT_ADDED`. Red before.
`SubclassDialogTest` must stay green as it is.

## 2. The character in the world

### 2.1 Nevit's Blessing

**Wrong.** Three things in `vitality/Nevit.java`:

1. `wasAwayAtTheReset` (`:208-213`) looks only at the reset of today, and answers no before 6:30. Who left at 5:00 and enters at 3:00 the next night has missed a reset, but
   keeps the hunting time used before it. `DailyResetManager.resetHeld` resets only players who are in memory, so nobody else does it. With the hunting time used up the
   player earns no points until 6:30.
2. `addPoints` (`:78-85`) sets the points to 0 when they pass the limit, and then `bless` (`:173-176`) returns without a blessing when the hunting time of the day is
   used up. A new level brings 2000 points at any time (`entity/actor/stat/PlayerStat.java:276`), so all points can go for nothing.
3. `resetHuntingTime` (`:110-113`) tells the client that the clock is paused, also while the hunt goes on.

**Repair.**

1. The question is about the last 6:30 that has passed: that of today, or that of yesterday when it is earlier than 6:30 now.
2. The points go only when the blessing comes. While it cannot come, they stop at the limit (`pointsNeeded`) and stay. The blessing needs more points than the limit, so
   the first ones earned with new hunting time bring it. `addPoints` and `bless` ask one question whether it can come: `blessedAnyTime`, or hunting time is left.
3. The client is told that the clock is paused only when no hunt runs.

> 🤖 Machine decision, 2026-12-26: full points wait, instead of not being counted when the hunting time is used up. The settings say that new levels earn points and that
> enough of them bring the blessing. What is left of a blessing waits in the same way, when a player enters with its hunting time used up. Not validated by a
> human.

> 🤖 Machine decision, 2026-12-26: they stop at the limit, instead of growing over it. The client shows a part of the whole. Not validated by a human.

**Test.** `NevitTest`:

- entered at 3:00: away since 5:00 of the day before: the hunting time is 0. Red before. Away since 20:00 of the day before: it stays. The wall clock is moved with
  `ManualGameClock.advanceWall` and moved back at the end, for the clock is shared by the class;
- hunting time used up, 6000 points, 2000 more: 7200 points, no blessing. Red before. Then the hunting time is reset and a hunt of half a minute ends: the
  blessing is there and the points are 0;
- the same with `blessed-any-time=true`: the blessing comes at once;
- `resetHuntingTime` during a hunt shows `NevitHuntShown(0, false)`, without one `NevitHuntShown(0, true)`. The first is red before.

### 2.2 The damage of a fall and of drowning

**Wrong.** `Falls.land` takes at most what leaves 1 HP, but names the whole damage of the fall (`movement/Falls.java:88-94`). With 100 HP left a player can read that it has received 4500.
One who died in the second and a half before the landing takes nothing and reads it too. `Breath.loseHp` tells an invulnerable player every second that it has lost HP
(`movement/Breath.java:85-94`), though `Damage.hurt` takes nothing from it.

**Repair.** Both look at the HP before and after `reduceCurrentHp`, and name the difference, rounded to the nearest whole number. When it is 0 they say nothing.

> 🤖 Machine decision, 2026-12-26: the difference, instead of asking for each reason why nothing is taken. `Damage.hurt` knows more of them, and a list beside it would
> miss the next one. Not validated by a human.

**Test.** `FallsTest` is new. The mocked player falls through `Falls.isFalling`, with a mocked `Geo` that covers the place, and lands 1.5 seconds later:

- a damage of 4500 and 100 HP: the message says 99. Red before;
- a damage of 50 and 1000 HP: it says 50;
- dead before the landing: no message. Red before.

`BreathTest`: HP that fall by 50: the message says 50. HP that stay as they are: no message. Red before.

### 2.3 A seat that nobody takes

**Wrong.** With a throne or a chair as the target, `Seats.sitOrStand` tells the seat to the player's own client, calls `Postures.sitDown`, and tells the seat to everybody
around (`movement/Seats.java:76-83`). `sitDown` refuses a player who casts, attacks, cannot attack or is immobilized (`entity/actor/Postures.java:46-58`). The seat has been told all the same.

**Who gets there.** A player selects the throne of a castle, begins to cast, and sits down by the button or `/sit`. `UseActionHandler.isAble` stops the dead, those out of
control and the transformed, not one who casts.

**Repair.** `Postures` gets the question `canSitDown(Player)`: the player does not cast, and nothing else of what `sitDown` asks for is in the way. `Seats` asks it first. The own client gets the seat before the player sits
down, as today, and the others after it, both only when the answer was yes. `sitDown` is called in any case, for it says why not.

`sitDown` shares the second condition (`:56`) with the question, not the cast. Its check of the cast stays behind `checkCast`: the effects `Relax` and `ChameleonRest` call
`sitDown(player, false)` when they start, to sit down without it. The question does not call `SitAnimation.deferWhileRunning`, which notes a wish for later.

> 🤖 Machine decision, 2026-12-26: a question on `Postures`, instead of `Seats.isSitting` after the call. The own client has to know the seat before. Not validated by a human.

**Test.** `SeatsTest` is new, with a mocked `Replication` as in `StoreOwnerSeatTest`. The target is a `StaticObject` of the type 1 within reach:

- the player casts: `CANNOT_SIT_WHILE_CASTING`, and nobody is told of a seat. Red before;
- the player is immobilized: nobody is told of a seat. Red before;
- nothing is in the way: the own client is told first, then the player sits, then the others are told. Green before;
- `Postures.sitDown(player, false)` of a player who casts: it sits down. Green before, and it must stay so for Relax and Chameleon Rest.

`StoreOwnerSeatTest` must stay green as it is.

## 3. Party rooms and the command channel

### 3.1 The standing in a party room

**Wrong.** The window of a party room shows of each member whether it is the owner, in the party of the owner, or a guest. `MatchingRooms` tells a change when somebody joins a
party (`on(PartyJoined)`). It hears nothing when a party expels a member or disperses: `Party` publishes `PartyChanged` then, which only `ChannelRooms` hears, and
`PartyLeft` comes only from `LeavePartyHandler`. So the windows go on showing the player as a member of the party, though the server treats it as a guest:
`OustFromPartyRoomHandler` and `LeavePartyRoomHandler` ask for the party of now.

`on(PartyJoined)` misses joins too. It goes by the room of the inviter and returns when there is none (`matching/MatchingRooms.java:223-226`). Only the leader of a party invites, and the leader need
not be in the room.

A row does not tell a player its own standing: `ExManagePartyRoomMember` has the member alone, `ExPartyRoomMember`, the list, has the standing of the viewer in front.
`ChannelRooms.refresh` therefore sends the row to everybody and the list to the player it is about: "The buttons of the window follow the list alone" (`matching/ChannelRooms.java`).
`MatchingRooms` sends the row alone.

**Who gets there.** The owner of a room expels a member of the room from the party, or a party of two in the room disperses. Or: O opens a room and M enters it as a guest; L, who is in
no room, invites O into its party and then M. M is in the party of the owner now, and nobody is told. It is the same when L invites M first and then O.

**Repair.** A changed standing is told in one way: the row of the member (`Change.CHANGED`) to everybody in the room, and the list (`RoomMembersShown`) to the member itself. `RoomWindows` gets
`members(room, viewer)` for the list, as `ChannelRoomWindows` has it, and `show` uses it.

`MatchingRooms` hears `PartyChanged`. When the player of the event is in a room and no longer in the party of the event, the room is told the changed standing:

- of this player;
- when the player owns the room, of all members who are still in the party of the event instead: they are the ones whose standing has changed.

`PartyChanged` comes also when somebody joins, when the leader changes and when a party goes into or out of a channel. The player is still in the party then, and nothing is told:
the first two have events of their own.

Two places tell too little and use the same rule:

- `on(PartyJoined)`: first the player is brought into the room of the inviter, as today. Then it goes by the room of the player who has joined, wherever the inviter is: the standing of this player, or, when
  it owns the room, of the members of its party who are in the room. Two players without a party are not in one party. Who has only now been brought into the room gets its row alone, as today: it had no
  standing before, and opens the window itself;
- `handOver`: the standing of everybody in the room, the new owner first, for each goes by the owner. Without it the repair would do harm: an owner who leaves a party that goes on without it makes guests
  of the others, and then the room goes to one of their party.

> 🤖 Machine decision, 2026-12-26: the row to everybody and the list to the one it is about, as `ChannelRooms` does, instead of the whole window anew for everybody. A room has twelve members at most.
> That the buttons follow the list alone is taken from the sister code; it has not been played in a client, neither with the window open nor with it closed. Not validated by a human.

**Test.** `RoomStandingAfterPartyTest`, a new class, for `MatchingRoomsTest` is being changed by other work. With `RoomPlayers`, whose mocked party is taken from the player before the event:

- a member is expelled: it stays in the room, and the owner, the member and a guest get its row with `GUEST`. The member alone gets the list too, with `GUEST` as the viewer. Red before;
- the party disperses, one event for each: both stay, and the row of the member is `GUEST`. Red before;
- the owner is expelled from the party of somebody else in the room: the rows of the others of that party are `GUEST`. Red before;
- the owner leaves the party by its own choice, and the party goes on without it: `PartyChanged`, then `PartyLeft`. The last row told of each other member of the party says `IN_PARTY_OF_OWNER`, that of the
  new owner `OWNER`, and the last list of the new owner has `OWNER` as the viewer. (With the default `l2nx.party.outlives-its-leader=false` a party disperses when its leader leaves: that is the case of the
  dispersal above, and the others are guests of the new owner);
- the owner joins the party of a member of the room: the row of that member says `IN_PARTY_OF_OWNER`. Red before;
- a leader who is not in the room invites a guest of the room whose owner is in its party: the row of the guest says `IN_PARTY_OF_OWNER`, and it gets the list with this standing as the viewer. Red before;
- a leader who is not in the room invites the owner while a member of its party is in the room: the same for that member. Red before;
- a member joins or the leader changes: `PartyChanged` alone tells nothing.

`MatchingRoomsTest` must stay green as it is.

**On archive.** The decision "The party knows of no room" of the living spec names the events the slice listens to: `PartyChanged` is added.

### 3.2 The dismissal from the command channel

**Wrong.** `DismissPartyFromChannelHandler` has the missing target and the missing right in one condition and answers both with `YOUR_TARGET_CANNOT_BE_FOUND`
(`party/command/DismissPartyFromChannelHandler.java:45-52`). The spec `game/party/command-channel` says of the leader of another party who dismisses one: "nothing changes, and
it is told that it may not".

**Repair.** The right is asked for first: who does not lead a command channel is told `YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT`. After it the target: nobody online, without a party, in the own party
or not in this channel, with `YOUR_TARGET_CANNOT_BE_FOUND` as today.

> 🤖 Machine decision, 2026-12-26: the right first, also for a player who is in no channel, instead of the target first. `CommandChannelRules.refusal` asks in this order for an
> invitation. Not validated by a human.

**Test.** `DismissPartyFromChannelTest`, a new class, for `CommandChannelHandlersTest` is being changed by other work: the leader of another party in the channel, a simple member of the party that
leads, and a leader without a channel: `YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT`, and the channel keeps its parties. Red before. The leader of the channel names nobody, a member of the own party, and
a player outside: `YOUR_TARGET_CANNOT_BE_FOUND`. `CommandChannelHandlersTest` must stay green as it is.

## 4. The Community Board

### 4.1 The clan pages

**Wrong.** Three things in `ClanBoard.java`:

1. A player without a clan gets the link [GO TO MY CLAN] with the clan 0 (`:228`), and `clanHome(player, 0)` finds no clan and sends nothing (`:303-305`). So does the page of a
   clan that is gone, and [CLAN NOTICE] on any clan page for a player without a clan (`:90`, `:120-122`).
2. The board remembers the last link for "add to favorites". It remembers also the links that switch the clan notice on and off (`:92`, `:96`). `FavoriteBoard` opens a favorite as it
   is, so a leader who adds the page after a click on "off" switches the notice off each time it opens the favorite.
3. Every clan page is remembered as "Clan Home" (`:77`), so two favorites cannot be told apart.

**Repair.**

1. Where no clan is found, the player gets the first page of the clan list, by the command `_bbsclan_clanlist`, as for a clan below level 2 today (`:127`, `:310`). `clanHome(player)` shows the list
   directly (`:296`), but only the command makes the board remember it.
2. After a switch the board remembers the notice page: the title "Clan Edit" and the link `_bbsclan_clannotice_edit;<clan>;cnotice` that the clan page itself has. The switch works as before.
3. The page of a clan is remembered as "Clan Home> " and the name of the clan. `_bbsclan_clanhome` without a number is the own clan, whichever it is then, and stays "Clan Home".
   The page is remembered where the clan has been found, without looking it up once more: `StaticLookupArchitectureTest` counts each `getInstance()`, and the count may not grow.

> 🤖 Machine decision, 2026-12-26: the name behind the title of today, in the form "Region>" that the region pages have, instead of the name alone. Not validated by a human.

**Test.** `ClanBoardTest`: a player without a clan opens `_bbsclan_clanhome;0`, `_bbsclan_clannotice_edit;5;cnotice` and the page of an unknown clan: the clan list. Red before. After
`_bbsclan_clannotice_disable` of a leader the notice is off, and `CommunityBoardHandler.removeBypass` gives the link of the notice page. Red before. The page of the clan "Dragons" is remembered
with its name. Red before.

### 4.2 The region pages

**Wrong.** Three things in `RegionBoard.java`:

1. The page of a region lists the clan halls whose location is the name of the castle (`:141`, `:171-181`). Five halls of `ClanHalls.xml` (26 to 30) have the location "Gludin", and no castle has this
   name, so no page lists them. Gludio shows its own four alone.
2. The tax is `getTaxRate() * 100` (`:92`, `:119`), a number with a fraction: 7 is shown as 7.000000000000001%, 15 as 15.0%.
3. Every region is remembered for the favorites as "Region>" (`:100`), so they cannot be told apart.

**Repair.**

1. The halls of Gludin are on the page of Gludio.
2. Both pages show `Castle.getTaxPercent()`, the whole number that was set.
3. A region is remembered as "Region> " and the name of the castle, once the castle is found.

> 🤖 Machine decision, 2026-12-26: Gludin belongs to Gludio by a constant in `RegionBoard`, instead of a new attribute in the data. It is the one town with clan halls whose name is not that
> of a castle, and the data give it to the castle 1 already (`mapregion/gludin_town.xml`, `MerchantPriceConfig.xml`). Not validated by a human.

**Test.** `RegionBoardTest` is new. It reads the pages of the board from the datapack, so it sets `ServerConfig.DATAPACK_ROOT` and puts it back, as `MailBoardTest` does. It needs all nine castles, for the
list goes over nine regions:

- the halls as `ClanHalls.xml` has them (`ClanHallData`) and the castles with the names of `Castles.xml` (`CastleData`): each hall is on exactly one region page, and Crystal Hall on that of Gludio. Red before;
- a tax of 7 and one of 15: "7%" and "15%", in the list and on the page. Red before;
- the page of Aden is remembered with its name, and a number that is no region changes nothing that is remembered. Red before.

## Open questions

None.

## What the review of the delivery changed

**Nevit (§2.1).** The reset of 6:30 counts as a moment in which the player was seen: after a crash in the night the next entry would bring a second one. Full points
that wait stay also while the rest of an old blessing runs.
