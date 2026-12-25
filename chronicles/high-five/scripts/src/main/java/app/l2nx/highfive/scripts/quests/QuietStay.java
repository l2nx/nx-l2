/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Timers;
import java.time.Duration;
import java.util.function.BooleanSupplier;

/** A called boss leaves when nobody has fought it for so long; every fight begins the wait anew. */
public final class QuietStay {
    private static final Duration CHECK = Duration.ofMinutes(1);

    private int quietMinutes;

    private QuietStay() {}

    /**
     * @param patience in whole minutes
     * @param isFighting of the boss, or of anybody who has come along
     */
    public static void begin(Npc boss, Duration patience, Timers timers, BooleanSupplier isFighting, Runnable leave) {
        final QuietStay stay = new QuietStay();
        timers.with(boss).every(CHECK, () -> {
            stay.quietMinutes = isFighting.getAsBoolean() ? 0 : stay.quietMinutes + 1;
            // The kill is told a while after the death.
            if ((stay.quietMinutes >= patience.toMinutes()) && !boss.isDead()) {
                leave.run();
            }
        });
    }
}
