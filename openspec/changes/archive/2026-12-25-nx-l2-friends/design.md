# Design: friends and the block list

1. **A friendship has two rows, one for each side, and both commit together.** It begins with both in the world, so their saves are linked, as for an exchange. Rejected: one row for a pair, which both characters would write; a repair at the start of
   the server, which hides the loss until then.
2. **It ends in the database first, wherever the two are:** both are held (`WriteBehind.hold`), one statement deletes both rows, and then the memory of whoever is loaded follows. Until then nobody enters or leaves with the old row, so a database that does
   not answer keeps both waiting, as for a mail. Rejected: changing the memory at once and linking the row of an absent friend to the save of the player. Whoever leaves in between keeps their side, and the group of saves could wait for the hold of its own
   member for ever.
3. **The window is one event for both clients,** and it needs the level and the class of absent friends, which only the database has. One query for all of them, none while another one runs, no query when all are there. Rejected: a second event for
   the 557 client alone, since a slice does not know who plays which client.
4. **Who enters or leaves the world tells their friends** through the life cycle of a player, no longer `Player` itself.
5. **The block list is a slice of its own,** `block`, below `request`, `chat`, `mail` and `friend`, which all ask it. In the slice `friend` it would close a circle: a request asks whom somebody has blocked, and a friendship begins with a request. That a
   friend cannot be blocked is said by `friend` through `BlockObstacle`, as a duel stands in the way of a store.
6. **One command for the one packet of both clients,** with the action in it. The High Five client reads the list in its chat, the 557 client in a window.

| Commands                                                 | View events                                                      |
| -------------------------------------------------------- | ---------------------------------------------------------------- |
| `InviteFriend`, `AnswerFriendInvitation`, `EndFriendship` | `FriendInvited`, `FriendAdded`, `FriendRemoved`                  |
| `ShowFriends`, `ListFriends`                             | `FriendsShown`, `FriendPresenceChanged`; the list is chat lines  |
| `SayToFriend`                                            | `FriendSaid`                                                     |
| `UseBlockList`                                           | `BlockedShown` (557); the list is chat lines for High Five       |

## What is standard

Components, commands and view events of spec 003, linked saves of its persistence chapter, `PlayerRequests` for the invitation.

## Threat model

A player with a changed client who sends any packet at any time. They want to be somebody's friend without a yes, to read who is in the game without being a friend, to flood a friend or the database. Out of scope: a friend who writes what the other
does not want to read; the friendship can be ended.

## Open questions

None.
