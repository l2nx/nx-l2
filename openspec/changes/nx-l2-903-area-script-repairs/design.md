# Design

Each repair comes after the conversion of its script and changes only that script and its test. Each test is red before the repair.
Sections 5 and 6 change what §6 of the design of `nx-l2-384-area-scripts-2` keeps: its table of the host and its row of the staff.

## 1. Dragon Valley: the points of a party (#905)

The points of a class are whole tenths (`int`): 15 for the Arcana Lord, -6 for the three healers, and so on, the table of the conversion
times ten. The sum is an `int`; 10, 20 and 30 give Morale Boost of level 1, 2 and 3. Nothing else changes: who counts, the distance, the
party of three.

The test plays the party of the issue (Hell Knight, Archmage, Doomcryer) in every order, and the sums at 20 and 30.

Rejected: rounding the `double` sum (it hides the cause and needs a tolerance somebody has to choose).

## 2. Monastery of Silence: the captain (#903)

The one flag `isBusy` had two meanings. They become two:

- `hasCalled`: the captain has called its knight. Set by the call, never cleared: one knight in its life.
- quiet: a timer of ten seconds after a cry at the scarecrow. While it runs the captain does not cry out again, whichever scarecrow looks.

A captain that has called its knight may still cry out in training; a cry has no effect on the call.

> 🤖 Machine decision, 2026-12-25: one knight in the life of a captain, instead of one knight for each time it becomes quiet again. The old
> script cleared the flag of the call only by the slip of the cry. Not validated by a human.

## 3. Monastery of Silence: the Ascetic (#904)

After the 20 seconds the Ascetic stops watching, whether its 3 % came or not, so the next blow of the player it hates most makes it watch
again. It also stops at once when the watched player leaves the game, because the timer ends with that player.
Nothing else changes: the chance, the skill, and the way by the aggression range.

## 4. Secret Area: the page of the entry (#906)

After `area.enter` the script opens `32566-01.html` only for a player who is inside (`area.isInside(player)`). Who is refused gets the
message of the common entry and no page. The common entry is not changed.

## 5. Fantasy Isle: the line of the host (#913)

The table of the host gets one row: at 271 seconds he shouts line 8, "Now we're in for a real treat.". He has thanked Leyla at 264 and
announces the circus at 276; nothing else in the table moves.

> 🤖 Machine decision, 2026-12-25: line 8 at 271 seconds, five seconds before line 9, as lines 9 and 10 and every later pair of lines follow
> each other, instead of half way between lines 7 and 9. The old class gives the line no time, and the pages of the client give none.
> Not validated by a human.

## 6. Fantasy Isle: the second gesture of the staff (#914)

Each of the five of the staff makes a gesture 5.5 and 12.5 seconds after it comes, and the last one with line 23 after 19.7 seconds. The
old class wrote the second gesture and lost it, because both timers had one name; the conversion kept that.

## Open questions

None.
