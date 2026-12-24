/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.clock.GameTime;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.tasks.creature.QueuedMagicUseTask;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSkillUse;
import app.l2nx.highfive.mechanics.events.returns.TerminateReturn;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.GroundPoint;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillUseHolder;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.message.Gauge;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.GaugeShown;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.movement.Flights;
import app.l2nx.highfive.movement.view.Turned;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.skill.view.CastCancelled;
import app.l2nx.highfive.skill.view.CastLaunched;
import app.l2nx.highfive.skill.view.CastStarted;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.world.casting.PressedSkills;
import app.l2nx.highfive.world.combat.Hostility;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;

/**
 * The casts of a creature: a main one, which keeps it from acting, and one of an item skill beside it. Every cast ends in
 * {@link #end}, once.
 */
@Slf4j
public final class Casts {
    private static final ComponentKey<RunningCasts> RUNNING_CASTS = ComponentKey.of(RunningCasts.class);

    /** The flight of a skill as the client draws it, the party buffs above all. */
    private static final int FLIGHT_MILLIS = 400;
    /** Until the gesture is over, before the caster strikes. */
    private static final int LANDING_MILLIS = 333;

    private static final int FISHING = 1312;
    private static final int WOLF_COLLAR = 2046;

    private Casts() {}

    private enum Outcome {
        FINISHED,
        BROKEN_OFF,
        /** Another cast takes its place, which is all the viewers need to see. */
        REPLACED
    }

    public static boolean isCasting(Creature creature) {
        final RunningCasts running = RUNNING_CASTS.get(creature);
        return running != null && running.main != null;
    }

    public static boolean isCastingBeside(Creature creature) {
        final RunningCasts running = RUNNING_CASTS.get(creature);
        return running != null && running.beside != null;
    }

    /** The skills of both casts. */
    public static List<Skill> skillsOf(Creature creature) {
        final RunningCasts running = RUNNING_CASTS.get(creature);
        return running == null
                ? List.of()
                : Stream.of(running.main, running.beside)
                        .filter(cast -> cast != null && cast.skill != null)
                        .map(cast -> cast.skill)
                        .toList();
    }

    public static boolean areUsingUp(Creature creature, int itemTemplateId) {
        return skillsOf(creature).stream().anyMatch(skill -> skill.getItemConsumeId() == itemTemplateId);
    }

    /** Of the last main cast, over or not. */
    public static Skill lastSkillOf(Creature creature) {
        final RunningCasts running = RUNNING_CASTS.get(creature);
        return running == null ? null : running.lastMain;
    }

    public static void forgetTheLastSkill(Creature creature) {
        final RunningCasts running = RUNNING_CASTS.get(creature);
        if (running != null) {
            running.lastMain = null;
        }
    }

    /** Whether the main cast is still far enough from its end to be broken off. */
    public static boolean isBreakable(Creature creature) {
        final RunningCasts running = RUNNING_CASTS.get(creature);
        return running != null && running.main != null && running.main.breakableUntilTick > GameTime.ticks();
    }

    /** The skill finds its targets itself. {@code false} when the cast does not begin. */
    public static boolean start(Creature caster, Skill skill, boolean beside) {
        if (caster.isAttackable() && caster.isMoving()) {
            return false;
        }
        if (!caster.checkDoCastConditions(skill)) {
            if (caster.isPlayer()) {
                caster.getAI().setIntentionActive();
            }
            return false;
        }
        caster.stopEffectsOnAction();
        final List<WorldObject> targets = skill.getTargetList(caster);
        return begin(
                caster,
                skill,
                beside || skill.isSimultaneousCast(),
                CastTargets.aimOf(caster, skill, targets),
                targets);
    }

