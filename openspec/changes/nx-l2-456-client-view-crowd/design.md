# Design: what a client sees of a crowd

## How to change a rule

The rules are expected to change often: the numbers are first values, and what a player notices shows only in the real client.

| Change                                        | What it takes                                                                                                                               |
| --------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------- |
| a number                                      | `l2nx.replication.crowd.near-viewers`, `.near-refresh` in the settings of the server, a restart. A new default also changes its requirement |
| show or hide a kind of event for far viewers  | the value of its row in the table `CrowdEvent.Kind` (`AT_ONCE`, `LATER`, `NEVER`), the requirement the Purpose names for it, one test |
| another rule for one packet or event only     | the kind its class returns from `crowdKind()`; a new row when no kind fits                                                                  |
| another reason to see a player whole          | one condition in the one place that asks "does this viewer see it whole", a new requirement "Whole at any distance: …", one test            |
| all rules off                                 | `near-viewers` above the number of players online                                                                                           |

A change of a rule is an OpenSpec change with `MODIFIED` for the requirement it touches; each rule is a requirement of its own, so nothing else has to be read or repeated.
What a change costs is estimated with the table under "What it costs" and proved by the load run `load-battle` at 2,500 players in one place.

## Decisions

1. **The rules are one table in the code: kind of event → who gets it.** Far viewers get it at once, later or never. The
   class of a packet or view event names its kind, so the hundred places that send one stay as they are. `broadcastPacket`, `broadcastSkillPacket` and
   the methods of `Replication` take nothing else; `OTHER` says that the rules do not name it. An appearance and the speeds go out as a `StateChange`, which gets a row of its own. Rejected: a condition at each place that sends, as rules would then be spread over a hundred places and drift apart.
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
9. **The near viewers are taken from the cells of a grid of 128 units, nearest cells first.** The distances of all pairs would be 3.1 million every second for 2,500 players. A choice
   looks at about as many players as it takes. The last cell is cut to the number, or a crowd piled up at a boss would all be near, and each player begins at another place of that cell:
   otherwise all 2,500 would be shown to the same 400 clients, and the rest would see nobody fight.
10. **"Sees it whole" is a set that is chosen anew, not a question at each event.** At each choice every player in a crowd gets its set: the nearest, and whoever is linked to it: who has
   selected it (the server keeps that list for the HP already), its party, whom it has attacked in the last 15 seconds, game masters and observers. Between two choices only a selection and an
   attack add somebody, at once. Nobody is taken out in between, so no event that ends a reason can be forgotten; it costs a viewer up to 2 seconds of events too many.
11. **Whom an area cast reaches is known at its start,** since the server lists the targets of a cast before it sends it. Both the start and the launch go to those of them who are far, so no
   search of its own is needed.
12. **Whether a viewer has the current appearance is one bit for each pair, and that is cheap:** each player online has a small number, each player in a crowd a bit set over these numbers,
   3 MB for 2,500 players in a crowd with 10,000 online. A change clears the set and sets the bits of those who get it; who begins to see the player whole and has no bit gets the
   appearance. Rejected: a version for each pair (25 to 50 MB); the appearance at every becoming near (424 bytes each time, also when nothing has changed).
13. **An event without a rule is shown.** A forgotten rule costs traffic, which the load run shows; a forgotten event would be a hole in the picture that nobody reports.

## What it costs

2,500 players in one place, protocol 267, `[C]` from a measured crowd of 1,000 standing load bots:

| Near viewers | Appearance of far players    | MB/s | Gbit/s | Cores of the event loops |
| ------------ | ---------------------------- | ---- | ------ | ------------------------ |
| all          | at once                      | 263  | 2.1    | 10.4                     |
| 300          | every 2 s                    | 116  | 0.9    | 2.8                      |
| 400          | every 2 s                    | 123  | 1.0    | 3.2                      |
| **400**      | **when it becomes near**, a crowd that keeps its places | **54** | **0.4** | **2.5** |
| **400**      | the same, a crowd that mixes | **90** | **0.7** | **2.9**                |

**These numbers hold for players who stand and fight.** Movement is shown to everybody, and it is not in the table: when each of 2,500 players starts to walk every 4 s `[G]`, start, walk to
the target and stop are 3.9 million packets a second, **about 109 MB/s and 7 cores more** `[C]`, more than everything else after the rules. `load-battle` measures it.

A new shape for everybody adds up to 7 MB/s, when each of 2,500 changes it every 5 minutes. The share of each kind in that crowd:

