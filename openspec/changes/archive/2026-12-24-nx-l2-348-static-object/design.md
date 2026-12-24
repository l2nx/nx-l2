## Decisions

- **The pole stays in the list of targets.** The caster must still be near it and see it when the three minutes are over, and that is asked of the targets. Rejected: the caster as the target, which would make the distance always right.
- **Who gets the effects is decided in one place,** `Skill.receiverAt`, and only for the target type `FLAGPOLE`. Rejected: "the caster, whenever the target is no creature", which would turn a mistake in another skill into an effect on the caster.
- **The target types keep a creature as their parameter.** `FlagPole` asks the caster for its target. 34 others never see a thing that is no creature: a player's cast at one is refused before.
- **No common parent for things that are no creatures.** They share nothing but a place.

## Open questions

None.
