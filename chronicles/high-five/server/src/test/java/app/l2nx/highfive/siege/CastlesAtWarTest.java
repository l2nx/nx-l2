/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CastlesAtWarTest {
    private final TerritoryWarManager territoryWar = mock(TerritoryWarManager.class);
    private final CastlesAtWar castles = new CastlesAtWar(territoryWar);

    @ParameterizedTest(name = "siege {0}, war of the territories {1}: {2}")
    @CsvSource({"false, false, false", "true, false, true", "false, true, true"})
    void isFoughtOver_shouldHoldInItsSiegeAndInAWarOfTheTerritories(boolean siege, boolean war, boolean expected) {
        final Siege own = mock(Siege.class);
        when(own.isInProgress()).thenReturn(siege);
        final Castle castle = mock(Castle.class);
        when(castle.getSiege()).thenReturn(own);
        when(territoryWar.isTWInProgress()).thenReturn(war);

        assertThat(castles.isFoughtOver(castle)).isEqualTo(expected);
    }
}
