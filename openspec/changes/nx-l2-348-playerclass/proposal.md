# The classes of a character are state of their own

## Why

- Shortcuts, recipes and hennas ask which class is in play, and a change of the class calls all of them. With the state in `subclass` that is a cycle, so `Player` still hands twelve questions on.

## What Changes

- `playerclass` holds the classes of a character: the base class, the subclasses and the one in play. Everybody reads them there.
- `subclass` keeps the actions: adding, changing and replacing a subclass, and the class transfer.
- `SubClassHolder` is `Subclass`, the word of the glossary. The scripts name a class once: a transfer changes the base class by itself.

## Impact

- **Code:** the slices `playerclass` and `subclass`, the callers in the server and in the scripts.
- **Players, data:** none.