    private static boolean begin(
            Creature caster, Skill skill, boolean beside, WorldObject target, List<WorldObject> targets) {
        if ((target == null) || isRefusedByAScript(caster, skill, beside, target, targets)) {
            return refuse(caster);
        }
        if (skill.hasEffectType(EffectType.RESURRECTION)
                && (caster.isResurrectionBlocked()
                        || ((target instanceof Creature corpse) && corpse.isResurrectionBlocked()))) {
            caster.tell(MessageKey.REJECT_RESURRECTION);
            target.tell(MessageKey.REJECT_RESURRECTION);
            return refuse(caster);
        }
        final int millis = CastPrice.millisOf(caster, skill);
        if (beside && (millis > 0) && isCastingBeside(caster)) {
            caster.tell(ActionCancelled.INSTANCE);
            return false;
        }

        final Cast cast = new Cast(caster, skill, beside);
        cast.targets = Collections.unmodifiableList(targets);
        cast.millis = millis;
        takePlace(cast);
        try {
            return play(cast, target);
        } catch (RuntimeException e) {
            fail(cast, e);
            return false;
        }
    }

    private static boolean play(Cast cast, WorldObject target) {
        final Creature caster = cast.caster;
        final Skill skill = cast.skill;
        final int cooldown = CastPrice.startCooldown(caster, skill);
        turn(caster, skill, target);
        if (!CastPrice.pay(caster, skill)) {
            end(cast, Outcome.BROKEN_OFF);
            return false;
        }
        show(cast, target, cooldown);
        if (skill.hasEffects(EffectScope.START) && (skill.receiverAt(caster, target) instanceof Creature receiver)) {
            skill.applyEffectScope(EffectScope.START, new BuffInfo(caster, receiver, skill), true, false);
        }
        if (cast.ended) {
            return true;
        }
        if (cast.millis == 0) {
            launch(cast);
            return true;
        }
        if (!cast.beside && (caster instanceof Player player)) {
            player.tell(GaugeShown.full(player, Gauge.CAST, cast.millis));
        }
        if (skill.isChanneling() && (skill.getChannelingSkillId() > 0)) {
            cast.channelled = true;
            caster.getSkillChannelizer().startChanneling(skill);
        }
        step(cast, Math.max(0, cast.millis - FLIGHT_MILLIS), () -> launch(cast));
        return true;
    }

    private static boolean isRefusedByAScript(
            Creature caster, Skill skill, boolean beside, WorldObject target, List<WorldObject> targets) {
        if (!EventDispatcher.getInstance().hasListener(EventType.ON_CREATURE_SKILL_USE, caster)) {
            return false;
        }
        final TerminateReturn answer = EventDispatcher.getInstance()
                .notifyEvent(
                        OnCreatureSkillUse.builder()
                                .caster(caster)
                                .skill(skill)
                                .simultaneously(beside)
                                .target(target)
                                .targets(targets)
                                .build(),
                        caster,
                        TerminateReturn.class);
        return (answer != null) && answer.terminate();
    }

    /** Always {@code false}: the cast does not begin, and a player stops wanting it. */
    private static boolean refuse(Creature caster) {
        if (caster.isPlayer()) {
            caster.tell(ActionCancelled.INSTANCE);
            caster.getAI().setIntentionActive();
        }
        return false;
    }

    private static void takePlace(Cast cast) {
        final RunningCasts running = attached(cast.caster);
        cast.running = running;
        if (cast.beside) {
            if (running.beside == null) {
                running.beside = cast;
            }
            return;
        }
        if (running.main != null) {
            end(running.main, Outcome.REPLACED);
        }
        running.main = cast;
        running.lastMain = cast.skill;
        cast.breakableUntilTick = GameTime.ticks() + (cast.millis / GameTime.MILLIS_IN_TICK) - 2;
    }

    private static RunningCasts attached(Creature creature) {
        RunningCasts running = RUNNING_CASTS.get(creature);
        if (running == null) {
            running = new RunningCasts();
            RUNNING_CASTS.attach(creature, running);
        }
        return running;
    }

    private static void turn(Creature caster, Skill skill, WorldObject target) {
        if (target != caster) {
            caster.setHeading(LocationUtil.calculateHeadingFrom(caster, target));
        } else if ((skill.getTargetType() == TargetType.GROUND) && (caster instanceof Player player)) {
            caster.setHeading(LocationUtil.calculateHeadingFrom(caster, PressedSkills.point(player)));
        } else {
            return;
        }
        Replication.emit(caster, Turned.of(caster));
    }

