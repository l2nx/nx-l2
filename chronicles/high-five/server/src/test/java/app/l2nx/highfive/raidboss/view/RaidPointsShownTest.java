/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.raidboss.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.RaidBossPointsManager;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class RaidPointsShownTest {
    private static final int PLAYER = 7;

    private final RaidBossPointsManager manager = mock(RaidBossPointsManager.class);
    private final Player player = mock(Player.class);

    private RaidPointsShown shown() {
        when(player.getObjectId()).thenReturn(PLAYER);
        try (MockedStatic<RaidBossPointsManager> holder = mockStatic(RaidBossPointsManager.class)) {
            holder.when(RaidBossPointsManager::getInstance).thenReturn(manager);
            return RaidPointsShown.of(player);
        }
    }

    @Test
    void of_shouldNameThePlaceThePointsAndTheBosses() {
        when(manager.calculateRanking(PLAYER)).thenReturn(2);
        when(manager.getPointsByOwnerId(PLAYER)).thenReturn(30);
        when(manager.getList(player)).thenReturn(Map.of(25_001, 30));

        assertThat(shown()).isEqualTo(new RaidPointsShown(2, 30, List.of(new RaidPointsShown.Boss(25_001, 30))));
    }

    @Test
    void of_shouldBeEmpty_forWhoKilledNone() {
        when(manager.getList(player)).thenReturn(null);

        assertThat(shown()).isEqualTo(new RaidPointsShown(0, 0, List.of()));
    }
}
