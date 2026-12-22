/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.geo.classic;

import static org.assertj.core.api.Assertions.assertThat;

import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.ShortRange;

class GridLineIterator3DTest {
    @Property
    void next_shouldGoCellByCellToTheEnd_howeverFarTheHeightsAreApart(
            @ForAll @IntRange(min = -40, max = 40) int endX,
            @ForAll @IntRange(min = -40, max = 40) int endY,
            @ForAll @ShortRange short startZ,
            @ForAll @ShortRange short endZ) {
        final GridLineIterator3D line = new GridLineIterator3D(0, 0, startZ, endX, endY, endZ);
        final int mostCalls = Math.abs(endX) + Math.abs(endY) + 2;
        int calls = 0;
        int x = 0;
        int y = 0;
        while (line.next()) {
            calls++;
            assertThat(calls).isLessThanOrEqualTo(mostCalls);
            assertThat(Math.abs(line.x() - x)).isLessThanOrEqualTo(1);
            assertThat(Math.abs(line.y() - y)).isLessThanOrEqualTo(1);
            x = line.x();
            y = line.y();
            if (endX != 0) {
                // A cell begins half a cell before its centre.
                final double along = Math.abs(x) / (double) Math.abs(endX);
                final double height = startZ + ((endZ - startZ) * along);
                assertThat(Math.abs(line.z() - height))
                        .isLessThanOrEqualTo((Math.abs(endZ - startZ) / (double) Math.abs(endX)) + 1);
            }
        }

        assertThat(new int[] {line.x(), line.y(), line.z()}).containsExactly(endX, endY, endZ);
    }
}
