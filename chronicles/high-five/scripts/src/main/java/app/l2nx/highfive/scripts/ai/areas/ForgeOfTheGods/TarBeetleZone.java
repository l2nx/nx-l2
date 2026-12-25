/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.ForgeOfTheGods;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import java.util.List;
import java.util.random.RandomGenerator;
import lombok.Builder;

/** Pits of one level of the forge that share a number of beetles. */
@Builder
record TarBeetleZone(int mostBeetles, List<TarPit> pits) {
    private static final int ALL_AROUND = 65_536;

    Location anyPlace() {
        final RandomGenerator random = ClockBridge.random();
        final Location place = pits.get(random.nextInt(pits.size())).anyPlace();
        return new Location(place.getX(), place.getY(), place.getZ(), random.nextInt(ALL_AROUND));
    }
}
