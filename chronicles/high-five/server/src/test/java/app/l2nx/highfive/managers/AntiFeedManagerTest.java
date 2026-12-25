/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.character.AddressAllowance;
import app.l2nx.highfive.character.PlayersPerAddressSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.PvpConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GameSettings.PLAYERS_PER_ADDRESS")
@ResourceLock(WorldLoopExtension.LOCK)
class AntiFeedManagerTest {
    private static final String IP = "10.0.0.1";

    private final AntiFeedManager manager = new AntiFeedManager();
    private final GameClient client = mock(GameClient.class);
    private final ChangedSetting<PlayersPerAddressSettings> addresses =
            ChangedSetting.of(GameSettings.PLAYERS_PER_ADDRESS, allowing(List.of()));

    @BeforeEach
    void setUp() {
        when(client.getIp()).thenReturn(IP);
    }

    @AfterEach
    void tearDown() {
        addresses.close();
    }

    private static PlayersPerAddressSettings allowing(List<AddressAllowance> allowlist) {
        return new PlayersPerAddressSettings(0, 0, 0, 0, 0, false, allowlist);
    }

    private static GameClient clientAt(String address) {
        final GameClient client = mock(GameClient.class);
        when(client.getIp()).thenReturn(address);
        return client;
    }

    private static Player player(int handle, GameClient client) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(handle);
        when(player.getClient()).thenReturn(client);
        return player;
    }

    private boolean add(int event, int handle, int max) {
        return manager.tryAddPlayer(event, player(handle, client), max);
    }

    @Nested
    class TryAddPlayer {
        @ParameterizedTest(name = "max {0}, allowance {1}: {2}")
        @CsvSource({"2, , 2", "1, 1, 2", "1, 0, 3"})
        void tryAddPlayer_shouldFillThePlacesOfTheAddress_andRejectAbove(int max, Integer allowance, int expected) {
            if (allowance != null) {
                addresses.to(allowing(List.of(new AddressAllowance(IP, allowance))));
            }

            final long actual = WorldLoopExtension.callInPass(() -> {
                manager.registerEvent(AntiFeedManager.TVT_ID);
                return IntStream.rangeClosed(1, 3)
                        .filter(handle -> add(AntiFeedManager.TVT_ID, handle, max))
                        .count();
            });

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void tryAddPlayer_shouldTakeNoSecondPlace_forWhoeverHasOne() {
            WorldLoopExtension.runInPass(() -> {
                manager.registerEvent(AntiFeedManager.TVT_ID);

                assertThat(add(AntiFeedManager.TVT_ID, 1, 2)).isTrue();
                assertThat(add(AntiFeedManager.TVT_ID, 1, 2)).isTrue();
                assertThat(add(AntiFeedManager.TVT_ID, 2, 2)).isTrue();
                assertThat(add(AntiFeedManager.TVT_ID, 3, 2)).isFalse();
            });
        }
    }

    @Nested
    class RemovePlayer {
        @Test
        void removePlayer_shouldGiveBackThePlaceOfThatPlayer_once() {
            WorldLoopExtension.runInPass(() -> {
                manager.registerEvent(AntiFeedManager.TVT_ID);
                add(AntiFeedManager.TVT_ID, 1, 2);
                add(AntiFeedManager.TVT_ID, 2, 2);

                manager.removePlayer(AntiFeedManager.TVT_ID, player(1, client));
                manager.removePlayer(AntiFeedManager.TVT_ID, player(1, client));

                assertThat(add(AntiFeedManager.TVT_ID, 3, 2)).isTrue();
                assertThat(add(AntiFeedManager.TVT_ID, 4, 2)).isFalse();
            });
        }

        @Test
        void removePlayer_shouldFreeTheAddressItCameFrom_whenItHasAnotherByNow() {
            WorldLoopExtension.runInPass(() -> {
                manager.registerEvent(AntiFeedManager.TVT_ID);
                add(AntiFeedManager.TVT_ID, 1, 1);

                manager.removePlayer(AntiFeedManager.TVT_ID, player(1, clientAt("10.0.0.2")));

                assertThat(add(AntiFeedManager.TVT_ID, 2, 1)).isTrue();
            });
        }
    }

    @Nested
    class OnDisconnect {
        @Test
        void onDisconnect_shouldFreeAllPlaces_butTheOneOfTheOlympiad() {
            WorldLoopExtension.runInPass(() -> {
                List.of(AntiFeedManager.GAME_ID, AntiFeedManager.L2EVENT_ID, AntiFeedManager.OLYMPIAD_ID)
                        .forEach(manager::registerEvent);
                manager.tryAddClient(AntiFeedManager.GAME_ID, client, 1);
                add(AntiFeedManager.L2EVENT_ID, 1, 1);
                add(AntiFeedManager.OLYMPIAD_ID, 1, 1);

                manager.onDisconnect(client, player(1, client));

                assertThat(manager.tryAddClient(AntiFeedManager.GAME_ID, clientAt(IP), 1))
                        .isTrue();
                assertThat(add(AntiFeedManager.L2EVENT_ID, 2, 1)).isTrue();
                assertThat(add(AntiFeedManager.OLYMPIAD_ID, 2, 1)).isFalse();
            });
        }

        /** It took its place when a character was chosen, which then could not enter. */
        @Test
        void onDisconnect_shouldFreeThePlaceOfAConnection_thatHasNoCharacter() {
            WorldLoopExtension.runInPass(() -> {
                manager.registerEvent(AntiFeedManager.GAME_ID);
                manager.tryAddClient(AntiFeedManager.GAME_ID, client, 1);

                manager.onDisconnect(client, null);

                assertThat(manager.tryAddClient(AntiFeedManager.GAME_ID, clientAt(IP), 1))
                        .isTrue();
            });
        }
    }

    @Nested
    class SetLastDeathTime {
        private final boolean enabled = PvpConfig.ANTIFEED_ENABLE;
        private final int interval = PvpConfig.ANTIFEED_INTERVAL;

        @BeforeEach
        void aMinute() {
            PvpConfig.ANTIFEED_ENABLE = true;
            PvpConfig.ANTIFEED_INTERVAL = 60_000;
        }

        @AfterEach
        void restore() {
            PvpConfig.ANTIFEED_ENABLE = enabled;
            PvpConfig.ANTIFEED_INTERVAL = interval;
        }

        @Test
        void setLastDeathTime_shouldForgetWhoeverDiedTooLongAgoToMatter() {
            WorldLoopExtension.runInPass(() -> {
                manager.setLastDeathTime(1);
                manager.setLastDeathTime(2);
            });
            WorldLoopExtension.passAfter(Duration.ofSeconds(30));
            WorldLoopExtension.runInPass(() -> manager.setLastDeathTime(1));
            WorldLoopExtension.passAfter(Duration.ofSeconds(30));

            WorldLoopExtension.runInPass(() -> manager.setLastDeathTime(3));

            assertThat(manager.recentDeaths()).containsExactly(1, 3);
        }
    }
}
