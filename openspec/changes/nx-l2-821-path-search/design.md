# Design: the way around an obstacle is searched off the world loop

Read on the open part of train 56. The design of 2026-12-22 for [#364](https://github.com/l2nx/nx-l2/issues/364) is the base; two of its steps are in the code: a search is an object of its thread
and knows the terrain only, and an order can wait for its way (`Route.WAIT`, `AwaitedWay`).

## What was measured

Two sieges with 1,000 load bots, the same seed, with and without the rules of the crowd; samples of the world loop every 20 ms from the opened gates to the end.

| | With the rules | Without |
| --- | --- | --- |
| Samples of the loop | 3,160 | 2,297 |
| `Creature.moveToLocation`, whole | 531 (16.8 %) | 594 (25.9 %) |
| `Geo.findPath` in it | 475 (15.0 %) | 543 (23.6 %) |
| of that: the search over the terrain | 456 | 525 |
| of that: straightening, which asks about doors | 19 | 18 |
| `Geo.reachable`, the question whether the straight way is open | 17 | 10 |
| Called by a click on the ground | 474 of 475 | 543 of 543 |
| Loop busy | 16.8 % | 10.7 % |

- By calculation the searches take about 2.3 % of the time of one core, 0.17 ms for each click when spread over all clicks, those without a search included `[C]`.
- One search costs 0.5 to 1.0 ms when it finds a way (p50, by distance) and 1.2 ms when there is none; it ends after 7,000 cells, 2 ms at most `[M]` (18,000 searches between places where monsters
  live, [#364](https://github.com/l2nx/nx-l2/issues/364)).

## 1. Who asks for a way, and who needs the answer at once

| Who | Place | Needs it in the same pass | Now |
| --- | --- | --- | --- |
| A player clicks on the ground | `Routes.around` from `Creature.moveToLocation:2162` | no: nothing after the order reads the way, the client is told of the walk when it begins | **leaves the loop** |
| A player walks to somebody: talk, trade, pick up, cast | the same, from `AbstractAI.moveToPawn` | no, but the goal is a point before somebody who moves: an answer from a moment ago is for another point | stays; own limit of searches |
| A player attacks | none: `moveToLocation` searches no way for an attack | | |
| A monster in pursuit or on its way | `Routes.pursue`, `Routes.around` | no | stays: pieces of `MassWork` |
| A summon is ordered to attack | `OrderSummonHandler:147`, `SummonAI:62` | yes: the order is refused at once when no way leads there | stays; limit of its owner |
| A summon follows, a summon uses a physical skill | `SummonAI:84`, `SummonAI:93`, `Summon:631` | yes: which intention it takes, whether MP is spent | stays; limit of its owner |
| Warm-up at the start | `PathWarmUp:79` | yes, before anybody plays | stays |
| GM command `//path_find` | `AdminPathNode:43` | no, but nobody waits for it | stays |

So one caller moves, the one that costs everything that was measured.

## 2. What a search reads

- **The terrain does not change under it.** The cells of a tile are never written: an edit by a GM puts another tile in the place of the old one, with release and acquire. A search beside an edit may see
  the old tile here and the new one there; the walk asks about each step anyway.
- **It reads neither doors, fences nor instances.** They are asked by `GeoEngine.straighten` and at every step of the walk, and both stay on the loop. So there is no copy of the doors that could be old,
  and a door that closes during the search counts, which it does not when a copy is taken before.
- **It reads nothing of the world.** What goes to the thread are six numbers, the place and the goal. What comes back is the list of turns, which cannot be changed.
- **The memory of a search belongs to its thread** (`GeoEngine.pathSearch()`: "a new one, for a thread that will search"). The loop keeps its own for those who stay.

## 3. When the answer is still wanted

One click is one request: an object with the place, the goal and one volatile mark "given up". The order that waits (`AwaitedWay`) holds it, the search takes it along and the answer brings it back. On the
loop the answer counts only when the order still waits for **this very object**. That is the number of the request, without a counter that somebody has to raise.

| Meanwhile | What removes or replaces the order | What becomes of the answer |
| --- | --- | --- |
| another click on the ground | takes its place (`Routes.await`), or removes it when its way is straight (`Routes.stopAwaiting`) | dropped |
| the player stops, is teleported, stunned, dies, leaves the game | `Creature.stopMove`, called by all of them | dropped |
| an attack, sitting down, a cast that takes time | the walk is stopped, or the intention is not "move to" any more, asked when the answer comes, as `Routes.giveAgain` does today | dropped |
| a toggle or a skill without a time to cast | nothing: a walk goes on beside it | used |
| the walk before the click meets a closed door | nothing: only that walk ends there | used |
| the player has gone on along the walk before | nothing | used when it stands in the same cell or the straight way to the first turn is open; else searched once more, within the player's limit of searches |
| a door has closed | nothing | used: straightening and every step ask about the door as it is now |
| root, or anything else that forbids walking | nothing | the order is given again and refused as if it had just come |

- **Who takes an order away marks its request,** in the two methods of `Routes` that do it. A thread reads the mark before it begins, so a request given up in the queue costs a read and no search. One that is
  searched already runs to its end, 2 ms at most.
- A taken answer goes into the memory of the last search (`LastPathSearch`), and the same order is given again. It finds the way there, as an order repeated on the spot does now: one way through
  `moveToLocation`, not two.
- **A search that fails** is written into the log and answered with "no way" (`GeoPath.NONE`), like a goal nobody can reach: the thread lives on, and no order waits for ever.

## 4. How many wait, and what happens beyond

- **A player has one order that waits,** the newest. A click costs a piece of the player's limit as today: five searches at once, then two a second; beyond it the player walks as far as the straight way is open.
- **At most 256 requests wait for an answer.** The loop is the only one that hands them out, so it counts them itself: one more with each order that begins to wait, one less when the order is answered or
  taken away. The 257th click is never handed out, it is answered at once: as far as the straight way is open, the answer to somebody over its own limit. The executor refuses nothing, because a refusal of
  `ThreadPoolExecutor` is an exception with its stack, and just when many click it would be made for each click. With no way at all for each of 256 the last one waits 0.15 s, and 0.26 s when each takes the longest time there is `[C]`.
- **The loop never waits.** It hands out without a lock held by a searching thread.
- **Answers have the bound of `MassWork`:** the messages of the inbox have none, all that wait at the begin of a pass run in it. So the message of a thread only puts the answer at the end of a list, and one
  piece of the kind `WAY` takes them from it. Together with everything else in `MassWork` they have 5 ms in 10, the rest comes in the next interval. When nothing waits there, the walk begins in the same
  pass. An answer costs the loop the straightening, about 25 µs `[C]`, and the start of the walk, as today.
- **Answers to players go before the searches of monsters.** The queue of a kind keeps its order, so an answer would stand behind a pack that looks for its ways, 1.2 ms each. Therefore the piece is asked for
  with `MassWork.runNext`, which puts it before all others of its kind; it gives one answer and, while there are more, asks for itself in the same way, as the exits do (`MassWork.goOnLeaving`). So no monster
  searches while a player's answer lies there, the players are served in their order, and blows and flags keep their turns between two answers. Two threads give at most two answers in a ms, each of 25 µs, so the monsters get their turn as well. Rejected: a kind of its own, because the kinds of a fight take
  turns, and each answer would wait for one search of a monster; an answer as a piece of its own by `runNext`, because the last would come first.
- **At the stop of the server** answers are taken as long as the loop runs, as any other message. The threads end after it, and an answer to a loop that has stopped is dropped.

## 5. What the client sees

- Between click and answer: what it shows today between the click and the packet of the walk. Who stands stands, who walks goes on along the walk before, up to its next turn.
- Nothing is sent when an answer is dropped: the order that replaced it has its own answer.
- **How much later:** the search itself (0.5 to 1.2 ms, spent before the answer today as well) and the wait for the next pass, at most `pass-min` (5 ms) after the one before plus what is left of a running
  one. In the siege of 1,000 a pass began every 2 ms on average, half of them took 0.2 ms and 99 % under 2.7 ms. So about 1 to 5 ms more, at a load bot that waits 16 ms for its walk today (p50). A
  straight walk is not later at all.

## 6. The cheap ways first

| Way | What it takes away | Verdict |
| --- | --- | --- |
| Ask for the straight way first | everything a straight click would cost | **there already:** a search begins only when the straight way ends more than 30 units short |
| The same click again | a repeated search | **there already:** a click into the same cell while the player walks that way does nothing; from the same place to the same goal the last search is remembered |
| The same click again where no way was found | a search of 7,000 cells for each click while the player walks up to the wall | not remembered today, as the place changes. The load bots do not click so, hence no gain in the measured case; players do |
| Fewer cells per search | half the time with 3,000 instead of 7,000 | rejected in #364: 7 to 48 % of the ways found today would be lost |
| A faster queue inside the search | about half of the search goes into its heap (45 to 51 % of its samples), so a third to a half at best `[G]` | a gain, but the largest piece of the loop stays there, and it may choose another one of two equally short ways |

None of the ways already in place can give more: what is left are real searches.

**What the clicks of the load bots need,** repeated on the geodata without a server `[M]` (one thread, times beside other work):

| Clicks | Straight | Way found | No way found | Time in searches without a way |
| --- | --- | --- | --- | --- |
| 8,000 in the fight, 150 to 400 units | 7,571 | 409 | 20 | 34 of 78 ms |
| 500 from before the castle to its entrance | 0 | 19 | 481 | 762 of 793 ms |
| 1,496 from the entrance to a place inside | 1,034 | 147 | 315 | 517 of 691 ms |
| 2,586 around hunting places, about 900 units | 2,075 | 258 | 253 | 385 of 508 ms |
| 2,567 around hunting places, about 1,800 units | 1,542 | 279 | 746 | 1,147 of 1,379 ms |

- So the price is the search that ends without a way, and most of those goals can be reached: without the limit of 7,000 cells all from the castle have a way. The search guessed the rest of the way as if it
  stepped slantwise and stepped to four sides only. That is a defect of its own, [#829](https://github.com/l2nx/nx-l2/issues/829), which lands before this change:

  | 3,041 clicks whose straight way is blocked | Before #829 | Four sides, right guess: rejected | Eight sides: #829 |
  | --- | --- | --- | --- |
  | A way is found | 1,168 | 1,797 | 1,910 |
  | Cells looked at for a search | 5,125 | 3,821 | 3,931 |
  | Length of the walk, ways found by both | 1 | +4.2 % | -0.1 % |

- **It makes no search cheaper:** fewer cells, more work for each, together about what it was. A goal nobody can reach costs 7,000 cells as before. So the threads are needed as before, and both land in the
  same release.

## 7. Decisions

1. **Threads of their own, two.** Not Boot's `applicationTaskExecutor`: it writes the saves, and work for the processor would hold them up. Not virtual threads: a search never waits for anything. Two, so
   that a search without a way holds up only half of the others; 1,000 fighting players need 2 to 3 % of one `[C]`.
2. **Built like `PasswordHashing`,** in `partition/PathSearchThreads`: a `ThreadPoolExecutor` with the standard meters `executor.*`, name `l2nx-path-search`. Its queue needs no bound, the loop has one (section 4). The bean is no `Executor`: next to one Spring Boot makes no task executor of its
   own, and that one writes the saves. No setting: nobody has a reason to change the two numbers.
3. **Only the click on the ground.** Rejected: all callers at once. A summon needs its answer at once, and monsters already wait in a way that bounds a pass; moving them would change the order of a fight
   without a measured gain.
4. **Rejected: a copy of the doors for the search,** so that it finds a way around a closed gate. Another behaviour than today, and the copy is old when the answer comes.
5. **Rejected: search on the loop when little is under way.** Two paths to test, and the load decides which one a player gets.

> 🤖 Machine decision, 2026-12-25: two threads, 256 waiting searches, and only clicks on the ground. Not validated by a human.

## 8. How it is proved

- **The same siege twice** (`load-siege`, 1,000 load bots, seed 42, with the rules of the crowd), before and after on one base that has #829 already, or the threads would get the credit for it: samples of
  `PathSearch` on the world loop from a click 0. The numbers "before" are those of that run and not the 475 samples above; the loop is less busy by their share; `MOVE_TO` of the load bots at most 5 ms later at p50; no pass longer than before.
- **Red tests before the change,** with threads run by hand:
  - an answer after a second click: the player walks to the second place, never to the first;
  - an answer after a teleport, after death, after sitting down, after a cast has begun: no walk;
  - a door closed between click and answer: the player stops before it;
  - the player has walked on meanwhile: it does not turn back to where it stood;
  - five clicks during one search: two searches, the first and the last;
  - an order taken away in the queue: no search for it;
  - 256 waiting and one more click: that player walks up to the obstacle at once, nothing is handed out for it and no exception is made; one answer later the next click is searched again;
  - a search that throws: the player walks up to the obstacle, the next request of the same thread is answered;
  - a full queue of monsters that search, then an answer: the player sets off in the next portion, before any further monster searches; three answers at once: in their order;
  - 400 answers in one pass: at most 5 ms of them in it, by a clock run by hand as in `MonsterPathTest`, and every player has its walk in the end.
- **A pass that hands out 100 searches of 2 ms each** ends without waiting for one of them.

## Open questions

None.
