/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;

/** A player sits down or stands up, which takes a while. The last thing asked for meanwhile is done right after it. */
public final class SitAnimation {
    private static final ComponentKey<Running> RUNNING = ComponentKey.of(Running.class);

    private SitAnimation() {}

    /** @return {@code false} when none is running, so that the player can begin at once */
    public static boolean deferWhileRunning(Player player, boolean sit) {
        final Running running = RUNNING.get(player);
        if (running == null) {
            return false;
        }
        RUNNING.attach(player, new Running(running.sitsDown(), sit));
        return true;
    }

    /** What the viewers were told last. Who begins to see the player now gets only the changes after it. */
    public static boolean looksSeated(Player player) {
        final Running running = RUNNING.get(player);
        return running == null ? Seats.isSitting(player) : running.sitsDown();
    }

    public static void begin(Player player, boolean sit) {
        RUNNING.attach(player, new Running(sit, sit));
    }

    /** @return whether the player sits after it: what was asked for last */
    public static boolean end(Player player) {
        final Running ended = RUNNING.require(player);
        RUNNING.detach(player);
        return ended.sitsAfterIt();
    }

    private record Running(boolean sitsDown, boolean sitsAfterIt) {}
}
