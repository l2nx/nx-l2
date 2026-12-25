/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.partition.WorldPartition;

/** The rates a game master may set in play. Until then they are those of the settings; a reload does not take them back. */
@SingleWriter
public final class Rates {
    // Null until a game master has set them.
    private static Float xp;
    private static Float sp;
    private static Float spoilChance;

    private Rates() {}

    public static float xp() {
        WorldPartition.assertOwner();
        return xp != null ? xp : GameSettings.RATES.get().xp();
    }

    public static void setXp(float rate) {
        WorldPartition.assertOwner();
        xp = checked(rate);
    }

    public static float sp() {
        WorldPartition.assertOwner();
        return sp != null ? sp : GameSettings.RATES.get().sp();
    }

    public static void setSp(float rate) {
        WorldPartition.assertOwner();
        sp = checked(rate);
    }

    public static float spoilChance() {
        WorldPartition.assertOwner();
        return spoilChance != null
                ? spoilChance
                : GameSettings.RATES.get().drop().chance().spoil();
    }

    public static void setSpoilChance(float rate) {
        WorldPartition.assertOwner();
        spoilChance = checked(rate);
    }

    private static float checked(float rate) {
        if (!(rate >= 0) || Float.isInfinite(rate)) {
            throw new IllegalArgumentException("A rate is 0 or more, not " + rate);
        }
        return rate;
    }
}
