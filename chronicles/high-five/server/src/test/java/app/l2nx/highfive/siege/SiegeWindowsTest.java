/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.managers.FortSiegeManager;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.FortSpawnHolder;
import app.l2nx.highfive.siege.view.FortressSiegeShown;
import java.util.Collections;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

class SiegeWindowsTest {
    private static final int FORTRESS = 101;

    /** A big fortress counts its control room as taken from the beginning. */
    @ParameterizedTest(name = "{0} commanders, {1} alive: {2} barracks taken")
    @CsvSource({"3, 3, 0", "3, 1, 2", "3, 0, 3", "4, 4, 1", "4, 0, 5", "0, 0,"})
    void of_shouldCountTheBarracksOfAFortress_whoseCommandersAreDead(int commanders, int alive, Integer taken) {
        final FortSiege siege = mock(FortSiege.class);
        when(siege.getCommanderCount()).thenReturn(alive);
        final Fort fortress = mock(Fort.class);
        when(fortress.getResidenceId()).thenReturn(FORTRESS);
        when(fortress.getFortSize()).thenReturn(5);
        when(fortress.getSiege()).thenReturn(siege);
        final FortSiegeManager sieges = mock(FortSiegeManager.class);
        when(sieges.getCommanderSpawnList(FORTRESS))
                .thenReturn(Collections.nCopies(commanders, mock(FortSpawnHolder.class)));

        try (MockedStatic<FortSiegeManager> managers = mockStatic(FortSiegeManager.class)) {
            managers.when(FortSiegeManager::getInstance).thenReturn(sieges);
            assertThat(SiegeWindows.of(fortress)).isEqualTo(new FortressSiegeShown(FORTRESS, 5, taken));
        }
    }
}
