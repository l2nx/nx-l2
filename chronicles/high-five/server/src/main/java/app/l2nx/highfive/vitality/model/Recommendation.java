/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vitality.model;

import app.l2nx.highfive.entity.ComponentKey;
import java.time.LocalDate;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.Getter;
import lombok.Setter;

/**
 * What others think of a player, and the experience bonus it brings for a limited time. Both timers live as long as the
 * player exists: from the entry into the world to the logout, loading screens included.
 */
@Getter
@Setter
public final class Recommendation {
    public static final ComponentKey<Recommendation> KEY = ComponentKey.of(Recommendation.class);

    private int received;
    private int leftToGive;
    /** What was left of the bonus time when {@link #countdown} started last. */
    private long bonusMillisLeft;
    /** The day of the last daily reset; {@code null} before the first. */
    private LocalDate resetOn;
    /** The bonus counts and its time does not run out. */
    private boolean paused;
    /** The end of the bonus time; {@code null} while it does not run. */
    private ScheduledFuture<?> countdown;
    /** Gives the player more to give; {@code null} until the player enters the world. */
    private ScheduledFuture<?> supply;

    private boolean firstSupplyGiven;

    public long timeLeftMillis() {
        return (countdown == null) || paused ? bonusMillisLeft : Math.max(0, countdown.getDelay(TimeUnit.MILLISECONDS));
    }
}
