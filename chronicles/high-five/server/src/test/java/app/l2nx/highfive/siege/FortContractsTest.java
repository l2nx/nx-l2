/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.siege.FortContracts.Answer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

class FortContractsTest {
    private static final int SHANTY = 101;

    @ParameterizedTest(name = "stored {0}")
    @CsvSource({"0, NONE", "1, REFUSED", "2, SIGNED"})
    void answerOf_shouldTellWhatTheOwnerOfThisFortressHasSaid(int stored, Answer expected) {
        final Fort fortress = mock(Fort.class);
        when(fortress.getFortState()).thenReturn(stored);
        final FortManager fortresses = mock(FortManager.class);
        when(fortresses.getFortById(SHANTY)).thenReturn(fortress);

        try (MockedStatic<FortManager> managers = mockStatic(FortManager.class)) {
            managers.when(FortManager::getInstance).thenReturn(fortresses);

            assertThat(new FortContracts().answerOf(SHANTY)).isEqualTo(expected);
        }
    }
}
