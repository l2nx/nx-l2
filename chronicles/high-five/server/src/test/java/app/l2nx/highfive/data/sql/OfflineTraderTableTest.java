/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.character.CharacterLoader;
import app.l2nx.highfive.character.OfflineStores;
import app.l2nx.highfive.character.PlayTimes;
import app.l2nx.highfive.character.StoredCharacter;
import app.l2nx.highfive.character.view.ServerClosed;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.custom.OfflineTradeConfig;
import app.l2nx.highfive.entity.PlayerLifecycles;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Postures;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.character.model.CharacterEntity;
import app.l2nx.highfive.repository.offline.OfflineTradeRepository;
import app.l2nx.highfive.repository.offline.model.OfflineTrade;
import app.l2nx.highfive.repository.offline.model.OfflineTradeItem;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.BuffSales.BuffOffer;
import app.l2nx.highfive.trade.PrivateStoreClosed;
import app.l2nx.highfive.trade.PrivateStores;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("OfflineTradeConfig")
class OfflineTraderTableTest {
    private static final long STARTED_AT = 1_760_000_000_000L;

    private final OfflineTradeRepository trades = mock(OfflineTradeRepository.class);
    private final CharacterLoader loader = mock(CharacterLoader.class);
    private final PunishmentManager punishments = mock(PunishmentManager.class);
    private final OfflineTraderTable table = new OfflineTraderTable(trades, loader, punishments);
    private final Player trader = WorldTestObjects.player(1);

    @Nested
    class RestoreOfflineTraders {
        @Test
        void restoreOfflineTraders_shouldLeaveOutABannedOne() {
            final IdentityRegistry registry =
                    new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
            new IdManager(registry);
            final UUID characterId = EntityIds.next();
            final UUID accountId = EntityIds.next();
            final CharacterEntity character = mock(CharacterEntity.class);
            when(character.accountId()).thenReturn(accountId);
            final StoredCharacter stored = mock(StoredCharacter.class);
            when(stored.characterId()).thenReturn(characterId);
            when(stored.character()).thenReturn(character);
            when(loader.read(characterId)).thenReturn(Optional.of(stored));
            when(trades.findAll())
                    .thenReturn(List.of(OfflineTrade.builder()
                            .characterId(characterId)
                            .startedAt(Instant.ofEpochMilli(STARTED_AT))
                            .storeType(PrivateStoreType.SELL)
                            .build()));
            when(punishments.isBanned(accountId, registry.handleOf(characterId)))
                    .thenReturn(true);

            WorldLoopExtension.runInPass(table::restoreOfflineTraders);

            verify(loader).read(characterId);
            verify(loader, never()).restore(any());
        }

        @Test
        void restoreOfflineTraders_shouldOpenTheSaleOfBuffsAgain() {
            new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
            final UUID characterId = EntityIds.next();
            final StoredCharacter stored = mock(StoredCharacter.class);
            when(stored.characterId()).thenReturn(characterId);
            when(stored.character()).thenReturn(mock(CharacterEntity.class));
            when(stored.offlineTradeItems())
                    .thenReturn(List.of(OfflineTradeItem.builder()
                            .id(OfflineTradeItem.Key.builder().targetId(1204).build())
                            .price(5_000)
                            .build()));
            when(loader.read(characterId)).thenReturn(Optional.of(stored));
            when(loader.restore(stored)).thenReturn(trader);
            when(trades.findAll())
                    .thenReturn(List.of(OfflineTrade.builder()
                            .characterId(characterId)
                            .startedAt(Instant.ofEpochMilli(STARTED_AT))
                            .storeType(PrivateStoreType.SELL_BUFFS)
                            .build()));

            final List<BuffOffer> actual = WorldLoopExtension.callInPass(() -> {
                PlayTimes.startWith(trader, 0, null);
                try (MockedStatic<PlayerLifecycles> lifecycles = mockStatic(PlayerLifecycles.class);
                        MockedStatic<Postures> _ = mockStatic(Postures.class)) {
                    lifecycles.when(PlayerLifecycles::current).thenReturn(mock(PlayerLifecycles.class));
                    table.restoreOfflineTraders();
                }
                return BuffSales.isOpen(trader) ? BuffSales.offersOf(trader) : List.of();
            });

            assertThat(actual).containsExactly(new BuffOffer(1204, 5_000));
        }
    }

    @Nested
    class PrivateStoreCloses {
        private final boolean disconnectFinished = OfflineTradeConfig.OFFLINE_DISCONNECT_FINISHED;

        @AfterEach
        void restoreConfig() {
            OfflineTradeConfig.OFFLINE_DISCONNECT_FINISHED = disconnectFinished;
        }

