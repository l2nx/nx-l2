# The game while the database is away

## Why

- While the database does not answer, whoever enters the game or creates a character waits without end ([#841](https://github.com/l2nx/nx-l2/issues/841)).
- The entry stands in one queue with the saves of everybody, and each of those waits up to 30 s for a connection or 60 s for an answer. With 1,000 players that is up to 50 minutes [C].
- Who has left and comes back waits for the save of the exit, which is tried until the database answers.

## What Changes

- When the lobby has had no answer from the database for 10 s, who waits there is disconnected. As long as answers come, a queue is no reason to throw anybody out.
- Who comes back before the exit is stored waits 10 s for that save.
- The server knows whether the database answers. While it does not, an entry and a creation are refused at once, no save is tried, and one question every 5 s asks whether it is back.
- The questions of the lobby have threads of their own, so a slow database does not put an entry behind the saves.
- A piece of work waits 5 s for a connection instead of 30.

## Impact

- **Code:** `AggregateWriter` and `WriteBehind` of the engine; the handlers of the lobby; the settings of the pool, 14 connections instead of 10.
- **Players:** a page, a refused creation or a closed connection instead of a loading screen without end.
- **Operators:** one line in the log when the database goes away and one when it is back, instead of one for each save.

## Out of scope

- What to do when the game goes on without saves for a long time: a question to the owner. Until then nothing ends it, and a crash loses all since the last commit.
- The login server: it waits for its own database within its own limits.
