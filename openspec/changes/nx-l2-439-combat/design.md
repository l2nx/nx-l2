# Design: combat

Read on dfb70a9af. `[M]` counted by a script over the code, `[C]` calculated from that, `[G]` a guess.

## Who owns what

| Slice, component | State | Rules that move in | From `Creature` `[M]` | From `Player` `[M]` |
| --- | --- | --- | --- | --- |
| `combat`, `Attacks` | end of the swing and of the bow's reload, who has attacked it, attack stance | swing, landing of a blow, stance, charging of shots | 4 fields, 31 methods, 839 lines | 1, 15, 193 |
| `combat`, `RestartPoints`, `Resurrections`, `LostExp`, `DeathPenalty`, `FakeDeaths` | restart points offered, resurrection offered, exp before death, death penalty, fake death | restart point, resurrection, exp loss | 2, up to 12, 203 | 9, 28, 585, with `Death` |
| `death`, `Death` | | what the death of a player costs and ends, in its order | | |
| `skill`, `Casts` | the main cast, the side cast, trigger skills, channelling, the queued skill | conditions, start, launch, hit, end | 10, 35, 1,230 | 4, 14, 511 |
| `skill`, `Cooldowns` | cooldowns of skills and items, "all skills off" | | 5, 20, 130 | with `Casts` |

`Creature` falls from 61 to about 40 fields, 362 to about 270 methods, 5,384 to about 3,000 lines; `Player` loses about 14 fields and 55 methods `[C]`. The limits in `EntityFacadeSizeTest` go down with each delivery.
No class over 600 lines.

## Decisions

1. **A component is attached at the first swing, cast or death,** so a monster nobody fights holds none of it.
2. **A cast is one object:** skill, targets, ground point, timer, phase, until when it can be interrupted. It replaces eight fields, `MagicUseTask` and the doubled fields of the two casts.
3. **A cast ends in one method,** with an outcome: finished, cancelled (by the caster) or interrupted (stun, sleep, death, the target is lost). The AI, the queued skill and the mind of an NPC learn of it there and
   nowhere else, as the next task of the loop, never from inside `start`: an instant skill ends before `start` returns, and who is still thinking would miss it. The side cast is marked, since it wakes no mind.
4. **`Casts.start` answers why not,** `null` when it has begun, like `ItemTransfers`. `Attacks.start` does not yet: no mind asks, a blow that cannot begin is simply wanted again. Today a refused cast is silent and a monster loses its turn. The reasons are divided by what a mind does next: another
   skill (`NOT_READY`, `NO_MP`, `MUTED`, `OTHER`), no skill now (`DISABLED`, `BUSY`), come closer (`TOO_FAR`, `CANNOT_SEE`), another target (`BAD_TARGET`). `FINISHED` comes when the caster can act again, after the cool time, as
   today. By then it may have died or begun another cast, so whoever listens asks first.
    As built, `Attacks.start` answers nothing and `Casts.start` whether it has begun: nobody chooses by the reason yet. The reasons come with the first mind that does.
