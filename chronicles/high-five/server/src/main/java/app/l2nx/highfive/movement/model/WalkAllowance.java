/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.model;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.ComponentKey;
import lombok.Builder;

/**
 * How far the client of a player may still say it has walked.
 *
 * @param place where the player stood when a reported place was last taken over
 * @param units the distance left at {@code atGameMillis}; it grows with the speed of the player up to a limit
 * @param refusals in a row, since the last warning
 */
@Builder(toBuilder = true)
public record WalkAllowance(
        GeoPoint place,
        double units,
        long atGameMillis,
        long correctedAtGameMillis,
        int refusals,
        long warnedAtGameMillis) {
    public static final ComponentKey<WalkAllowance> KEY = ComponentKey.of(WalkAllowance.class);
}
