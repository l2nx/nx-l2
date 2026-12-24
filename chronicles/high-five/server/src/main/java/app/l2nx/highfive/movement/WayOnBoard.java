/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import app.l2nx.highfive.entity.ComponentKey;
import lombok.Builder;

/**
 * A player walks from the pier to the deck of a boat, on its client only: here it stays where it was.
 *
 * @param x where it stood when it set out
 * @param units the way
 * @param told whether the client knows already that it is ashore
 */
@Builder(toBuilder = true)
record WayOnBoard(
        int boatHandle, int x, int y, double units, long sinceGameMillis, long untilGameMillis, boolean told) {
    static final ComponentKey<WayOnBoard> KEY = ComponentKey.of(WayOnBoard.class);
}
