/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.ForgeOfTheGods;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.util.PolygonTerritory;
import java.util.List;

/** @param banned the firm ground within it */
record TarPit(PolygonTerritory tar, List<PolygonTerritory> banned) {
    private static final int MOST_ATTEMPTS = 1_000;

    Location anyPlace() {
        for (int attempt = 0; attempt < MOST_ATTEMPTS; attempt++) {
            final Location place = tar.getRandomPoint();
            // It has none when it did not hit the pit in a hundred tries of its own.
            if ((place != null) && banned.stream().noneMatch(ground -> ground.isInside(place.getX(), place.getY()))) {
                return place;
            }
        }
        throw new IllegalStateException("The firm ground covers the whole pit " + tar);
    }
}
