# Design: what a client sees of a crowd

## How to change a rule

The rules are expected to change often: the numbers are first values, and what a player notices shows only in the real client.

| Change                                        | What it takes                                                                                                                               |
| --------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------- |
| a number                                      | `l2nx.replication.crowd.near-viewers`, `.near-refresh` in the settings of the server, a restart. A new default also changes its requirement |
| show or hide a kind of event for far viewers  | one row of the rule table in the code, the requirement the Purpose names for it, one test                                                   |
| another reason to see a player whole          | one condition in the one place that asks "does this viewer see it whole", a new requirement "Whole at any distance: …", one test            |
| all rules off                                 | `near-viewers` above the number of players online                                                                                           |

A change of a rule is an OpenSpec change with `MODIFIED` for the requirement it touches; each rule is a requirement of its own, so nothing else has to be read or repeated.
What a change costs is estimated with the table under "What it costs" and proved by the load run `load-battle` at 2,500 players in one place.

## Decisions

1. **The rules are one table in the code: kind of event → who gets it.** Three values: everybody, whole viewers only, whole viewers now and the others later. The
   code that sends an event names its kind and asks nothing else. Rejected: a condition at each place that sends, as rules would then be spread over a hundred places and drift apart.
2. **Near is a number of viewers, not a distance.** Around an epic boss everybody stands within a few hundred units, and a radius would let all of them through. Rejected: a
   radius; a radius that shrinks with the crowd, which is the same number computed in a harder way.
3. **400, not 300.** The client of High Five can be set to draw 10 to 400 characters or all of them, so 400 is the largest limit it knows itself. It costs 7 MB/s more than 300.
   Players who set no limit are the ones who may notice.
4. **The same number says when it begins.** With 400 viewers or fewer all are near, so there is no second threshold and no step in what players see.
5. **A far viewer gets an appearance when it becomes near, not every 2 seconds.** In the measured crowd a character changes its appearance once in 33 s, so an interval of
   2 s has nothing to put together and saves nothing. Rejected as well: together with the next movement; in a fight everybody moves, so that is every change again (120 MB/s).
6. **Speed goes with the appearance.** Protocol 267 has no small packet for it: a change costs 424 bytes for each viewer. Sent to all at once it would add 37 MB/s when everybody
   changes speed once a minute, and one area slow of an epic boss would be 2.6 GB. The price is that a far player may jerk a little after its speed has changed on the way.
7. **Command channel, clan and alliance are strangers.** A channel has hundreds of members; to show them whole to each other takes away a part of what the rules save, and
   nobody heals by the swings of another party.
8. **No margin at the border.** The 400th viewer may see swings now and not 2 seconds later. A second number (near from 400 on, far from 450 on) would hide that; it is
   added when somebody sees it in the client.
9. **An event without a rule is shown.** A forgotten rule costs traffic, which the load run shows; a forgotten event would be a hole in the picture that nobody reports.

## What it costs

2,500 players in one place, protocol 267, `[C]` from a measured crowd of 1,000 standing load bots:

| Near viewers | Appearance of far players    | MB/s | Gbit/s | Cores of the event loops |
| ------------ | ---------------------------- | ---- | ------ | ------------------------ |
| all          | at once                      | 263  | 2.1    | 10.4                     |
| 300          | every 2 s                    | 116  | 0.9    | 2.8                      |
| 400          | every 2 s                    | 123  | 1.0    | 3.2                      |
| **400**      | **when it becomes near**, a crowd that keeps its places | **54** | **0.4** | **2.5** |
| **400**      | the same, a crowd that mixes | **90** | **0.7** | **2.9**                |

A new shape for everybody adds up to 7 MB/s, when each of 2,500 changes it every 5 minutes. The share of each kind in that crowd:

| Kind                                   | Packets | Bytes `[C]` |
| -------------------------------------- | ------- | ----------- |
| hits                                   | 44%     | about 40%   |
| casts                                  | 21%     | about 18%   |
| target taken and left, turning         | 18%     | about 6%    |
| appearance                             | 7%      | about 30%   |
| death, getting up, stopping            | 10%     | about 5%    |

## How it is sent

A broadcast stays one entry per event loop. `Viewers` keeps a second set of groups, the near viewers, for a player with more viewers than `near-viewers`. An event for everybody
goes to all groups; an event for whole viewers goes to the near groups, and one by one to the few who see the player whole for another reason. The near viewers are chosen
through the queue of the replication phase and within its budget, from the cells of the visibility grid, not from the distances of all pairs.

## Risks

- **A viewer keeps an appearance for ever** if it is not told on becoming near. Test: random walks, changes and selections; at the end every near viewer has the current appearance.
- **Choosing the near viewers costs more than it saves** in a crowd that mixes. The load run measures the pass with it; `near-refresh` is the lever.

## Open questions

None. What only the real client can answer (whether 400 is enough, whether the border or a late speed is visible) is part of the checks before launch,
[#363](https://github.com/l2nx/nx-l2/issues/363).