    private static void show(Cast cast, WorldObject target, int cooldown) {
        final Creature caster = cast.caster;
        final Skill skill = cast.skill;
        if (skill.getFlyType() != null) {
            Flights.show(caster, target, skill.getFlyType());
            caster.setXYZ(target.getX(), target.getY(), target.getZ());
        }
        if (!skill.isToggle()) {
            cast.shown = true;
            if (skill.hasNegativeEffect()) {
                cast.targets.forEach(attacked -> Replication.attacked(caster, attacked));
            }
            Replication.emit(
                    caster,
                    CastStarted.of(caster, target, skill, cast.millis, cooldown, GroundPoint.of(caster, skill)),
                    cast.targets);
            Replication.emit(
                    caster,
                    CastLaunched.of(caster, skill.getDisplayId(), skill.getDisplayLevel(), cast.targets),
                    cast.targets);
        }
        if (caster.isPlayer() && !skill.isAbnormalInstant() && (skill.getId() != FISHING)) {
            caster.tell(
                    skill.getId() == WOLF_COLLAR
                            ? MessageShown.of(MessageKey.SUMMONING_YOUR_PET)
                            : MessageShown.builder(MessageKey.USE_S1)
                                    .skill(skill.getId(), skill.getLevel())
                                    .build());
        }
    }

    /** The skill leaves the hand: who has escaped by now is not hit. */
    private static void launch(Cast cast) {
        final Creature caster = cast.caster;
        if (cast.ended) {
            return;
        }
        if (!caster.isSpawned() || cast.hasLostItsTargets() || !CastTargets.keepTargetsInReach(cast)) {
            end(cast, Outcome.BROKEN_OFF);
            return;
        }
        if (caster.isAlikeDead() && !cast.skill.isStatic()) {
            end(cast, Outcome.BROKEN_OFF);
            if (!cast.beside) {
                caster.getAI().notifyActionCancel();
            }
            return;
        }
        if (cast.millis == 0) {
            hit(cast);
        } else {
            step(cast, FLIGHT_MILLIS, () -> hit(cast));
        }
    }

    private static void hit(Cast cast) {
        final Creature caster = cast.caster;
        final Skill skill = cast.skill;
        if (cast.ended) {
            return;
        }
        if (!caster.isSpawned() || cast.hasLostItsTargets()) {
            end(cast, Outcome.BROKEN_OFF);
            return;
        }
        if (!GroundPoint.isInReach(caster, skill)) {
            caster.tell(MessageKey.CANNOT_SEE_TARGET);
            end(cast, Outcome.BROKEN_OFF);
            return;
        }
        CastTargets.shareHate(cast);
        caster.rechargeShots(skill.useSoulShot(), skill.useSpiritShot());
        if (!CastPrice.payForTheHit(caster, skill)) {
            end(cast, Outcome.BROKEN_OFF);
            return;
        }
        cast.worked = true;
        // The hit drops raid bosses from the targets it gets.
        final List<WorldObject> targets = new ArrayList<>(cast.targets);
        Hits.hit(caster, skill, targets);
        cast.targets = Collections.unmodifiableList(targets);
        if (cast.millis == 0) {
            end(cast, Outcome.FINISHED);
        } else if (!cast.ended) {
            step(cast, 0, () -> end(cast, Outcome.FINISHED));
        }
    }

    /**
     * The creature counts as casting until the action begins: a skill that waits for the end of a swing. One that casts
     * already goes on with that, and the action never begins.
     */
    public static void waitFor(Creature creature, Skill skill, long millis, Runnable action) {
        if (isCasting(creature)) {
            return;
        }
        occupy(new Cast(creature, skill, false), millis, action);
    }

