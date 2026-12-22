/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.punishment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IPunishmentHandler;
import app.l2nx.highfive.handler.PunishmentHandler;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PunishmentTaskTest {
    private static final String MAC = "001A2B3C4D5E";

    @Nested
    class InForce {
        private final BackgroundQueries queries = mock(BackgroundQueries.class);
        private final PunishmentManager punishments = new PunishmentManager(null, null, null, queries, null, null);
        private final IPunishmentHandler handler = mock(IPunishmentHandler.class);
        private final PunishmentHandler handlers = mock(PunishmentHandler.class);

        @BeforeEach
        void handleJails() {
            when(handlers.getHandler(PunishmentType.JAIL)).thenReturn(handler);
        }

        @Test
        void startPunishment_shouldBeInForce_whenTheHandlerAsks() {
            final List<Boolean> seen = new ArrayList<>();
            doAnswer(_ -> seen.add(isJailed())).when(handler).onStart(any());
            doAnswer(_ -> seen.add(isJailed())).when(handler).onEnd(any());

            run(() -> {
                punishments.startPunishment(jail(0));
                punishments.stopPunishment(MAC, PunishmentAffect.HWID, PunishmentType.JAIL);
            });

            assertThat(seen).containsExactly(true, false);
        }

        @Test
        void startPunishment_shouldStayInForceAndEnd_whenTheHandlerFails() {
            doThrow(new IllegalStateException()).when(handler).onStart(any());
            doThrow(new IllegalStateException()).when(handler).onEnd(any());

            run(() -> {
                punishments.startPunishment(jail(0));
                assertThat(isJailed()).isTrue();
                punishments.stopPunishment(MAC, PunishmentAffect.HWID, PunishmentType.JAIL);
                assertThat(isJailed()).isFalse();
            });
        }

        @Test
        void expirePunishment_shouldLeaveTheOneThatReplacedIt() {
            run(() -> {
                final PunishmentTask first = jail(ClockBridge.wallMillis() + 60_000);
                punishments.startPunishment(first);
                punishments.startPunishment(jail(0));

                punishments.expirePunishment(first);

                assertThat(isJailed()).isTrue();
            });
            verify(handler, never()).onEnd(any());
        }

        @Test
        void startPunishment_shouldKeepTheLongerOne_andStoreNoSecondRow() {
            run(() -> {
                final PunishmentTask forever = jail(0);
                punishments.startPunishment(forever);

                punishments.startPunishment(jail(ClockBridge.wallMillis() + 60_000));
                punishments.startPunishment(jail(0));

                assertThat(inForce()).isSameAs(forever);
            });
            verify(queries, times(1)).runUntilCommitted(any(), any(), any(), any());
        }

        @Test
        void startPunishment_shouldTakeMinusOneForEver_likeTheAdminCommands() {
            run(() -> {
                punishments.startPunishment(jail(ClockBridge.wallMillis() + 60_000));

                assertThat(punishments.startPunishment(jail(-1))).isTrue();
                assertThat(inForce().getExpirationTime()).isZero();
            });
        }

        @Test
        void stopInMemory_shouldLeaveThePunishmentOfAnAdmin_whenTheEffectEnds() {
            run(() -> {
                final PunishmentTask ofAdmin = jail(ClockBridge.wallMillis() + 60_000);
                punishments.startPunishment(ofAdmin);

                punishments.startPunishment(ofEffect());
                punishments.stopInMemory(MAC, PunishmentAffect.HWID, PunishmentType.JAIL);

                assertThat(inForce()).isSameAs(ofAdmin);
            });
        }

        @Test
        void startPunishment_shouldTakeOverFromAnEffect_whenAnAdminPunishes() {
            run(() -> {
                punishments.startPunishment(ofEffect());
                punishments.startPunishment(jail(ClockBridge.wallMillis() + 60_000));
                punishments.stopInMemory(MAC, PunishmentAffect.HWID, PunishmentType.JAIL);

                assertThat(isJailed()).isTrue();
            });
        }

        private PunishmentTask inForce() {
            return punishments.getPunishment(MAC, PunishmentAffect.HWID, PunishmentType.JAIL);
        }

        private boolean isJailed() {
            return punishments.hasPunishment(MAC, PunishmentAffect.HWID, PunishmentType.JAIL);
        }

        private PunishmentTask jail(long expiration) {
            return new PunishmentTask(MAC, PunishmentAffect.HWID, PunishmentType.JAIL, expiration, null, "test");
        }

        private PunishmentTask ofEffect() {
            return PunishmentTask.inMemory(MAC, PunishmentAffect.HWID, PunishmentType.JAIL, null, "test");
        }

        private void run(Runnable body) {
            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<PunishmentHandler> registry = mockStatic(PunishmentHandler.class)) {
                    registry.when(PunishmentHandler::getInstance).thenReturn(handlers);
                    body.run();
                }
            });
        }
    }

    @Nested
    class OnlinePlayers {
        private final Player punished = player("2001:db8::1", MAC);
        private final Player neighbour = player("2001:db8::2", null);
        private final Player stranger = player("2001:db8:0:1::1", "FFFFFFFFFFFF");
        private final Player offlineTrader = mock(Player.class);

        @Test
        void onlinePlayers_shouldFindTheWholeNetwork_whenTheAddressIsIpv6() {
            assertThat(online("2001:db8::1", PunishmentAffect.IP)).containsExactly(punished, neighbour);
        }

        @Test
        void onlinePlayers_shouldPassByClientsWithoutHardware() {
            assertThat(online(MAC, PunishmentAffect.HWID)).containsExactly(punished);
        }

        @Test
        void forEachOnlinePlayer_shouldReachTheOthers_whenOneFails() {
            final List<Player> reached = new ArrayList<>();
            try (MockedStatic<World> world = mockStatic(World.class)) {
                world.when(World::getPlayers).thenReturn(List.of(punished, neighbour));

                PunishmentTask.inMemory("2001:db8::1", PunishmentAffect.IP, PunishmentType.BAN, null, "test")
                        .forEachOnlinePlayer(player -> {
                            if (player == punished) {
                                throw new IllegalStateException();
                            }
                            reached.add(player);
                        });
            }

            assertThat(reached).containsExactly(neighbour);
        }

        private List<Player> online(String key, PunishmentAffect affect) {
            when(offlineTrader.getIPAddress()).thenReturn("N/A");
            try (MockedStatic<World> world = mockStatic(World.class)) {
                world.when(World::getPlayers).thenReturn(List.of(punished, neighbour, stranger, offlineTrader));
                return PunishmentTask.inMemory(key, affect, PunishmentType.JAIL, null, "test")
                        .onlinePlayers();
            }
        }

        private static Player player(String address, String macAddress) {
            final Player player = mock(Player.class);
            final GameClient client = mock(GameClient.class);
            when(client.getMacAddress()).thenReturn(macAddress);
            when(player.getClient()).thenReturn(client);
            when(player.getIPAddress()).thenReturn(address);
            return player;
        }
    }
}
