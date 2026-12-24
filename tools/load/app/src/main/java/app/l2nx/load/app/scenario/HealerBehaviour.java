/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import app.l2nx.load.app.seed.model.CharacterKit;
import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.UseItem;
import app.l2nx.load.bot.intent.UseSkill;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.observation.ObjectSeen;
import app.l2nx.load.bot.observation.PartyMemberShown;
import app.l2nx.load.scenario.LoadBehaviour;
import app.l2nx.load.scenario.model.ActionSchedule;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import lombok.RequiredArgsConstructor;

/**
 * Raises the nearest of its side who lies dead, and otherwise heals who is hurt most of its party: the client shows the
 * health of nobody else.
 */
@RequiredArgsConstructor
final class HealerBehaviour implements LoadBehaviour {
    private static final ActionSchedule SCHEDULE = ActionSchedule.builder()
            .interval(BattleBehaviour.SLOT)
            .jitter(BattleBehaviour.JITTER)
            .build();

    /** In slots of half a second. */
    private static final int WALK_EVERY = 20;

    /** The reuse of Greater Battle Heal is 3 s. */
    private static final int CAST_EVERY = 6;

    private static final int DRINK_EVERY = 4;

    /** Of the full HP. Above it a heal would be wasted. */
    private static final double HURT = 0.8;

    private final Ground ground;
    private final Predicate<ObjectSeen> friend;
    private long slot;
    private long walkAt;
    private long castAt;
    private long drinkAt;
    private int lastRaised;

    @Override
    public Optional<ActionSchedule> schedule() {
        return Optional.of(SCHEDULE);
    }

    @Override
    public Intent next(LoadBotView bot, RandomGenerator random) {
        slot++;
        if (bot.casting()) {
            return null;
        }
        if (bot.mp() < BattleBehaviour.LOW_MP && slot >= drinkAt) {
            drinkAt = slot + DRINK_EVERY;
            return new UseItem(CharacterKit.MANA_POTION);
        }
        if (slot >= walkAt) {
            // The first time after a drawn part of it, so that healers do not walk in step.
            final boolean first = walkAt == 0;
            walkAt = slot + (first ? random.nextInt(1, WALK_EVERY) : WALK_EVERY);
            if (!first) {
                return new MoveTo(ground.step(bot.position(), random));
            }
        }
        if (slot < castAt) {
            return null;
        }
        final ObjectSeen dead = nearest(bot, seen -> seen.dead() && seen.objectId() != lastRaised);
        final Integer patient = dead == null ? mostHurt(bot) : Integer.valueOf(dead.objectId());
        castAt = slot + CAST_EVERY;
        // Whoever does not answer is not asked twice in a row, or others would lie there for nothing.
        lastRaised = dead == null ? 0 : dead.objectId();
        return patient == null
                ? null
                : new UseSkill(dead == null ? CharacterKit.GREATER_BATTLE_HEAL : CharacterKit.RESURRECTION, patient);
    }

    private static Integer mostHurt(LoadBotView bot) {
        Integer patient = null;
        double least = HURT;
        for (PartyMemberShown member : bot.party()) {
            final ObjectSeen seen = bot.visibleObject(member.objectId());
            final double health = (double) member.hp() / member.maxHp();
            if (seen != null && !seen.dead() && health < least) {
                patient = member.objectId();
                least = health;
            }
        }
        return patient;
    }

    private ObjectSeen nearest(LoadBotView bot, Predicate<ObjectSeen> wanted) {
        final Position here = bot.position();
        ObjectSeen nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (ObjectSeen seen : bot.visibleObjects()) {
            if (!friend.test(seen) || !wanted.test(seen)) {
                continue;
            }
            final double distance =
                    Math.hypot(seen.position().x() - here.x(), seen.position().y() - here.y());
            if (distance < nearestDistance) {
                nearest = seen;
                nearestDistance = distance;
            }
        }
        return nearest;
    }
}
