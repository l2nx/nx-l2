/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.concurrent.TimeUnit;

/** All that is held of a kind is gone when nothing is added or spent for a while. */
final class HeldCounts {
    private static final int MINUTES = 10;

    private HeldCounts() {}

    static int of(Player player, ComponentKey<HeldCount> key) {
        final HeldCount held = key.get(player);
        return held == null ? 0 : held.count();
    }

    /** @param whenOver runs once the time is over, with nothing dropped yet */
    static void set(Player player, ComponentKey<HeldCount> key, int count, Runnable whenOver) {
        drop(player, key);
        if (count > 0) {
            key.attach(
                    player, new HeldCount(count, WorldPartition.loop().schedule(whenOver, MINUTES, TimeUnit.MINUTES)));
        }
    }

    static void drop(Player player, ComponentKey<HeldCount> key) {
        final HeldCount held = key.get(player);
        if (held != null) {
            held.end().cancel(false);
            key.detach(player);
        }
    }
}
