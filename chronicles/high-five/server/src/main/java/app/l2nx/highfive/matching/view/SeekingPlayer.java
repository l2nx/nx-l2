/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching.view;

import java.util.List;
import lombok.Builder;

/** @param lockedReflections the templates the player may not enter yet */
@Builder(toBuilder = true)
public record SeekingPlayer(String name, int classId, int level, int region, List<Integer> lockedReflections) {
    public SeekingPlayer {
        lockedReflections = List.copyOf(lockedReflections);
    }
}
