/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.fishing;

import java.util.Arrays;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum FishGroup {
    NONE(null, -1),
    WIDE("wide", 0),
    SWIFT("swift", 1),
    UGLY("ugly", 2),
    FISH_BOX("fish_box", 3),
    EASY_WIDE("easy_wide", 4),
    EASY_SWIFT("easy_swift", 5),
    EASY_UGLY("easy_ugly", 6),
    HARD_WIDE("hard_wide", 7),
    HARD_SWIFT("hard_swift", 8),
    HARD_UGLY("hard_ugly", 9),
    // TODO: verify the id when Hot Springs fishing is tried on a client (#338).
    HS_FISH("hs_fish", 10);

    private final String datapackName;

    @Getter
    private final int clientId;

    public static Optional<FishGroup> ofDatapackName(String name) {
        return Arrays.stream(values())
                .filter(group -> name.equals(group.datapackName))
                .findFirst();
    }
}
