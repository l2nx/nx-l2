/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.character.CharacterLoader;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.custom.OfflineTradeConfig;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.holders.TradeList;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.offline.OfflineTradeRepository;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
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
@ResourceLock("OfflineTradeConfig")
class OfflineTraderTableTest {
    private static final long STARTED_AT = 1_760_000_000_000L;

    private final OfflineTradeRepository trades = mock(OfflineTradeRepository.class);
    private final OfflineTraderTable table = new OfflineTraderTable(trades, mock(CharacterLoader.class));
    private final Player trader = WorldTestObjects.player(1);

    @Nested
    class EnteredOfflineMode {
        private final boolean tradeEnabled = OfflineTradeConfig.OFFLINE_TRADE_ENABLE;

        @AfterEach
        void restoreConfig() {
            OfflineTradeConfig.OFFLINE_TRADE_ENABLE = tradeEnabled;
        }

        @Test
        void enteredOfflineMode_shouldKeepTheStoreInMemory_withoutAWrite() {
            OfflineTradeConfig.OFFLINE_TRADE_ENABLE = true;
            final TradeList sellList = mock(TradeList.class);
            when(trader.getPrivateStoreType()).thenReturn(PrivateStoreType.SELL);
            when(trader.getSellList()).thenReturn(sellList);
            when(sellList.getTitle()).thenReturn("Swords");
            when(trader.getOfflineStartTime()).thenReturn(STARTED_AT);
            final GameClient client = mock(GameClient.class);
            doAnswer(invocation -> when(client.isDetached()).thenReturn(invocation.getArgument(0)))
                    .when(client)
                    .setDetached(anyBoolean());
            when(trader.getClient()).thenReturn(client);

            final boolean actual;
            try (MockedStatic<OlympiadManager> olympiad = mockStatic(OlympiadManager.class)) {
                olympiad.when(OlympiadManager::getInstance).thenReturn(mock(OlympiadManager.class));
                actual = WorldLoopExtension.callInPass(() -> table.enteredOfflineMode(trader));
            }

            assertThat(actual).isTrue();
            verifyNoInteractions(trades);
        }

        @Test
        void enteredOfflineMode_shouldLeaveNothingInTheViewOfTheTrader() {
            OfflineTradeConfig.OFFLINE_TRADE_ENABLE = true;
            when(trader.getPrivateStoreType()).thenReturn(PrivateStoreType.SELL);
            when(trader.getSellList()).thenReturn(mock(TradeList.class));
            when(trader.getClient()).thenReturn(mock(GameClient.class));
            when(trader.isSpawned()).thenReturn(true);
            final WorldObject neighbour = mock(WorldObject.class);
            when(neighbour.isSpawned()).thenReturn(true);
            when(neighbour.isVisibleFor(trader)).thenReturn(true);

            final List<Boolean> actual;
            try (MockedStatic<OlympiadManager> olympiad = mockStatic(OlympiadManager.class)) {
                olympiad.when(OlympiadManager::getInstance).thenReturn(mock(OlympiadManager.class));
                actual = WorldLoopExtension.callInPass(() -> {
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
