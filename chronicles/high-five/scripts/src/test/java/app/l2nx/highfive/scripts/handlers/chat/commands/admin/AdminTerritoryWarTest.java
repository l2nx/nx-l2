/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.TerritoryWarManager;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
class AdminTerritoryWarTest {
    private static final Duration LENGTH = Duration.ofHours(2);

    private final TerritoryWarManager war = mock(TerritoryWarManager.class);
    private final Player master = mock(Player.class);
    private MockedStatic<TerritoryWarManager> wars;

    @BeforeEach
    void bindTheWar() {
        wars = mockStatic(TerritoryWarManager.class);
        wars.when(TerritoryWarManager::getInstance).thenReturn(war);
        when(war.getWarLength()).thenReturn(LENGTH);
    }

    @AfterEach
    void tearDown() {
        wars.close();
    }

    @Nested
    class TerritoryWarEnd {
        @Test
        void territoryWarEnd_shouldKeepTheDateAndSaySo_whenNoWarRuns() {
            new AdminTerritoryWar().onCommand("admin_territory_war_end", master);

            verify(war, never()).setTWStartTimeInMillis(anyLong());
            verify(master).sendSysMessage("No territory war is in progress.");
        }

        @Test
        void territoryWarEnd_shouldSetTheStartToTheLengthAgo_whenAWarRuns() {
            when(war.isTWInProgress()).thenReturn(true);

            new AdminTerritoryWar().onCommand("admin_territory_war_end", master);

            verify(war)
                    .setTWStartTimeInMillis(
                            ClockBridgeExtension.WALL_START.minus(LENGTH).toEpochMilli());
            verify(master, never()).sendSysMessage(anyString());
        }
    }
}
