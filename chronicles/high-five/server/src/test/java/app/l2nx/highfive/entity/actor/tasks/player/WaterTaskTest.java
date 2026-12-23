/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.tasks.player;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class WaterTaskTest {
    @ParameterizedTest(name = "teleporting {0}: {1} times")
    @CsvSource({"false, 1", "true, 0"})
    void run_shouldDrownNobody_whoIsBetweenTwoPlaces(boolean teleporting, int hurt) {
        final Player player = mock(Player.class);
        when(player.isTeleporting()).thenReturn(teleporting);

        new WaterTask(player).run();

        verify(player, times(hurt)).reduceCurrentHp(anyDouble(), any(), anyBoolean(), anyBoolean(), any());
    }
}