| Kind                                   | Packets | Bytes `[C]` |
| -------------------------------------- | ------- | ----------- |
| hits                                   | 44%     | about 40%   |
| casts                                  | 21%     | about 18%   |
| target taken and left, turning         | 18%     | about 6%    |
| appearance                             | 7%      | about 30%   |
| death, getting up, stopping            | 10%     | about 5%    |

**How soon a client knows everybody** is set by the rate and not by the processor: characters shown × 450 to 540 bytes / rate. Measured with 500 players 3.3 to 4.1 s and with 1,000 13 to 18 s; with 2,500 it would be 75 to 90 s `[C]`.

## How it is sent

A broadcast stays one entry per event loop. A player with more viewers than `near-viewers` has a second set of groups, those who see it whole. An event for everybody
goes to all groups; an event for whole viewers goes to the groups of those who see the player whole. They are chosen in the replication phase and within its budget.

Rules for the code of the sending, from the review of the first part `[C]`:

- **The grid is filled by time, every 500 ms,** not before each pass that chooses: 10,000 players cost 0.3 to 1 ms. It is emptied when no player is in a crowd, or it would hold players
  who have left.
- **The choices are spread over the 2 s and served after both queues of the state.** A crowd that forms at once makes 2,500 of them due together, 35 to 103 ms, and nobody's HP may wait for that.
- **They have a budget of their own, 2 ms a pass,** beside `pass-budget`. The end of a crowd waits for its turn too: when the losers of a siege are sent away at once, everybody behind needs
  the looks of everybody who stays, at least 200 ms if done in one pass.
- **What is the same is kept:** the set of a choice is reused, and the groups of the whole viewers stay as they are when the same are chosen again. Looks for those who are behind are written once and
  shared.
- **`Crowd` lives as long as its player is in a crowd,** with three bits for each viewer: has it in view, sees it whole, has its current looks. An attack from before the crowd is not remembered.
- **Whether a viewer has the player in view is a bit at the shown player,** not a question to the view of the viewer. `CrowdChoiceBenchmark`, 2,500 players who see each other `[M]`: the 400
  nearest cost 39.5 µs with 400 questions to 400 views and 7.2 µs with bits. A whole choice with the views is 43 µs, at 1,250 choices a second 54 ms, 5% of the loop; with the bits about
  11 µs and 14 ms `[C]`. The bits use the player numbers of decision 12, 3 MB more, and are kept only for players in a crowd.
- **The grid is one table of 256 by 256 places,** and cells that share a place hang on a chain. Cells next to each other lie next to each other in memory, which a hash map scatters. The chosen
  are a list and a row of bits by player number instead of a hash set. Filling the grid with 10,000 players costs 0.34 to 0.39 ms `[M]`, twice a second, about as before; one choice in the
  crowd of a siege is about a third cheaper, 16.4 µs after 26.5 µs `[M]`, measured in different runs. A square of cells for each region chose as fast and took twice as long to fill.

## Measured with 1,000

`load-siege`, 1,000 load bots, protocol 267, commit e785f44d9b, 2026-12-25, one run a side with the same seed, inside the walls `[M]`:

|                                       | With the rules | Without   |
| ------------------------------------- | -------------- | --------- |
| Traffic                               | 16.1 MB/s      | 18.4 MB/s |
| Cores of the event loops, all threads | 1.87           | 1.78      |
| World loop busy                       | 16.9%          | 11.8%     |
| Longest pass                          | 16.8 ms        | 9.0 ms    |

**With 1,000 the rules save 12% of the traffic and cost the world loop 5% of its time, and the event loops gain nothing.** 5.4% of the choices changed nobody, each of the others changed 22 viewers.
Half of the long passes came in one second in which the whole machine was slow. The numbers for 2,500 above are still calculated ([#822](https://github.com/l2nx/nx-l2/issues/822)).

## Risks

- **A viewer keeps an appearance for ever** if it is not told on becoming near. Test: random walks, changes and selections; at the end every near viewer has the current appearance.
- **Movement becomes the largest part.** If the run confirms the calculation, the rules alone do not bring a moving crowd of 2,500 into one gigabit. The next rule would be about it, for
  example far viewers get at most one order of a player in 2 s, or only one that leads out of its cell of 128 units. Not decided here: it changes where a far player is seen to stand.
- **Choosing the near viewers costs more than it saves** in a crowd that mixes. The load run measures the pass with it; `near-refresh` is the lever.

## Open questions

None. What only the real client can answer (whether 400 is enough, whether the border or a late speed is visible) is part of the checks before launch,
[#363](https://github.com/l2nx/nx-l2/issues/363).
