# Design

## Decisions

- **One state in one place: `AggregateWriter` knows whether the database answers.** The first save that fails for want of a connection sets it, one line in the log. Whatever is in the queue then ends without asking for a connection, as it does already when the server stops (`close()`).
  - Only a failure of the connection counts (SQLState class 08 and 57P, no connection from the pool). A refused value says that the database is there.
  - While it is set, `WriteBehind` takes no diff and starts no save: the window of an aggregate passes, a linked group and a last save ask again after their pause, a value transaction is refused. A save that was not tried needs no comparison with the stored rows.
  - One `SELECT 1` every 5 s on a timer of the loop asks for the database and takes the state back. Rejected: a save as the question, since whoever has something to save may be gone; a circuit breaker library, a second mechanism beside the retries there are.
  - After the return every aggregate is saved at the end of its own window, so 1,000 diffs do not fall into one pass.
- **The limit runs from the last answer, not from the choice.** After a restart thousands enter almost at once: counted from the choice, a healthy database would throw out all who stand further back than 10 s of work, and they would come again and make the queue longer. So the threads of the lobby note when the database last answered one of them, and who waits is disconnected only after 10 s without any answer.
  - The wait for the exit of the same character is no queue: it has 10 s of its own, from the choice.
- **The limit closes the connection.** Every way of the lobby (`selectOnce`, `built`, `created`) already treats a client that has gone: a load that comes late is thrown away before a `Player` is built, `loadEnded` lets the next entry in, and a character whose insert comes late gets its first items as if its owner had left. Rejected: a session that is freed and goes on: a late answer would meet a second choice of the same client, and each way would need a mark of its own.
  - `LobbyQueries` keeps who waits and looks at them once a second. The places that release a session stay as they are: whoever has it back is forgotten. After a fight
    of the character's last session, which may take 15 s, the time runs from its end.
- **An entry is refused at once only when the database has not answered a question either.** Often a single connection was lost and the question is answered within milliseconds; who comes in those would be sent
  away for nothing (seen in the crash test).
- **While the database is known to be away the client stays in the lobby** and gets a page, since nothing has begun: it can try again without a new login, which would need the database too.
- **Who comes back never gets stored rows before the save of the exit.** The wait stays; it only has an end now.
- **Four threads of their own for the lobby** (`EntryQueries`) and four more connections, since a thread that has work never waits for a connection
  ([spec 006 §1](../../../docs/specs/006-database.md)). A character with 300 items, 600 skills and 240 shortcuts takes 25 queries and 6.5 ms, without the tables of the slices [M]. On 4 cores,
  the database on the same machine:

  | Threads | 1 | 2 | 3 | 4 | 6 | 8 | 12 |
  | --- | --- | --- | --- | --- | --- | --- | --- |
  | loads a second [M] | 147 | 237 | 269 | 273 | 308 | 327 | 341 |
  | 10,000 characters, s [C] | 68 | 42 | 37 | 37 | 33 | 31 | 29 |

  More than four hardly read faster. Whether the reading is then what an entry waits for, or the one thread of the world that builds the characters, is not measured.
  Rejected: an order in the queue of Boot's executor, which would need another queue and tasks that can be compared.

## Not cured

- A silent database is not noticed at once. The pool tries a connection that has rested before it hands it out, and gives up after 5 s: in the test the server knew within 9 s [M]. If every
  connection were in the middle of a statement, only the first read that gives up would tell, after 60 s (`socketTimeout`). Until then the limit of 10 s is what an entry meets.
- After the return a change is stored within a question (5 s) and a save window (30 s): 8.8 s in the test with windows of 5 s [M], 1.3 s before this change.
- An insert of a character whose commit went through but whose answer was lost is told as a failure; the character then stands in the list without its first items ([#843](https://github.com/l2nx/nx-l2/issues/843)).
- The second password and the deletion of a character keep the way they have: each ends with a failure of its own, after 5 s without a connection and 60 s without an answer.

## Open questions
