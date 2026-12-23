/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import app.l2nx.load.app.seed.model.CharacterKit;
import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.Attack;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.LeaveWorld;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.ResurrectInPlace;
import app.l2nx.load.bot.intent.UseItem;
import app.l2nx.load.bot.intent.UseSkill;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.observation.ObjectSeen;
import app.l2nx.load.scenario.LoadBehaviour;
import app.l2nx.load.scenario.model.ActionSchedule;
import java.time.Duration;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

/** Fights inside a ring and keeps moving in it, at the {@link BattleRates} of its scenario; one action a slot. */
final class BattleBehaviour implements LoadBehaviour {
    static final Duration SLOT = Duration.ofMillis(500);
    static final Duration JITTER = Duration.ofMillis(125);

    static final int WALK_MIN = 150;
    static final int WALK_MAX = 400;

    /** Seed of Fire, the dearest skill of the kits, takes 250. */
    static final int LOW_MP = 300;

    /** 100 MP every 2 s keep up with the skills; the potion's own reuse is 500 ms. */
    private static final int MANA_SLOTS = 4;

    /** The server lets nobody leave within 15 s of a fight. */
    static final int LEAVE_WAIT = 36;

    private static final int AREA_EVERY = 5;
    private static final int NO_TARGET = 0;
    private static final long NOT_DEAD = -1;
    private static final ActionSchedule SCHEDULE =
            ActionSchedule.builder().interval(SLOT).jitter(JITTER).build();

    private final Position center;
    private final int radius;
    private final CharacterKit kit;
    private final Predicate<ObjectSeen> enemy;
    private final Periodic walk;
    private final Periodic retarget;
    private final Periodic skill;
    private final Periodic selfBuff;
    private final Periodic slow;
    private final Periodic haste;
    private final Periodic boots;
    private final Periodic mana = new Periodic(MANA_SLOTS);
    private final Periodic leave;
    private final boolean area;
    private long slot;
    private int skills;
    private int target = NO_TARGET;
    private long failedAttacks;
    private long diedAt = NOT_DEAD;
    private boolean leaveDue;
    private boolean leaving;
    private boolean reviving;
    private long failedRevivals;

    BattleBehaviour(Position center, int radius, CharacterKit kit, BattleRates rates, Predicate<ObjectSeen> enemy) {
        this.center = center;
        this.radius = radius;
        this.kit = kit;
        this.enemy = enemy;
        walk = new Periodic(rates.walk());
        retarget = new Periodic(rates.retarget());
        skill = new Periodic(rates.skill());
        selfBuff = new Periodic(rates.selfBuff());
        // Only every second load bot has the skill, so it casts twice as often.
        slow = new Periodic(
                kit.slowSkillId() == null || rates.slow() == BattleRates.NEVER ? BattleRates.NEVER : rates.slow() / 2);
        haste = new Periodic(rates.haste());
        boots = new Periodic(rates.boots());
        leave = new Periodic(rates.leave());
        area = rates.area() && kit.areaSkillId() != null;
    }

    @Override
    public Optional<ActionSchedule> schedule() {
        return Optional.of(SCHEDULE);
    }

    @Override
    public Intent next(LoadBotView bot, RandomGenerator random) {
        slot++;
        leaveDue |= leave.due(random);
        if (bot.dead()) {
            return whileDead(bot, random);
        }
        diedAt = NOT_DEAD;
        reviving = false;
        // The server refuses whatever comes during a cast, so what is due waits for its end.
        if (bot.casting()) {
            return null;
        }
        // The rarest first, or the frequent ones would never let them have a slot.
        if (boots.due(random)) {
            return new UseItem(CharacterKit.LEATHER_BOOTS);
        }
        if (haste.due(random)) {
            return new UseItem(CharacterKit.HASTE_POTION);
        }
        if (bot.mp() < LOW_MP && mana.due(random)) {
            return new UseItem(CharacterKit.MANA_POTION);
        }
        if (selfBuff.due(random)) {
            return new UseSkill(kit.selfBuffSkillId());
        }
        return fight(bot, random);
    }

