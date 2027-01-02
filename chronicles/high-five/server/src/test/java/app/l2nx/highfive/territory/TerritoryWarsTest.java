/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.territory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class TerritoryWarsTest {
    private final TerritoryWarManager manager = mock(TerritoryWarManager.class);
    private final CastleManager castles = mock(CastleManager.class);
    private final Player player = mock(Player.class);
    private final TerritoryWars wars = new TerritoryWars(manager);

    @Test
    void rewardOf_shouldNameTheCastleAndTheBadges() {
        final Castle giran = mock(Castle.class);
        when(giran.getName()).thenReturn("Giran");
        when(castles.getCastleById(3)).thenReturn(giran);
        when(manager.calcReward(player)).thenReturn(new int[] {83, 12});

        try (MockedStatic<CastleManager> castleManager = mockStatic(CastleManager.class)) {
            castleManager.when(CastleManager::getInstance).thenReturn(castles);

            assertThat(wars.rewardOf(player)).isEqualTo(new WarReward(3, "Giran", 12));
        }
    }

    @Test
    void rewardOf_shouldBeNull_forWhoFoughtForNobody() {
        when(manager.calcReward(player)).thenReturn(new int[] {0, 0});

        assertThat(wars.rewardOf(player)).isNull();
    }
}
