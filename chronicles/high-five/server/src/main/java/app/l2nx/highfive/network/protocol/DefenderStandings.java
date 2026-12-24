/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol;

import app.l2nx.highfive.mechanics.siege.SiegeClanType;

/** The numbers both clients know the standing of a defender by. */
public final class DefenderStandings {
    private DefenderStandings() {}

    public static int of(SiegeClanType standing) {
        return switch (standing) {
            case OWNER -> 1;
            case DEFENDER_PENDING -> 2;
            case DEFENDER -> 3;
            default -> 0;
        };
    }
}
