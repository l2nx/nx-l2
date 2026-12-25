# Design: ranks and subunits of a clan

1. **Each command asks for the right where it changes something,** by `Player.hasAccess`, which goes by the rank of this moment. A change is made in one place, so there is no class of rules beside it.
2. **Nobody gives or takes more than they have:** a member who manages ranks moves others, and themselves, only between ranks whose rights are within their own, and leaves alone who has more. The rights of a rank are set by the leader alone.
3. **Members change subunits only by an exchange,** so no subunit grows beyond its size. The academy is joined by an invitation and left by a graduation, never by an exchange.
4. **Two members who change together are stored together,** wherever the two are: both are held, the rules are asked again, and one transaction writes both rows (`HeldRows`, which the expulsion of an absent member and the end of a friendship use too). Rejected: a linked move when both are in the game and a hold otherwise, two ways for one thing.
5. **What the client shows of a member answers everybody in the clan:** it is what the window of the clan is for.

| Commands                                     | View events                                  |
| -------------------------------------------- | -------------------------------------------- |
| `ShowRanks`, `ManageRank`                    | `RanksShown`, `RankPrivilegesShown`          |
| `ShowMemberRank`, `SetMemberRank`            | `MemberRankShown`                            |
| `ShowMember`                                 | `ClanMemberShown`                            |
| `ExchangeMembers`, `ChangeSponsor`           | the window of the clan, a message            |

## What is standard

Components, commands and view events of spec 003.

## Threat model

A player with a changed client who sends any packet at any time. They want more rights in their clan than the leader gave them, or to disturb the order of a clan they are in. Out of scope: an officer who misuses a right their leader gave them.

## Open questions

None.
