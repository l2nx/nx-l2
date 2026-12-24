/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.sevensigns.command.ShowSevenSigns.Page;
import app.l2nx.highfive.sevensigns.view.SealForecastShown;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

class ShowSevenSignsHandlerTest {
    @ParameterizedTest(name = "results {0}, validation {1}: {2}")
    @CsvSource({"false, false, true", "true, false, false", "false, true, false"})
    void handle_shouldForetell_onlyWhileTheSealsAreNotGiven(boolean results, boolean validation, boolean told) {
        final Player player = mock(Player.class);
        final SevenSigns signs = mock(SevenSigns.class);
        when(signs.isCompResultsPeriod()).thenReturn(results);
        when(signs.isSealValidationPeriod()).thenReturn(validation);

        try (MockedStatic<SevenSigns> holder = mockStatic(SevenSigns.class)) {
            holder.when(SevenSigns::getInstance).thenReturn(signs);
            new ShowSevenSignsHandler().handle(player, new ShowSevenSigns(Page.FORECAST));
        }

        verify(player, times(told ? 1 : 0)).tell(any(SealForecastShown.class));
    }
}
