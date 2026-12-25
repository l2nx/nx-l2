# Design: members of a clan

1. **Two rows change only when somebody leaves,** by themselves or expelled: the row of the clan holds its next leader and its penalty, the rows of its subunits their leaders, the row of the character its clan and its own penalty. Joining writes the character only, a new leader the
   clan only, so those need no common save.
2. **A member in the world leaves in a linked move** (`WriteBehind.move` with `join`), like everything else that two holders give each other.
3. **A member who is not in the world is expelled under a hold of both.** The right and the membership are asked before the hold, so that nobody holds a stranger, and again inside it, because the clan may have changed meanwhile. The memory of the clan
   follows at once, so nobody makes the expelled their leader while the commit runs; one transaction writes both rows; then the hold ends. Whoever has entered meanwhile is expelled as a member in the world. Rejected: linking the row of the absent
   character to the save of the clan: whoever enters in between comes with the old row, and the group of saves could wait for the hold of its own member for ever (see the change `nx-l2-friends`, design item 2).
4. **The write-behind learns of that transaction by saving the clan right after it.** The write-behind compares the memory with the rows it stored last, and it does not know what somebody else has stored. Telling it the row from memory would be
   wrong: the hold may have to save first, the clan goes on changing meanwhile, and such a change would count as stored and be lost.
5. **A member on the loading screen is disconnected first.** They are neither in the world nor away, and a client may stay there for ever. Rejected: waiting, which lets a member refuse to be expelled.
6. **Changes are told once for a pass,** at its end, by `Loop.defer`. Rejected: a timer, which shows the change later for no gain. Each clan, each member and each whole window is a piece of the mass work of the world. A piece is not split by receivers: the window of 220 members costs the loop 1.4 ms, since it is written once for all.
7. **There is no second place for rights:** `Player.hasAccess` asks the rank of this moment. `ClanRules` holds only what stands against joining, leaving and expelling.

| Commands                                | View events                                             |
| --------------------------------------- | ------------------------------------------------------- |
| `InviteToClan`, `AnswerClanInvitation`  | `ClanInvited`, `ClanJoined`, `ClanMemberJoined`         |
| `LeaveClan`, `ExpelFromClan`            | `ClanMemberLeft`, `ClanClosed`                          |
| `ShowClan`                              | `ClanShown`, `ClanChanged`, `ClanMemberChanged`         |

## What is standard

Components, commands and view events of spec 003, linked saves and holds of its persistence chapter, `PlayerRequests` for the invitation.

## Threat model

A player with a changed client who sends any packet at any time. They want to be in a clan without a yes, to expel without the right, to keep somebody else's character from being saved or from entering, to stay in a clan that expels them, to flood a clan. The right is asked before anybody is held, and invitations, expulsions and the window have their packet limits. Out of scope: an officer who
misuses a right their leader gave them.

## Open questions

None.
