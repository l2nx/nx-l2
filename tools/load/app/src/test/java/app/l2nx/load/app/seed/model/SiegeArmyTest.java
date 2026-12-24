/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.seed.model;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.seed.place.SiegePlaces;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SiegeArmyTest {
    private static final int BOTS = 1_000;

    private final SiegePlaces places = SiegePlaces.of("giran");
    private final SiegeArmy army = new SiegeArmy("giran", 5, BOTS);

    @Nested
    class Clans {
        @ParameterizedTest(name = "{0} load bots")
        @CsvSource({"20, 4, 5", "240, 40, 6", "1000, 40, 25", "2600, 40, 65"})
        void clans_shouldBeFull_orSmallEnoughForTwoAlliances(int bots, int size, int clans) {
            final SiegeArmy actual = new SiegeArmy("giran", 5, bots);

            assertThat(actual.endOf(0)).isEqualTo(size);
            assertThat(actual.clanOf(bots - 1)).isEqualTo(clans - 1);
            assertThat(actual.endOf(clans - 1)).isEqualTo(bots);
        }

        @Test
        void alliances_shouldHoldThreeClans_theLastWhatIsLeft() {
            assertThat(army.endOfAlliance(0)).isEqualTo(3);
            assertThat(army.allianceOf(24)).isEqualTo(8);
            assertThat(army.endOfAlliance(8)).isEqualTo(25);
        }

        @Test
        void defends_shouldBeEveryFifthAlliance_andTheOwnerIsAmongThem() {
            assertThat(IntStream.range(0, 25).filter(army::defends)).containsExactly(0, 1, 2, 15, 16, 17);
            assertThat(army.ownsTheCastle(0)).isTrue();
        }
    }

    @Nested
    class Place {
        @Test
        void position_shouldBeInsideForDefenders_andInTheCampForAttackers() {
            assertThat(IntStream.range(0, BOTS))
                    .allSatisfy(index -> assertThat(army.position(index))
                            .isIn(army.defends(army.clanOf(index)) ? places.inside() : places.camp()));
        }

        @Test
        void position_shouldBeOneOfItsOwn() {
            assertThat(IntStream.range(0, BOTS).mapToObj(army::position)).doesNotHaveDuplicates();
        }
    }
}
