/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.ResurrectInPlace;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.scenario.LoadBehaviour;
import app.l2nx.load.scenario.model.ActionSchedule;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.random.RandomGenerator;

/**
 * Walks from stop to stop and then plays its part. Whoever dies gets up where it lies and goes on.
 *
 * <p>A load bot is told where a walk leads, not where it is on the way, so a stop counts as reached when the time for it is
 * over.
 */
final class MarchBehaviour implements LoadBehaviour {
    /** The path search of the server spans no more than 3,488 on an axis. Every place in a castle lies within one leg. */
    static final int LEG = 3_120;

    private static final double SECOND = Duration.ofSeconds(1).toNanos();

    private final List<Position> stops;
    private final BooleanSupplier wayOpen;
    private final LoadBehaviour part;
    private final ActionSchedule schedule;
    private int reached;
    private Position leg;
    private long legNanos;
    private long walkedNanos;
    private long failedWalks;

    /** @param wayOpen nobody goes on from the first stop before */
    MarchBehaviour(List<Position> stops, BooleanSupplier wayOpen, LoadBehaviour part) {
        this.stops = stops;
        this.wayOpen = wayOpen;
        this.part = part;
        // Whoever only stands has to march there all the same.
        schedule = part.schedule()
                .orElse(ActionSchedule.builder()
                        .interval(BattleBehaviour.SLOT)
                        .jitter(BattleBehaviour.JITTER)
                        .build());
    }

    @Override
    public Optional<ActionSchedule> schedule() {
        return Optional.of(schedule);
    }

    @Override
    public Intent next(LoadBotView bot, RandomGenerator random) {
        if (bot.dead()) {
            leg = null;
            return bot.waiting(IntentKind.RESURRECT_IN_PLACE) ? null : new ResurrectInPlace();
        }
        if (reached == stops.size()) {
            // Whoever only stands has no steps of its own.
            return part.schedule().isEmpty() ? null : part.next(bot, random);
        }
        final long failed = bot.failedIntents(IntentKind.MOVE_TO);
        if (leg != null && failed != failedWalks) {
            failedWalks = failed;
            return walk(bot, bot.position());
        }
        walkedNanos += schedule.interval().toNanos();
        if (leg != null && walkedNanos < legNanos) {
            return null;
        }
        if (stops.get(reached).equals(leg)) {
            reached++;
            leg = null;
            return next(bot, random);
        }
        if (reached == 1 && !wayOpen.getAsBoolean()) {
            return null;
        }
        final Position from = leg == null ? bot.position() : leg;
        leg = towards(from, stops.get(reached));
        return walk(bot, from);
    }

    private Intent walk(LoadBotView bot, Position from) {
        legNanos = (long) (distance(from, leg) / bot.runSpeed() * SECOND);
        walkedNanos = 0;
        return new MoveTo(leg);
    }

    private static Position towards(Position from, Position stop) {
        final double share = LEG / distance(from, stop);
        return share >= 1
                ? stop
                : Position.builder()
                        .x(from.x() + (int) (share * (stop.x() - from.x())))
                        .y(from.y() + (int) (share * (stop.y() - from.y())))
                        .z(from.z() + (int) (share * (stop.z() - from.z())))
                        .build();
    }

    private static double distance(Position from, Position to) {
        return Math.hypot(to.x() - from.x(), to.y() - from.y());
    }
}
