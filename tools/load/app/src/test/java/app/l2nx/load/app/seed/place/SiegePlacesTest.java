/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed.place;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Polygon;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class SiegePlacesTest {
    // The zones giran_castle_battlefield_territory and giran_castle of the datapack.
    private static final Polygon SIEGE = new Polygon(
            new int[] {121_412, 121_358, 108_972, 109_026}, new int[] {140_594, 149_919, 149_896, 140_571}, 4);
    private static final Polygon CASTLE = new Polygon(
            new int[] {119_200, 119_200, 112_300, 112_300}, new int[] {142_800, 147_500, 147_500, 142_800}, 4);

    /** giran_castle_headquarter_territory1. */
    private static final Polygon HEADQUARTERS = new Polygon(
            new int[] {111_897, 111_915, 109_364, 109_356}, new int[] {141_157, 148_988, 149_012, 141_177}, 4);

    @Nested
    class Of {
        @Test
        void of_shouldKeepTheFrontWhereAClanMayPutUpItsHeadquarters() {
            assertThat(SiegePlaces.of("giran").front()).allMatch(point -> HEADQUARTERS.contains(point.x(), point.y()));
        }

        @Test
        void of_shouldKeepTheCampOffTheGroundOfTheSiege_andTheFrontOnIt() {
            final SiegePlaces giran = SiegePlaces.of("giran");

            assertThat(giran.camp()).hasSizeGreaterThan(2_000).noneMatch(point -> SIEGE.contains(point.x(), point.y()));
            assertThat(giran.front())
                    .hasSizeGreaterThan(500)
                    .allMatch(point -> SIEGE.contains(point.x(), point.y()))
                    .noneMatch(point -> CASTLE.contains(point.x(), point.y()));
            assertThat(giran.inside()).hasSizeGreaterThan(500).allMatch(point -> CASTLE.contains(point.x(), point.y()));
        }

        @Test
        void of_shouldNameTheCastlesItKnows_whenItDoesNotKnowOne() {
            assertThatThrownBy(() -> SiegePlaces.of("goddard"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("goddard")
                    .hasMessageContaining("giran");
        }
    }
}
