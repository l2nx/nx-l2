# Design: alliances of clans

1. **The state stays where it is stored:** an alliance is the id of the clan that leads it, with a name and a crest in every clan of it. Rejected: an entity of its own. Nothing of it outlives its clans, and all it does is change them.
2. **One class has the rules and the changes.** The packets of both clients and the village master call it, so none of them can forget a rule.
3. **A clan that is invited is asked about twice,** before the question and after the answer, by the same rule: a war, a penalty or a full alliance may have come between.
4. **What changes several clans is one linked move.** The crest goes first, while the clans are still in the alliance, and its row is deleted only after that commit.

| Commands                                        | View events               |
| ----------------------------------------------- | ------------------------- |
| `InviteToAlliance`, `AnswerAllianceInvitation`  | `AllianceInvited`         |
| `LeaveAlliance`, `ExpelFromAlliance`, `DissolveAlliance` | `ClanChanged`, messages |
| `ShowAlliance`                                  | `AllianceShown`, messages |

## What is standard

Commands and view events of spec 003, linked saves of its persistence chapter.

## Threat model

A player with a changed client who sends any packet at any time. They want to take a clan into an alliance or out of one without leading it, to avoid a penalty, or to keep a clan in an alliance that is over. Out of scope: a leader who misuses the right they have.

## Open questions

None.