5. **`CreatureDied` is published right after the creature is marked dead,** no longer after the last step, and `skill` ends the cast on it. So the cast is over before items drop and effects are taken, and a creature whose AI
   was detached is covered too. Its three listeners of today (fishing, Kratei's Cube, Underground Coliseum) take nothing from the later steps. An exception of a listener cuts off neither the others nor the steps that now come after it: `DomainEventMulticaster` holds it already. Rejected: through the AI, which may be detached; a second event for the
   beginning of a death, as nobody needs the end.
6. **`skill` may use `combat`, not the other way.** Rejected: one slice, which would have about 15 classes at its root.
   **The death of a player is a slice of its own, `death`, that nobody but `Player` asks.** Its price depends on the blessing of Nevit (`vitality`) and drops items (`loot`), and both reach `combat` through `character` and `skill`: in `combat`
   it would close a circle. What others ask about a death, the lost experience, the penalty and fake death, stays in `combat`. Rejected: listeners of `CreatureDied`, as the steps depend on each other's order: what falls and the penalty are
   reckoned from the karma the player had, so the karma goes last. `HighFiveApplicationTest.Deaths` holds the order.
7. **`isDead`, `doDie`, `doCast` stay on `Creature` for now.** `isDead` is asked in 432 places `[M]`, by every monster that thinks; the other two wait for the script API. The steps of a death by type stay
   overrides of `die` (20 `[M]`): they are what a door, a pet or a boss is.
8. **A picture is not a cast.** Potions, soulshots and scenes send the packet of a cast without one. They are `SkillAnimationPlayed` with a row of its own in `CrowdEvent.Kind`; both events are written as the same packet.
   Rejected: one event for both, since the rule for far viewers will change for the pictures alone.
9. **The server decides where a dead character may go.** It keeps what it offered in `DeathShown` and acts on a restart point only when it was offered and is still allowed. The client's list decides nothing.
10. **A question is a value held by the player, with what happens on "yes".** One of each asker may be open, so a summon cannot push away a resurrection. Each has a number of its own, which the client sends back: a "yes" in a window that a newer question has replaced does nothing. It replaces four `PlayerAction` flags, two request
    holders and three fields of the resurrection.
11. **An item skill does not wait.** Retail behaviour is not known. Rejected: refuse every second one, then no potion during a Devotee Scroll (4 s); keep the queue and cancel it, then the item is lost.
12. **A cooldown and a skill held back are two things.** A cooldown is shown to the client and saved. A skill is held back when its time is too short to show, when a blow set it off, or by a rule (the skills of a clan
    without reputation, a boss in prison). `Cooldowns.end` takes away both, for a monster too: one word, one meaning. A change of class ends both before the skills of the new class come, so what these are held back by
    stays. Neither is seen by a player today: the skills of a clan are all passive, the skills of the bosses that use `end` have no cooldown. An item is known by its id, since its handle passes to another one minutes
    after it is used up.
13. **What the end of a cast tells, and when.** At once: the cast is off the creature, its timer cancelled, the viewers told. The mind learns of it in the same step when a timer has ended the cast, for nobody is thinking then,
    and as the next task of the loop when the cast ended inside its own start or was broken off. A monster whose cast is broken off is not told: it thinks by its own time, so a stunned one looks for no new target. A
    skill that has hit counts as finished even when it broke its own gesture off, like a teleport: its scripts and the queued skill go on. One intention to cast begins one cast, or the end of a swing between the two would repeat it. The mind is not told when the next cast has
    begun or is about to; a press that was refused does not count. An error in a step of a cast ends it, or the creature would cast for ever. A held gesture (an escape) turns the skills off and gives them back at its end,
    whatever ends it; a cast gives back nothing, so who has lost a duel stays frozen.
14. **A skill that waits for the end of a swing is a cast already,** without a gesture: a second press is queued, and what breaks a cast breaks it too. Until now it could not be broken off and began after a stun.

## Events and commands

| Event | Fields | Goes to | Kind |
| --- | --- | --- | --- |
| `AttackStarted` | attacker, both places, shot grade or null, blows (target, damage, missed, critical, blocked) | viewers | HIT |
| `AttackStanceChanged` | creature, on or off | viewers | COMBAT_STANCE |
| `DeathShown` | creature, can be swept, set of restart points | viewers | LIFE |
| `Revived` | creature | viewers | LIFE |
| `QuestionAsked` | message, number, time | the player | - |
| `CastStarted` | caster, target, both places, skill, level, cast time, cooldown, ground point or null | viewers, targets | CAST |
| `CastLaunched` | caster, skill, level, targets | viewers, targets | CAST |
| `CastCancelled` | caster | viewers | END |
| `SkillAnimationPlayed` | creature, target, both places, skill, level, time | viewers | ANIMATION, new, far viewers as CAST |
| `GaugeShown` | player, cast, reload, breath or mount, whole and remaining time | the player | - |
| `CooldownsShown` | skill, level, whole and remaining time | the player | - |
| `AbnormalsShown` | icons: skill, level, remaining time | the player | - |
| `HealingPotionShown` | icon, or none | the player | - |
| `ParticipantAbnormalsShown` | creature, icons | those who watch the Olympiad game | - |
| `PartyMemberAbnormalsShown` | creature, icons without toggles | the party; the owner of a summon sees its toggles too | - |

Times are durations. The blows of an `AttackStarted` are never empty. Fields nobody in the game uses yet (attack without moving, the button of the action bar, the group of a cooldown) are not carried. A skill that a blow sets off is a `SkillAnimationPlayed` and a `CastLaunched`.

Commands: `AttackTarget`, `ReturnToRestartPoint`, `AnswerQuestion`, `UseSkill` (with a ground point or without), `DispelAbnormal`.

## The way to a crowd

- One event, one frame per protocol for all viewers: `Replication.emit(creature, event)`. An event holds handles and places, no creature.
- **New: `emit(creature, event, targets)`.** Targets who are far get the same frame, only when the rule of the kind is `NEVER`: with `AT_ONCE` they are among the viewers already. A target and its summon are one client and
  get it once. To be a target does not make a viewer see the caster whole; only an attack does (`attacked`). `toFarTargets` goes with its last call.
- `AbnormalsShown` is made in the replication phase, where the packet is made today, so ten buffs are one event. `skill/AbnormalIcons` says who sees them; `EffectList` only gives the icons.
- **`DispelAbnormal` names a creature and an icon, and nothing else is taken from the client:** whether the effect may go is asked of the one that is there. Of two with the same icon the first that may go is taken. A debuff, a transformation, what stays after death and a
  dance (`DanceCancelBuff`) are refused without a word; for one that is gone the icons are shown again at the end of the pass.
- **`sendStatus` stays right before `DeathShown` and `Revived`,** or the HP on the screen lags behind the death.

- **A skill at more than 20 is `CrowdHit`,** a piece of `MassWork` for each target. Those of the dragons have no limit; the songs of Pa'agrio, with 50 and more, come there too. The shots are those of the hit. All its targets are noted before the first turn, and whoever another is killing just then is left to that one.
  **The stats are those of the caster at the turn of each target,** so after a caster that died and lost its buffs the last targets take less than the first. That is meant, not a bug. Rejected: a copy of all its stats, for a fraction of a second.
  **No limit on how much of it waits:** all 2,500 of a siege in the hall of the throne put some 700 in reach of Aura Flash (radius 200, every 4 s); by the measured price of a hit the queue would grow only from 390 mages who cast it
  without a pause, or 157 while timers are late. All over a castle it reaches 3 to 10 and needs no turns. A gauge and a warning watch it.

## Proof

- **Before any change:** `measureFights`, what a blow and a cast cost on the booted server; recorded fights on the booted server with a fixed seed. What the attacker, the target and a stranger get, in order, is a golden file.
- **Speed:** a hit and a cast may each cost at most 10 % more after **all four** deliveries together than on dfb70a9af.
- **The crowd:** `load-battle` at 1,500, dfb70a9af against the hit and against the casts, both in one night. The traffic of the same battle differs by up to 15 % between runs, so the cost per event and the load of the loop count.
- **A delivery is taken back by reverting its commits,** from the last one on. No switch, no data.

## Risks

- **The order of stance, flag, hate, shots and packet** is written down nowhere. The recorded fights hold it; what no fight covers can still change.
- **A lookup of a component is a walk over the few components of an object,** a field is not. If a hit gets too slow, the swing keeps its component in hand.
- **The layouts of 557** come from a library and a reference server; no real client has shown them yet.

## Open questions

None.
