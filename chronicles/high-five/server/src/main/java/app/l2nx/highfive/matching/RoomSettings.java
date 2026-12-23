/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import lombok.Builder;

/** @param lootType the number the client gives it; the room only shows it */
@Builder(toBuilder = true)
public record RoomSettings(String title, int lootType, int minLevel, int maxLevel, int maxMembers) {
    public boolean fits(int level) {
        return (level >= minLevel) && (level <= maxLevel);
    }

    /** Somebody could enter. */
    public boolean isPossible() {
        return minLevel <= maxLevel;
    }
}
