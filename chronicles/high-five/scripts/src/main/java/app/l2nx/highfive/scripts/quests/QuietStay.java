/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.script.Timers;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;

/** A called boss leaves when nobody has fought it for so long; every fight begins the wait anew. */
public final class QuietStay {
    private static final Duration CHECK = Duration.ofMinutes(1);

    private int quietMinutes;

    private QuietStay() {}

    /** @param patience in whole minutes */
    public static void begin(Npc npc, Duration patience, Timers timers, Spawns spawns) {
        final QuietStay stay = new QuietStay();
        timers.with(npc).every(CHECK, () -> {
            stay.quietMinutes = npc.isInCombat() ? 0 : stay.quietMinutes + 1;
            // The kill is told a while after the death.
            if ((stay.quietMinutes >= patience.toMinutes()) && !npc.isDead()) {
                spawns.despawn(npc);
            }
        });
    }
}