        @ParameterizedTest(name = "offline {0}, disconnects finished {1}: leaves {2}")
        @CsvSource({"true, true, true", "true, false, false", "false, true, false"})
        void on_shouldTakeOnlyAnOfflineTraderOutOfTheWorld(boolean offline, boolean enabled, boolean expected) {
            OfflineTradeConfig.OFFLINE_DISCONNECT_FINISHED = enabled;
            when(trader.isInOfflineMode()).thenReturn(offline);
            final Disconnection disconnection = mock(Disconnection.class);

            try (MockedStatic<Disconnection> disconnections = mockStatic(Disconnection.class)) {
                disconnections.when(() -> Disconnection.of(trader)).thenReturn(disconnection);
                WorldLoopExtension.runInPass(() -> table.on(new PrivateStoreClosed(trader)));
            }

            verify(disconnection, times(expected ? 1 : 0)).storeAndDelete();
        }
    }

    @Nested
    class EnteredOfflineMode {
        private final boolean tradeEnabled = OfflineTradeConfig.OFFLINE_TRADE_ENABLE;
        private final boolean craftEnabled = OfflineTradeConfig.OFFLINE_CRAFT_ENABLE;

        @AfterEach
        void restoreConfig() {
            OfflineTradeConfig.OFFLINE_TRADE_ENABLE = tradeEnabled;
            OfflineTradeConfig.OFFLINE_CRAFT_ENABLE = craftEnabled;
        }

        private static GameClient client() {
            final GameClient client = mock(GameClient.class);
            when(client.port()).thenReturn(mock(ClientPort.class));
            return client;
        }

        @ParameterizedTest(name = "{0}, trade {1}, craft {2}")
        @CsvSource({
            "SELL, true, false, true",
            "PACKAGE_SELL, false, true, false",
            "BUY, true, false, true",
            "MANUFACTURE, true, false, false",
            "MANUFACTURE, false, true, true"
        })
        void enteredOfflineMode_shouldAskTheSettingThatKeepsTheStore(
                PrivateStoreType kind, boolean trade, boolean craft, boolean expected) {
            OfflineTradeConfig.OFFLINE_TRADE_ENABLE = trade;
            OfflineTradeConfig.OFFLINE_CRAFT_ENABLE = craft;
            final GameClient client = client();
            when(trader.getClient()).thenReturn(client);

            final boolean actual;
            try (MockedStatic<OlympiadManager> olympiad = mockStatic(OlympiadManager.class)) {
                olympiad.when(OlympiadManager::getInstance).thenReturn(mock(OlympiadManager.class));
                actual = WorldLoopExtension.callInPass(() -> {
                    PlayTimes.startWith(trader, 0, null);
                    PrivateStores.open(trader, kind);
                    return table.enteredOfflineMode(trader);
                });
            }

            assertThat(actual).isEqualTo(expected);
        }

        @Test
        void enteredOfflineMode_shouldKeepTheStoreInMemory_withoutAWrite() {
            OfflineTradeConfig.OFFLINE_TRADE_ENABLE = true;
            WorldLoopExtension.runInPass(() -> OfflineStores.begin(trader, STARTED_AT));
            final GameClient client = client();
            doAnswer(invocation -> when(client.isDetached()).thenReturn(invocation.getArgument(0)))
                    .when(client)
                    .setDetached(anyBoolean());
            when(trader.getClient()).thenReturn(client);

            final boolean actual;
            try (MockedStatic<OlympiadManager> olympiad = mockStatic(OlympiadManager.class)) {
                olympiad.when(OlympiadManager::getInstance).thenReturn(mock(OlympiadManager.class));
                actual = WorldLoopExtension.callInPass(() -> {
                    PrivateStores.open(trader, PrivateStoreType.SELL);
                    return table.enteredOfflineMode(trader);
                });
            }

            assertThat(actual).isTrue();
            verifyNoInteractions(trades);
            verify(client.port()).emitAndClose(ServerClosed.INSTANCE);
        }

        @Test
        void enteredOfflineMode_shouldLeaveNothingInTheViewOfTheTrader() {
            OfflineTradeConfig.OFFLINE_TRADE_ENABLE = true;
            final GameClient client = client();
            when(trader.getClient()).thenReturn(client);
            when(trader.isSpawned()).thenReturn(true);
            final WorldObject neighbour = mock(WorldObject.class);
            when(neighbour.isSpawned()).thenReturn(true);
            when(neighbour.isVisibleFor(trader)).thenReturn(true);

            final List<Boolean> actual;
            try (MockedStatic<OlympiadManager> olympiad = mockStatic(OlympiadManager.class)) {
                olympiad.when(OlympiadManager::getInstance).thenReturn(mock(OlympiadManager.class));
                actual = WorldLoopExtension.callInPass(() -> {
                    PlayTimes.startWith(trader, 0, null);
                    PrivateStores.open(trader, PrivateStoreType.SELL);
                    WorldTestObjects.show(trader, neighbour);
                    final boolean before = trader.clientView().contains(neighbour);
                    table.enteredOfflineMode(trader);
                    return List.of(before, trader.clientView().contains(neighbour));
                });
            }

            assertThat(actual).containsExactly(true, false);
        }
    }
}
