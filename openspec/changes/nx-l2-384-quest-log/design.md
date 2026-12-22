# Design

- **The event carries the step and the mask of the steps done,** and each protocol writes the one its client wants. A mask is a negative number, and the High Five
  packet sends only positive ones, so that client gets the step (#493): a fix is visible to players and goes on its own.
- **`QuestMarked` carries the step too.** Only the 557 packet has a place for it.
- **The log is told twice when a quest is abandoned,** by the exit and as the answer, as today. One is enough, but the bytes stay in this change.
- **The tutorial mark is an event of `quest`,** not of `html`: it is a mark on the screen that quests and the class master show, and no page. The window of the tutorial stays in
  `html`.
- **557 is not confirmed.** No recording has these frames; the layouts come from servers of protocols near 557, are in `QuestPacketsTest` and are looked at with the first real client. The numbers of the quests are those of High
  Five, which the data patch of the client names.
