/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege.clanhalls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanHallSiegeEngineTest {
    private static final int HALL_ID = 35;

    private final SiegableHall hall = mock(SiegableHall.class);
    private MockedStatic<ScriptManager> scriptManager;
    private MockedStatic<CHSiegeManager> siegeManager;

    @BeforeEach
    void setUp() {
        scriptManager = mockStatic(ScriptManager.class);
        scriptManager.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
        final CHSiegeManager halls = mock(CHSiegeManager.class);
        when(halls.getSiegableHall(HALL_ID)).thenReturn(hall);
        siegeManager = mockStatic(CHSiegeManager.class);
        siegeManager.when(CHSiegeManager::getInstance).thenReturn(halls);
        when(hall.getName()).thenReturn("Bandit Stronghold");
    }

    @AfterEach
    void tearDown() {
        siegeManager.close();
        scriptManager.close();
    }

    @Nested
    class Construct {
        @ParameterizedTest
        @EnumSource(
                value = SiegeStatus.class,
                names = {"WAITING_BATTLE", "RUNNING"})
        void construct_shouldRefuseTheLoad_whenTheSiegeIsInProgress(SiegeStatus status) {
            when(hall.getSiegeStatus()).thenReturn(status);

            assertThatThrownBy(() -> WorldLoopExtension.callInPass(Engine::new))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Bandit Stronghold: clan hall siege in progress, reload after it ends");
        }

        @Test
        void construct_shouldLoad_whenTheHallIsRegistering() {
            when(hall.getSiegeStatus()).thenReturn(SiegeStatus.REGISTERING);

            assertThat(WorldLoopExtension.callInPass(Engine::new)).isNotNull();
        }
    }

    static class Engine extends ClanHallSiegeEngine {
        Engine() {
            super(HALL_ID);
        }

        @Override
        public Clan getWinner() {
            return null;
        }
    }
}
