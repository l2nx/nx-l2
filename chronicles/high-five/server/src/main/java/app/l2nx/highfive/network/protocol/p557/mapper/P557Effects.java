/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import java.util.ArrayList;
import java.util.List;

/** The masks of {@code AbnormalVisualEffect} as the ids of this client. */
final class P557Effects {
    private static final int FIRST_COMMON = 1;
    private static final int FIRST_SPECIAL = 33;
    private static final int UNKNOWN = 0;
    // By bit: three wigs, the power of Eva, headphones, three Vesper robes, the avatar.
    private static final int[] EVENT = {37, 38, 39, UNKNOWN, UNKNOWN, 44, 45, 46, 64};

    private P557Effects() {}

    static List<Integer> ids(int common, int special, int event) {
        final List<Integer> ids = new ArrayList<>();
        for (int bits = common; bits != 0; bits &= bits - 1) {
            ids.add(FIRST_COMMON + Integer.numberOfTrailingZeros(bits));
        }
        for (int bits = special; bits != 0; bits &= bits - 1) {
            ids.add(FIRST_SPECIAL + Integer.numberOfTrailingZeros(bits));
        }
        for (int bit = 0; bit < EVENT.length; bit++) {
            if (((event & (1 << bit)) != 0) && (EVENT[bit] != UNKNOWN)) {
                ids.add(EVENT[bit]);
            }
        }
        return ids;
    }
}
