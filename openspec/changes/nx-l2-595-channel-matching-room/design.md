# Matching rooms for a command channel: design

- **The room follows the parties, by one step.** Whatever changes in a party or a channel, `ChannelRooms` compares each member with what it is now, and tells the difference. Rejected: a rule for each way into a party and out of it, of which there are nine, and a forgotten one leaves somebody in a room it does not belong to.
- **A registry of its own.** The members are of other kinds than those of a party room, nobody is invited, and the room ends with its channel and not with its last member. Shared are the settings, the search and the pages. Rejected: one class for both kinds, with a branch in almost every method.
- **A player may be in a room of each kind.** The leaders of the parties are in the room of their channel without asking and cannot leave it, and they must still be able to look for members of their party.
- **The list is a list also for a member.** The client asks for it by itself whenever the window opens; an answer with the room would hide the window of the party rooms. A member comes back to the window by entering its own room.

## Open questions

None.
