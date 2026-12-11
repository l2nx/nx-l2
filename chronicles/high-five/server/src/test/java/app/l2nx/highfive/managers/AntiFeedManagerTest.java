/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.custom.DualboxCheckConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("DualboxCheckConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class AntiFeedManagerTest {
    private static final String IP = "10.0.0.1";

    private final AntiFeedManager manager = new AntiFeedManager();
    private final GameClient client = mock(GameClient.class);
    private Map<Integer, Integer> whitelist;

    @BeforeEach
    void setUp() {
        whitelist = DualboxCheckConfig.DUALBOX_CHECK_WHITELIST;
        DualboxCheckConfig.DUALBOX_CHECK_WHITELIST = new HashMap<>();
        when(client.getIp()).thenReturn(IP);
    }

    @AfterEach
    void tearDown() {
        DualboxCheckConfig.DUALBOX_CHECK_WHITELIST = whitelist;
    }

    @Nested
    class TryAddClient {
        @ParameterizedTest(name = "max {0}, whitelist allowance {1}")
        @CsvSource({"2, 0", "1, 1"})
        void tryAddClient_shouldCountUpToTheLimitPlusTheAllowance_andRejectAbove(int max, int allowance) {
            DualboxCheckConfig.DUALBOX_CHECK_WHITELIST.put(IP.hashCode(), allowance);

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                manager.registerEvent(AntiFeedManager.TVT_ID);
                return List.of(
                        manager.tryAddClient(AntiFeedManager.TVT_ID, client, max),
                        manager.tryAddClient(AntiFeedManager.TVT_ID, client, max),
                        manager.tryAddClient(AntiFeedManager.TVT_ID, client, max));
            });

            assertThat(actual).containsExactly(true, true, false);
        }
    }

    @Nested
    class RemoveClient {
        @Test
        void removeClient_shouldDecrementAndDropTheEntryAtZero() {
            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                manager.registerEvent(AntiFeedManager.TVT_ID);
                manager.tryAddClient(AntiFeedManager.TVT_ID, client, 2);
                manager.tryAddClient(AntiFeedManager.TVT_ID, client, 2);
                return List.of(
                        manager.removeClient(AntiFeedManager.TVT_ID, client),
                        manager.removeClient(AntiFeedManager.TVT_ID, client),
                        manager.removeClient(AntiFeedManager.TVT_ID, client),
                        manager.tryAddClient(AntiFeedManager.TVT_ID, client, 2),
                        manager.tryAddClient(AntiFeedManager.TVT_ID, client, 2));
            });

            assertThat(actual).containsExactly(true, false, false, true, true);
        }
    }

    @Nested
    class OnDisconnect {
        @Test
        void onDisconnect_shouldDecrementTheOlympiadCount_whenThePlayerIsRegistered() {
            final Player player = mock(Player.class);
            when(client.getPlayer()).thenReturn(player);
            final OlympiadManager olympiad = mock(OlympiadManager.class);
            when(olympiad.isRegistered(player)).thenReturn(true);

            try (MockedStatic<OlympiadManager> bridge = mockStatic(OlympiadManager.class)) {
                bridge.when(OlympiadManager::getInstance).thenReturn(olympiad);

                final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                    manager.registerEvent(AntiFeedManager.OLYMPIAD_ID);
                    manager.tryAddClient(AntiFeedManager.OLYMPIAD_ID, client, 2);
                    manager.tryAddClient(AntiFeedManager.OLYMPIAD_ID, client, 2);
                    manager.onDisconnect(client);
                    return List.of(
                            manager.tryAddClient(AntiFeedManager.OLYMPIAD_ID, client, 2),
                            manager.tryAddClient(AntiFeedManager.OLYMPIAD_ID, client, 2));
                });

                assertThat(actual).containsExactly(true, false);
            }
        }
    }
}