    private Intent whileDead(LoadBotView bot, RandomGenerator random) {
        target = NO_TARGET;
        if (diedAt == NOT_DEAD) {
            diedAt = slot;
            leaving = leaveDue;
            leaveDue = false;
        }
        if (bot.waiting(IntentKind.LEAVE_WORLD)) {
            return null;
        }
        if (leaving) {
            if (slot < diedAt + LEAVE_WAIT) {
                return null;
            }
            leaving = false;
            return new LeaveWorld();
        }
        final long failed = bot.failedIntents(IntentKind.RESURRECT_IN_PLACE);
        if (reviving && failed == failedRevivals) {
            return null;
        }
        reviving = true;
        failedRevivals = failed;
        return new ResurrectInPlace();
    }

    private Intent fight(LoadBotView bot, RandomGenerator random) {
        final long failed = bot.failedIntents(IntentKind.ATTACK);
        final int last = target;
        if (failed != failedAttacks || !alive(bot, target) || retarget.due(random)) {
            failedAttacks = failed;
            target = NO_TARGET;
        }
        // Ahead of the skills: a mage casts for most of its time, and would hardly ever get to walk.
        if (walk.due(random)) {
            target = NO_TARGET;
            return new MoveTo(inTheRing(center, radius, bot.position(), random));
        }
        if (target != NO_TARGET) {
            if (slow.due(random)) {
                return new UseSkill(kit.slowSkillId());
            }
            if (skill.due(random)) {
                return new UseSkill(offensiveSkill());
            }
        }
        if (target == NO_TARGET) {
            target = nearestEnemy(bot, last);
            return target == NO_TARGET ? null : new Attack(target);
        }
        return null;
    }

    /** Every fifth of the crowd's skills hits an area: two in five of the half that has one. */
    private int offensiveSkill() {
        skills++;
        return area && skills * 2 % AREA_EVERY < 2 ? kit.areaSkillId() : kit.skillId();
    }

    private static boolean alive(LoadBotView bot, int target) {
        final ObjectSeen seen = target == NO_TARGET ? null : bot.visibleObject(target);
        return seen != null && !seen.dead();
    }

    private int nearestEnemy(LoadBotView bot, int except) {
        final Position here = bot.position();
        int nearest = NO_TARGET;
        double nearestDistance = Double.MAX_VALUE;
        for (ObjectSeen seen : bot.visibleObjects()) {
            if (seen.dead() || seen.objectId() == except || !enemy.test(seen)) {
                continue;
            }
            final double distance = distance(here, seen.position());
            if (distance < nearestDistance) {
                nearest = seen.objectId();
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    static Position inTheRing(Position center, int radius, Position here, RandomGenerator random) {
        final double angle = random.nextDouble(2 * Math.PI);
        final double length = random.nextDouble(WALK_MIN, WALK_MAX);
        final double x = here.x() - center.x() + length * Math.cos(angle);
        final double y = here.y() - center.y() + length * Math.sin(angle);
        final double scale = Math.min(1, radius / Math.hypot(x, y));
        // Truncation rounds towards the centre, so a point pulled in stays inside.
        return center.toBuilder()
                .x(center.x() + (int) (x * scale))
                .y(center.y() + (int) (y * scale))
                .build();
    }

    private static double distance(Position from, Position to) {
        return Math.hypot(to.x() - from.x(), to.y() - from.y());
    }

    /** Due once a period; the first time after a drawn part of it, so load bots do not act in step. */
    private final class Periodic {
        private final int period;
        private long dueAt;

        private Periodic(int period) {
            this.period = period;
        }

        private boolean due(RandomGenerator random) {
            if (period == BattleRates.NEVER) {
                return false;
            }
            if (dueAt == 0) {
                dueAt = slot + random.nextInt(period);
            }
            if (slot < dueAt) {
                return false;
            }
            dueAt = slot + period;
            return true;
        }
    }
}
