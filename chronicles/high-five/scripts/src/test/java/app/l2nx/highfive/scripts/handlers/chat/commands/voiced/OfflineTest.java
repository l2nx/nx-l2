/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.voiced;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.config.custom.OfflineTradeConfig;
import app.l2nx.highfive.data.sql.OfflineTraderTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.question.Questions;
import app.l2nx.highfive.trade.PrivateStores;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class OfflineTest {
    private boolean command;
    private boolean trade;

    @BeforeEach
    void allow() {
        command = OfflineTradeConfig.ENABLE_OFFLINE_COMMAND;
        trade = OfflineTradeConfig.OFFLINE_TRADE_ENABLE;
        OfflineTradeConfig.ENABLE_OFFLINE_COMMAND = true;
        OfflineTradeConfig.OFFLINE_TRADE_ENABLE = true;
    }

    @AfterEach
    void restore() {
        OfflineTradeConfig.ENABLE_OFFLINE_COMMAND = command;
        OfflineTradeConfig.OFFLINE_TRADE_ENABLE = trade;
    }

    @ParameterizedTest(name = "store still open {0}, feature still on {1}: {2}")
    @CsvSource({"true, true, 1", "false, true, 0", "true, false, 0"})
    void answer_shouldLeaveTheStoreBehind_onlyWhenThePlayerStillMay(boolean open, boolean enabled, int left) {
        final Player player = mock(Player.class);
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        when(player.canLogout()).thenReturn(true);
        final OfflineTraderTable traders = mock(OfflineTraderTable.class);
        when(traders.enteredOfflineMode(player)).thenReturn(true);

        try (MockedStatic<PrivateStores> stores = mockStatic(PrivateStores.class);
                MockedStatic<OlympiadManager> olympiad = mockStatic(OlympiadManager.class);
                MockedStatic<OfflineTraderTable> table = mockStatic(OfflineTraderTable.class)) {
            olympiad.when(OlympiadManager::getInstance).thenReturn(mock(OlympiadManager.class));
            table.when(OfflineTraderTable::getInstance).thenReturn(traders);
            stores.when(() -> PrivateStores.isOpen(player)).thenReturn(true);
            WorldLoopExtension.runInPass(() -> new Offline().onCommand("offline", player, null));

            stores.when(() -> PrivateStores.isOpen(player)).thenReturn(open);
            OfflineTradeConfig.ENABLE_OFFLINE_COMMAND = enabled;
            WorldLoopExtension.runInPass(() -> Questions.answer(player, 1, true));
        }

        verify(traders, times(left)).enteredOfflineMode(player);
    }
}
