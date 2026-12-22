/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.message.Gauge;

/** The same numbers in both clients. */
public final class GaugeColors {
    private static final int BLUE = 0;
    private static final int RED = 1;
    private static final int CYAN = 2;
    private static final int GREEN = 3;

    private GaugeColors() {}

    public static int of(Gauge gauge) {
        return switch (gauge) {
            case CAST -> BLUE;
            case RELOAD -> RED;
            case BREATH -> CYAN;
            case MOUNT -> GREEN;
        };
    }
}
