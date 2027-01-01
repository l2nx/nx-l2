# The character list, subclasses, Nevit's Blessing, party rooms, the command channel and the Community Board: ten repairs

## Why

Bugs found while reading the code. Only the first was met in a game, by a live scene:

- a character that is restored right after an entry stays marked for deletion, and the player is told nothing (l2nx/nx-l2#985);
- a player who missed the daily reset and enters before 6:30 keeps the used hunting time of Nevit, and points over the limit are lost
  (l2nx/nx-l2#1035);
- a party room goes on showing a player as a member of the owner's party after the party has expelled it
  (l2nx/nx-l2#1036);
- some links of the clan pages open nothing, and a favorite can switch the clan notice (l2nx/nx-l2#1031);
- the region pages miss the clan halls of Gludin and show a tax of 7.000000000000001% (l2nx/nx-l2#1037);
- who may not dismiss a party from the command channel is told that the target cannot be found
  (l2nx/nx-l2#1030);
- a click in the subclass window that comes too soon gets no answer (l2nx/nx-l2#1039);
- a player who cannot sit down is shown on a throne (l2nx/nx-l2#1038);
- falling and drowning name damage that nobody has taken (l2nx/nx-l2#1033);
- a party reads twice that a member is out of the coming festival (l2nx/nx-l2#1034).

## What Changes

- A restore no longer pays for an entry into the game. One that is refused is answered with the character list.
- The hunting time of Nevit begins anew for everybody who was away at the last 6:30. Points that reach the limit while no blessing can come wait for it. The
  client is told that the clock runs when it does.
- Everybody in a party room is told when somebody in it comes into the party of the owner or is no longer in it, whoever has invited it. The player itself gets
  the list anew, which has its own standing.
- Each link of the clan pages opens a page. A favorite opens a page and changes nothing. Its title names the clan.
- The page of Gludio lists the clan halls of Gludin too. A tax is a whole number. The title of a favorite names the region.
- Who does not lead the command channel is told that it is not authorized to dismiss a party.
- The subclass window answers a click that comes too soon. A replacement that is not offered is answered with the list as it is now.
- The seat is told only when the player sits down.
- A fall and drowning name the HP that was lost, and say nothing when none was.
- The news about the festival comes once, in the language of the reader.

> 🤖 Machine decision, 2026-12-26: one delta, for `game/party/matching-room`, whose requirement says how a room follows the party. `game/party/command-channel`
> asks for the right answer to a dismissal already. No capability holds the other rules, and the repairs add none. Not validated by a human.

## Impact

- **Players:** see above. Nobody loses anything by the change.
- **Code:** `RestoreCharacterHandler`, `RestartHandler`, `Player.canLogout`, `SubclassDialog`, `Nevit`, `Falls`, `Breath`, `Seats`, `Postures`, `MatchingRooms`, `RoomWindows`,
  `DismissPartyFromChannelHandler`; the scripts `ClanBoard` and `RegionBoard`.
- **Texts:** no new one. All answers use texts that are there.
- **Data, settings, database, API, other repositories:** none. `l2nx.flood-protection.character-select` now counts only entries, as `settings.md` says.

## Out of scope

- An entry into the game that comes too soon after the last one is still dropped without an answer (`SelectCharacterHandler`,
  l2nx/nx-l2#1032).
- The clan halls that are won in a siege are on no region page, as before.
- Everything else the classes named here do.