    /**
     * A gesture without a skill, shown by the caller. Damage and all that breaks a cast break it off; no skill can be used
     * until it ends, however it ends.
     */
    public static void hold(Creature creature, int millis, Runnable action) {
        final Cast cast = new Cast(creature, null, false);
        cast.millis = millis;
        cast.shown = true;
        cast.held = true;
        occupy(cast, millis, action);
        Cooldowns.turnSkillsOff(creature);
    }

    private static void occupy(Cast cast, long millis, Runnable action) {
        takePlace(cast);
        cast.timer = after(millis, () -> {
            end(cast, Outcome.REPLACED);
            action.run();
        });
    }

    /** Both casts, whatever stands in the way. */
    public static void breakOff(Creature creature) {
        final RunningCasts running = RUNNING_CASTS.get(creature);
        if (running == null) {
            return;
        }
        if (running.beside != null) {
            end(running.beside, Outcome.BROKEN_OFF);
        }
        if (running.main != null) {
            end(running.main, Outcome.BROKEN_OFF);
        }
    }

    /** Damage breaks only magic, and only some time before its end. */
    public static void breakByDamage(Creature creature) {
        if (!isBreakable(creature)) {
            return;
        }
        final Skill skill = RUNNING_CASTS.require(creature).main.skill;
        if ((skill != null) && !skill.isMagic() && !skill.isStatic()) {
            return;
        }
        breakOff(creature);
        if (creature.isPlayer()) {
            creature.tell(MessageKey.YOUR_CASTING_HAS_BEEN_INTERRUPTED);
        }
    }

    /** The creature has lost the skill. A cast that has worked already comes to its end. */
    public static void breakOff(Creature creature, int skillId) {
        final RunningCasts running = RUNNING_CASTS.get(creature);
        if (running == null) {
            return;
        }
        for (Cast cast :
                Stream.of(running.main, running.beside).filter(Objects::nonNull).toList()) {
            if ((cast.skill != null) && (cast.skill.getId() == skillId) && !cast.worked) {
                end(cast, Outcome.BROKEN_OFF);
            }
        }
    }

    /** The one end of a cast. */
    private static void end(Cast cast, Outcome outcome) {
        if (cast.ended) {
            return;
        }
        cast.ended = true;
        if (cast.skill != null && (cast.skill.getId() == 247 || cast.skill.getId() == 844)) {
            org.slf4j.LoggerFactory.getLogger(Casts.class)
                    .warn(
                            "PROBE {} of {}: {}, worked {}, spawned {}",
                            cast.skill.getId(),
                            cast.caster,
                            outcome,
                            cast.worked,
                            cast.caster.isSpawned(),
                            new RuntimeException("PROBE"));
        }
        if (cast.timer != null) {
            cast.timer.cancel(false);
        }
        final Creature caster = cast.caster;
        final RunningCasts running = cast.running;
        if (running.main == cast) {
            running.main = null;
        } else if (running.beside == cast) {
            running.beside = null;
        }
        if (cast.channelled && caster.isChanneling()) {
            caster.getSkillChannelizer().stopChanneling();
        }
        if (cast.held) {
            Cooldowns.turnSkillsOn(caster);
        }
        if (outcome == Outcome.REPLACED) {
            if (cast.worked) {
                WorldPartition.loop().execute(() -> goOn(cast));
            }
            return;
        }
        if (outcome == Outcome.BROKEN_OFF) {
            // The event names no skill: the client would end the gesture of the main cast that goes on.
            if (cast.shown && (running.main == null)) {
                Replication.emit(caster, new CastCancelled(caster.getObjectId()));
            }
            caster.tell(ActionCancelled.INSTANCE);
        } else if (!cast.beside && (cast.millis > 0) && cast.worked) {
            caster.rechargeShots(cast.skill.useSoulShot(), cast.skill.useSpiritShot());
        }
        if (caster instanceof Player player) {
            player.getInventory().wearOutSpentItems();
        }
        if (cast.beside) {
            return;
        }
        if ((outcome == Outcome.FINISHED) && (cast.millis > 0)) {
            goOn(cast);
        } else {
            // Here the mind that has begun or broken off the cast may still be thinking.
            WorldPartition.loop().execute(() -> goOn(cast));
        }
    }

