/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.model;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.ComponentKey;
import lombok.Builder;

/**
 * The order a creature carries out by a way that is not the straight one to its target. Gone with the next order.
 *
 * @param distance the distance from the target the order asked for
 * @param endsShort the way ends before the target, so the client must be sent the place and not the target
 */
@Builder(toBuilder = true)
public record WayAround(GeoPoint target, int distance, boolean endsShort) {
    public static final ComponentKey<WayAround> KEY = ComponentKey.of(WayAround.class);
}
