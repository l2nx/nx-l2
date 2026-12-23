/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed.place;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import app.l2nx.load.bot.model.Position;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class HuntingPlacesTest {
    private static final int BOTS = 1_000;

    @Nested
    class Places {
        @Test
        void all_shouldBeOutOfSightOfEachOther() {
            final List<HuntingPlace> places = HuntingPlaces.all();

            assertThat(places).hasSizeGreaterThan(500);
            for (int i = 0; i < places.size(); i++) {
                for (int j = 0; j < i; j++) {
                    final Position a = places.get(i).center();
                    final Position b = places.get(j).center();
                    assertThat(Math.hypot(a.x() - b.x(), a.y() - b.y()))
                            .as("%s and %s", a, b)
                            .isGreaterThanOrEqualTo(HuntingPlacesGenerator.GAP);
                }
            }
        }

        @Test
        void all_shouldGiveEveryPlacePointsToWalkTo() {
            assertThat(HuntingPlaces.all())
                    .allSatisfy(place ->
                            assertThat(place.walks()).hasSizeGreaterThanOrEqualTo(HuntingPlacesGenerator.MIN_WALKS));
        }
    }

    @Nested
    class Groups {
        @Test
        void position_shouldKeepTheSharesOfTheGroups() {
            final double alone = share(1, 1);
            final double pairs = share(2, 2);
            final double parties = share(5, 9);

            assertThat(alone).isCloseTo(0.40, within(0.05));
            assertThat(pairs).isCloseTo(0.24, within(0.05));
            assertThat(parties).isCloseTo(0.36, within(0.05));
        }

        @Test
        void position_shouldKeepAGroupAtItsPlace() {
            assertThat(IntStream.range(0, BOTS)).allSatisfy(index -> {
                final HuntingPlace place = HuntingPlaces.of(index);
                final Position position = HuntingPlaces.position(index);
                assertThat(position.equals(place.center()) || place.walks().contains(position))
                        .isTrue();
            });
        }

        @Test
        void position_shouldNotPutTheFirstOfTwoGroupsOnEachOther_whenTheyShareAPlace() {
            final int more = 3 * BOTS;
            final Map<HuntingPlace, Set<Position>> firsts = new HashMap<>();
            for (int index = 0; index < more; index += HuntingPlaces.groupSize(index)) {
                assertThat(firsts.computeIfAbsent(HuntingPlaces.of(index), _ -> new HashSet<>())
                                .add(HuntingPlaces.position(index)))
                        .as("load bot %d stands alone", index)
                        .isTrue();
            }
            assertThat(firsts.values()).anyMatch(positions -> positions.size() > 1);
        }

        private double share(int smallest, int largest) {
            return IntStream.range(0, BOTS)
                            .map(HuntingPlaces::groupSize)
                            .filter(size -> size >= smallest && size <= largest)
                            .count()
                    / (double) BOTS;
        }
    }
}
