/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed.place;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.Obstacles;
import app.l2nx.engine.geo.classic.ClassicGeoEngine;
import app.l2nx.engine.geo.classic.ClassicGeoSettings;
import app.l2nx.engine.geo.classic.geodata.Geodata;
import java.nio.file.Path;
import java.util.List;

/** The geodata with every door open, for the generators of places. */
final class GroundWithoutDoors {
    private static final Obstacles NO_DOORS = new Obstacles() {
        @Override
        public boolean blockSight(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
            return false;
        }

        @Override
        public boolean blockMovement(int x, int y, int z, int targetX, int targetY, int targetZ, int instanceId) {
            return false;
        }
    };

    private GroundWithoutDoors() {}

    static GeoEngine load(Path geodata) throws Exception {
        // The defaults of l2nx.geo, but with diagonal steps.
        final ClassicGeoSettings settings = ClassicGeoSettings.builder()
                .pathfinding(true)
                .pathBufferSizes(List.of(100, 128, 192, 256, 320, 384, 500))
                .lowWeight(0.5f)
                .mediumWeight(2)
                .highWeight(3)
                .diagonalWeight(0.707f)
                .advancedDiagonalStrategy(true)
                .maxPostfilterPasses(3)
                .build();
        return new ClassicGeoEngine(Geodata.load(geodata), NO_DOORS, settings);
    }
}