    /** What the caster does next. A skill that has worked is finished, whatever became of its gesture. */
    private static void goOn(Cast cast) {
        final Creature caster = cast.caster;
        if (!cast.worked) {
            // Its mind walks on by its own time, a stunned monster looks for no new target.
            if (caster.isPlayer() && !caster.isDead() && isTheLatest(cast)) {
                caster.getAI().notifyActionFinishCasting();
            }
            return;
        }
        final WorldObject target = cast.targets.isEmpty() ? null : cast.targets.getFirst();
        if (!caster.isDead() && isTheLatest(cast) && strikesNext(caster, cast.skill, target)) {
            if (caster.getAI().getNextIntention() == Intention.MOVE_TO) {
                if (caster.isPlayer()) {
                    after(LANDING_MILLIS, () -> finish(cast, target));
                    return;
                }
            } else if (!(caster instanceof Player player)) {
                caster.getAI().setIntentionAttack(target);
            } else if ((cast.press == null) || !cast.press.isShiftPressed()) {
                after(LANDING_MILLIS, () -> {
                    if (!player.isDisabled()
                            && !player.isAttackingNow()
                            && !player.isRangeAttackingNow()
                            && !player.isCastingNow()) {
                        player.getAI().setIntentionAttack(target);
                    }
                });
            }
        }
        finish(cast, target);
    }

    private static boolean strikesNext(Creature caster, Skill skill, WorldObject target) {
        return skill.nextActionIsAttack()
                && (target != null)
                && (target != caster)
                && (caster.getTarget() == target)
                && Hostility.mayAttack(target)
                && !((caster instanceof Player player) && player.isAutoPlaying());
    }

    private static void finish(Cast cast, WorldObject target) {
        final Creature caster = cast.caster;
        final Skill skill = cast.skill;
        final boolean goesOn = !caster.isDead() && isTheLatest(cast);
        if (goesOn) {
            if (skill.hasNegativeEffect() && (skill.getTargetType() != TargetType.UNLOCKABLE)) {
                caster.getAI().clientStartAutoAttack();
            }
            caster.getAI().notifyActionFinishCasting();
        }
        caster.tellScriptsOfTheSkill(skill, target);
        if (goesOn && (caster instanceof Player player) && (PressedSkills.current(player) == cast.press)) {
            PressedSkills.forgetCurrent(player);
            if (PressedSkills.next(player) != null) {
                // By a timer, for in a fight hundreds of casts end together and only timers have a budget.
                after(0, () -> beginNext(player));
            }
        }
    }

    /** It waits until now, so whatever drops it meanwhile, a newer press above all, has dropped it. */
    private static void beginNext(Player player) {
        final SkillUseHolder queued = PressedSkills.next(player);
        if ((queued == null) || player.isCastingNow()) {
            return;
        }
        PressedSkills.forgetNext(player);
        // It may have left the game or be on its way through a teleport.
        if (player.isSpawned()) {
            new QueuedMagicUseTask(player, queued).run();
        }
    }

    /** Neither has a new cast begun since, nor does the player walk or wait to begin one. */
    private static boolean isTheLatest(Cast cast) {
        return (cast.running.main == null) && !((cast.caster.getAI() instanceof PlayerAI mind) && mind.isAboutToCast());
    }

    private static void step(Cast cast, long millis, Runnable step) {
        cast.timer = after(millis, () -> {
            try {
                step.run();
            } catch (RuntimeException e) {
                fail(cast, e);
            }
        });
    }

    /** Without its end the creature would cast for ever. */
    private static void fail(Cast cast, RuntimeException e) {
        log.error("The cast of {} by {} failed.", cast.skill, cast.caster, e);
        end(cast, Outcome.BROKEN_OFF);
    }

    private static ScheduledFuture<?> after(long millis, Runnable step) {
        return WorldPartition.loop().schedule(step, millis, TimeUnit.MILLISECONDS);
    }
}
