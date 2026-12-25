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
    private final SiegeArmy army = new SiegeArmy("giran", 5, 10, false, BOTS);

    @Nested
    class Clans {
        @ParameterizedTest(name = "{0} load bots")
        @CsvSource({"20, 4, 5", "241, 40, 6", "1000, 40, 25", "2600, 40, 65"})
        void clans_shouldBeFull_orSmallEnoughForTwoAlliances(int bots, int size, int clans) {
            final SiegeArmy actual = new SiegeArmy("giran", 5, 10, false, bots);

            assertThat(actual.leaderOf(0)).as("after the marshal").isEqualTo(1);
            assertThat(actual.endOf(0)).isEqualTo(1 + size);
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

        @ParameterizedTest(name = "{0} and {1}")
        @CsvSource({
            "1, 41, false",
            "1, 121, true",
            "121, 1, true",
            "121, 241, false",
            "1, 601, false",
            "0, 1, false",
            "121, 0, false"
        })
        void areEnemies_shouldBeThoseOfTheOtherSide_andNeverTheMarshal(int index, int other, boolean expected) {
            assertThat(army.areEnemies(index, other)).isEqualTo(expected);
        }
    }

    @Nested
    class Parties {
        @Test
        void partyOf_shouldBeNineNeighboursOfOneClan_andTheRestOfIt() {
            assertThat(army.partyOf(1)).containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9);
            assertThat(army.partyOf(9)).isEqualTo(army.partyOf(1));
            assertThat(army.partyOf(10)).startsWith(10).hasSize(9);
            assertThat(army.partyOf(40)).as("the last of the clan").containsExactly(37, 38, 39, 40);
            assertThat(army.partyOf(41)).as("another clan").startsWith(41);
        }
    }

    @Nested
    class Healers {
        @Test
        void heals_shouldBeTheShareOfEverySide_andNeverTheMarshal() {
            assertThat(IntStream.range(1, 121).filter(army::heals).count())
                    .as("defenders")
                    .isBetween(10L, 14L);
            assertThat(IntStream.range(121, 601).filter(army::heals).count())
                    .as("attackers")
                    .isBetween(44L, 52L);
            assertThat(army.heals(SiegeArmy.MARSHAL)).isFalse();
        }

        @Test
        void kitOf_shouldBeTheHealers_forThoseWhoHeal() {
            assertThat(IntStream.range(1, BOTS).filter(army::heals))
                    .isNotEmpty()
                    .allMatch(index -> army.kitOf(index).equals(CharacterKit.HEALER));
        }
    }

    @Nested
    class Place {
        @Test
        void position_shouldBeInsideForDefenders_andInTheCampForAttackers() {
            assertThat(IntStream.range(1, BOTS))
                    .allSatisfy(index -> assertThat(army.position(index))
                            .isIn(army.defends(army.clanOf(index)) ? places.inside() : places.camp()));
        }

        @Test
        void position_shouldBeOneOfItsOwn() {
            assertThat(IntStream.range(0, BOTS).mapToObj(army::position)).doesNotHaveDuplicates();
        }
    }
}
