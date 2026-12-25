# Looking for a party: design

- **The registry owns the rooms.** `MatchingRooms` alone changes a room and who is in it, so a room always has an owner who is in it, and ends with its last member. Rejected: rooms that are found abandoned and swept when somebody opens the list.
- **A player keeps the number of its room, not the room,** as every component keeps an id.
- **The party knows of no room.** It publishes `PartyJoined`, `PartyLeft` and `PartyLeaderChanged`; the slice listens. Rejected: calls from the party, which made the two slices depend on each other.
- **A page is a part of the list as it is now.** Rooms come and go while a player leafs, so a room can move to the page before; it is never on two pages at once. Rejected: a list kept for each player.
- **Both lists cost more of the packet limit,** and each player may ask for one a second: the server looks through everybody.
- **An invitation names the room.** Its owner may own another one by the time of the answer.

## Open questions

None.
