# A static object is no creature

## Why

- A sign, a throne and the flag pole of a fort are things at a place. As creatures they have HP, stats, effects, a fight and movement, and eleven methods that switch these off again.
- Code that walks over the creatures nearby finds 248 of them and has to leave them out by hand.

## What Changes

- `StaticObject` stands on `WorldObject`, as `Fence` does.
- What a cast is aimed at is a `WorldObject`. One skill of the datapack needs it: the flag display that takes a fort.
- The effects of that skill go to the caster, for they are about the fort and a pole can have none.

## Impact

- **Specs:** `game/combat/cast`, what a skill can be aimed at.
- **Code:** the casts, the target types and the click on a thing without HP. No table, packet or setting.
- **Players:** a skill used while a sign is the target is refused with "invalid target"; until now some of them hit the sign.

## Out of scope

- Doors and vehicles: they get changes of their own.
