/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267;

/** A character may wear a look only the 557 client offers; the High Five client gets the nearest one it has. */
public final class P267Looks {
    private static final int MAX_FACE = 2;
    private static final int MAX_MALE_HAIR_STYLE = 4;
    private static final int MAX_FEMALE_HAIR_STYLE = 6;

    private P267Looks() {}

    public static int face(int face) {
        return Math.min(face, MAX_FACE);
    }

    public static int hairStyle(int hairStyle, boolean female) {
        return Math.min(hairStyle, female ? MAX_FEMALE_HAIR_STYLE : MAX_MALE_HAIR_STYLE);
    }
}
