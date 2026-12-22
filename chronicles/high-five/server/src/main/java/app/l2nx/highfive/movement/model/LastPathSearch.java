/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.model;

import app.l2nx.engine.geo.GeoPath;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.ComponentKey;
import lombok.Builder;

/**
 * The last path search of a creature, so that one place and one goal are searched once.
 *
 * @param from where the creature stood
 */
@Builder(toBuilder = true)
public record LastPathSearch(GeoPoint from, GeoPoint goal, GeoPath path) {
    public static final ComponentKey<LastPathSearch> KEY = ComponentKey.of(LastPathSearch.class);
}
