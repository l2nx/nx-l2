# Design: requests between players, and the party

1. **A request is a record of the slice it belongs to,** such as `PartyInvitation`, and its type says what it is about. Rejected: an enum of kinds, which knows every slice and cannot carry what was offered.
2. **Both players carry the open request** as a component with the handle of the other one and the time it ends. The time is looked at when somebody asks, so there is no timer. Rejected: one table of requests in a manager,
   which has to be cleaned by hand.
3. **Whoever leaves the world ends the request.** The same character may be back within the time, and has asked for nothing.
4. **One place decides who may ask:** the block list first, then the asking player, then the other one. The older requests ask there too, until they move.
5. **One rule for the invitation and the answer,** `PartyRules.refusal`, asked at the moment somebody joins. The invitation names the party it leads to: an inviter who is in another party by now brings nobody into it. When the
   party is gone, a new one begins and shares loot as the invitation said.
6. **An open invitation does not keep the invited player from anything.** They walk, fight and use shots; only another request has to wait.
7. **A member has changed** (second delivery): the moment stays where it is, in the replication, at most once in its interval and only when a bar has moved. One event for all members, one frame for each protocol. Rejected: a
   timer of the party, a second calculation of the same thing. The vitality a 557 client shows goes with that event and tells nobody on its own.
8. **Two deliveries:** requests and invitation, then the window.

| Commands                                                      | View events                                                                                                           |
| ------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------- |
| `InviteToParty`, `AnswerPartyInvitation`                      | `PartyInvited`, `PartyInvitationAnswered`                                                                             |
| `LeaveParty`, `DismissPartyMember`, `ChangePartyLeader`       | second: `PartyShown`, `PartyMemberJoined`, `PartyMemberLeft`, `PartyClosed`, `PartyMemberChanged`                     |
| second: `ProposePartyDistribution`, `AnswerPartyDistribution` | second: `PartyDistributionAsked`, `PartyDistributionDecided`                                                          |
|                                                               | second: `PartyMemberAbnormalsShown`, `PartySummonShown`, `PartySummonChanged`, `PartySummonLeft`, `PartyPositionsShown` |

## What is standard

Components, commands and view events of spec 003, the clock of the game. Nothing else is needed.

## Threat model

A player with a changed client who sends any packet at any time, and two of them together. They want into a party whose leader has not asked them, a party where none may be, or to keep somebody else from doing anything. One
command at a time runs on the world loop. Out of scope: a leader who invites whom the other members do not want.

## Open questions

None.
