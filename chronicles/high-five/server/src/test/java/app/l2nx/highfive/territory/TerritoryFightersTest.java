/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TerritoryFightersTest {
    @ParameterizedTest(name = "{1} of level {0}: {2}")
    @CsvSource({"39, GLADIATOR, false", "40, GLADIATOR, true", "85, WARRIOR, false"})
    void admit_shouldAskForLevel40AndTheSecondClass(int level, PlayerClass playerClass, boolean expected) {
        final Player player = mock(Player.class);
        when(player.getLevel()).thenReturn(level);
        when(player.getPlayerClass()).thenReturn(playerClass);

        assertThat(TerritoryFighters.admit(player)).isEqualTo(expected);
    }
}
