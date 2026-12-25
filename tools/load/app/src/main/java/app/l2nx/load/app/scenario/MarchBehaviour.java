/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import app.l2nx.load.bot.LoadBotView;
import app.l2nx.load.bot.intent.AcceptRaise;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.ResurrectInPlace;
import app.l2nx.load.bot.intent.ReviveAtRestartPoint;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.scenario.LoadBehaviour;
import app.l2nx.load.scenario.model.ActionSchedule;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.random.RandomGenerator;

/**
 * Walks from stop to stop and then plays its part. Whoever dies lies there for a while. A healer may raise it on the spot;
 * otherwise an attacker gets up at the headquarters of its clan and walks up again, and a defender where it lies: it would
 * get up in the hall of the castle, which only a gatekeeper leads out of.
 *
 * <p>A load bot is told where a walk leads, not where it is on the way, so a stop counts as reached when the time for it is
 * over.
 */
final class MarchBehaviour implements LoadBehaviour {
    /** The path search of the server spans no more than 3,488 on an axis. Every place in a castle lies within one leg. */
    static final int LEG = 3_120;

    private static final long NOT_DEAD = -1;
    private static final double SECOND = Duration.ofSeconds(1).toNanos();

    /** Nobody goes at once: the window of the client is read first, and a healer may be near. */
    private static final Duration LEAST_REST = Duration.ofSeconds(10);

    private static final Duration LONGEST_REST = Duration.ofSeconds(40);

    private static final int FRONT = 1;

    /** Each takes as long as an order waits for its answer. */
    private static final int MOST_ERRANDS = 12;

    private final List<Position> stops;
    private final Intent errand;
    private final BooleanSupplier wayOpen;
    private final Supplier<LoadBehaviour> assault;
    private final LoadBehaviour part;
    private final ActionSchedule schedule;
    private int reached;
    private Position leg;
    /** Begun anew after a death, which the server answers by forgetting the blow. */
    private LoadBehaviour assaulting;

    private long legNanos;
    private long walkedNanos;
    private long failedWalks;
    private int errands;
    private long failedErrands;
    private boolean onErrand;
    private boolean errandDone;
    private long restNanos = NOT_DEAD;
    private long failedReturns;
    private boolean returning;

    private MarchBehaviour(
            List<Position> stops,
            Intent errand,
            BooleanSupplier wayOpen,
            Supplier<LoadBehaviour> assault,
            LoadBehaviour part) {
        this.stops = stops;
        this.errand = errand;
        this.wayOpen = wayOpen;
        this.assault = assault;
        this.part = part;
        // Whoever only stands has to march there all the same.
        schedule = part.schedule()
                .orElse(ActionSchedule.builder()
                        .interval(BattleBehaviour.SLOT)
                        .jitter(BattleBehaviour.JITTER)
                        .build());
    }

    /**
     * @param stops the front first
     * @param errand done at the front, again and again until the server has begun it; {@code null} for none
     * @param wayOpen nobody goes on from the front before
     * @param assault what it does at the front until then
     */
    static MarchBehaviour attacker(
            List<Position> stops,
            Intent errand,
            BooleanSupplier wayOpen,
            Supplier<LoadBehaviour> assault,
            LoadBehaviour part) {
        return new MarchBehaviour(stops, errand, wayOpen, assault, part);
    }

    static MarchBehaviour defender(LoadBehaviour part) {
        return new MarchBehaviour(List.of(), null, () -> true, LoadBehaviour::idle, part);
    }

    @Override
    public Optional<ActionSchedule> schedule() {
        return Optional.of(schedule);
    }

    @Override
    public Intent next(LoadBotView bot, RandomGenerator random) {
        if (bot.dead()) {
            return rest(bot, random);
        }
        restNanos = NOT_DEAD;
        if (returning) {
            returning = false;
            reached = FRONT;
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
        if (reached == FRONT) {
            if (errand != null && !errandDone) {
                final Intent next = errand(bot);
                if (!errandDone) {
                    return next;
                }
            }
            if (bot.casting()) {
                return null;
            }
            if (!wayOpen.getAsBoolean()) {
                if (assaulting == null) {
                    assaulting = assault.get();
                }
                return assaulting.schedule().isEmpty() ? null : assaulting.next(bot, random);
            }
        }
        final Position from = leg == null ? bot.position() : leg;
        leg = towards(from, stops.get(reached));
        return walk(bot, from);
    }

    /**
     * Headquarters may stand only in their zone. A way round is longer than the straight one its time is reckoned by, so
     * the leader may ask too early: it walks on then.
     */
    private Intent errand(LoadBotView bot) {
        final IntentKind kind = errand.kind();
        if (bot.waiting(kind)) {
            return null;
        }
        if (onErrand) {
            onErrand = false;
            errandDone = bot.failedIntents(kind) == failedErrands || errands == MOST_ERRANDS;
            if (errandDone) {
                return null;
            }
            leg = stops.getFirst();
            return walk(bot, bot.position());
        }
        onErrand = true;
        errands++;
        failedErrands = bot.failedIntents(kind);
        return errand;
    }

    private Intent rest(LoadBotView bot, RandomGenerator random) {
        // Death ends it without a failure.
        onErrand = false;
        leg = null;
        assaulting = null;
        if (restNanos == NOT_DEAD) {
            restNanos = random.nextLong(LEAST_REST.toNanos(), LONGEST_REST.toNanos());
            failedReturns = bot.failedIntents(IntentKind.REVIVE_AT_RESTART_POINT);
        }
        if (bot.waiting(IntentKind.ACCEPT_RAISE)
                || bot.waiting(IntentKind.REVIVE_AT_RESTART_POINT)
                || bot.waiting(IntentKind.RESURRECT_IN_PLACE)) {
            return null;
        }
        if (bot.raiseOffered()) {
            return new AcceptRaise();
        }
        restNanos = Math.max(0, restNanos - schedule.interval().toNanos());
        if (restNanos > 0) {
            return null;
        }
        // Without headquarters, or once they are destroyed, the server lets nobody go there.
        returning = !stops.isEmpty() && bot.failedIntents(IntentKind.REVIVE_AT_RESTART_POINT) == failedReturns;
        return returning ? new ReviveAtRestartPoint(ReviveAtRestartPoint.Point.HEADQUARTERS) : new ResurrectInPlace();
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
