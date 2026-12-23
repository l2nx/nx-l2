/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone.form;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.awt.Polygon;
import java.awt.Rectangle;
import org.junit.jupiter.api.Test;

class ZoneOutlineTest {
    @Test
    void outline_shouldGoAroundTheFourCorners_whenTheZoneIsACuboid() {
        final Polygon actual = new ZoneCuboid(10, -20, 30, 40, 0, 0).outline();

        assertThat(actual.xpoints).containsExactly(-20, 10, 10, -20);
        assertThat(actual.ypoints).containsExactly(30, 30, 40, 40);
    }

    @Test
    void outline_shouldFollowTheCircle_whenTheZoneIsACylinder() {
        final Polygon actual = new ZoneCylinder(1000, -2000, 0, 0, 500).outline();

        assertThat(actual.npoints).isEqualTo(48);
        assertThat(actual.getBounds()).isEqualTo(new Rectangle(500, -2500, 1000, 1000));
        for (int i = 0; i < actual.npoints; i++) {
            assertThat(Math.hypot(actual.xpoints[i] - 1000, actual.ypoints[i] + 2000))
                    .as("corner %d", i)
                    .isCloseTo(500, within(2.0));
        }
    }
}
