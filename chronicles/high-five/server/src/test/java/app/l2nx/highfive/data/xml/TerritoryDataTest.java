/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.data.holders.TerritorySpawn;
import app.l2nx.highfive.data.holders.TerritoryTemplate;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TerritoryDataTest {

    private static final TerritoryData DATA = TerritoryData.getInstance();
    private static final int IN_THE_CASTLE = 2;

    @Nested
    class Load {

        @Test
        void load_shouldReadEveryImportedTerritory() {
            assertThat(DATA.getTerritories()).hasSize(9);
        }

        @Test
        void load_shouldReadEveryImportedSpawn() {
            final int actual = DATA.getTerritories().stream()
                    .mapToInt(territory -> territory.spawns().size())
                    .sum();

            assertThat(actual).isEqualTo(270);
        }

        @Test
        void load_shouldReadTerritoryAttributes() {
            final TerritoryTemplate actual = DATA.getTerritory(81);

            assertThat(actual.castleId()).isEqualTo(1);
            assertThat(actual.fortId()).isEqualTo(101);
            assertThat(actual.spawns()).hasSize(24);
        }

        @ParameterizedTest(name = "{0}")
        @ValueSource(ints = {81, 82, 83, 84, 85, 86, 87, 88, 89})
        void load_shouldPlaceInTheCastle_theMilitaryLeaderAndTheSuppliesSafeOfEachTerritory(int territoryId) {
            final int number = territoryId - 81;

            assertThat(DATA.getTerritory(territoryId).spawns())
                    .filteredOn(spawn -> spawn.type() == IN_THE_CASTLE)
                    .extracting(TerritorySpawn::npcId)
                    .containsOnlyOnce(36508 + number * 6, 36591 + number);
        }
    }
}
