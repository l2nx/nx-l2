/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.admin.AdminConfirmations;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.AdminCommandHandler;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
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
class DlgAnswerTest {
    @ParameterizedTest(name = "answers {0}, then {1}")
    @CsvSource({"1, 1, 1", "0, 1, 0"})
    void run_shouldRunTheAdminCommandOnce_whenTheFirstAnswerIsYes(int first, int second, int runs) {
        final Player player = mock(Player.class);
        final AdminCommandHandler commands = mock(AdminCommandHandler.class);

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<AdminCommandHandler> handlers = mockStatic(AdminCommandHandler.class)) {
                handlers.when(AdminCommandHandler::getInstance).thenReturn(commands);
                AdminConfirmations.ask(player, "admin_delete 5");
                answer(player, first);
                answer(player, second);
            }
        });

        verify(commands, times(runs)).onCommand(player, "admin_delete 5", false);
    }

    private static void answer(Player player, int answer) {
        final GameClient client = mock(GameClient.class);
        when(client.getPlayer()).thenReturn(player);
        final ByteBuf frame = Unpooled.buffer()
                .writeIntLE(SystemMessageId.S1_3.getId())
                .writeIntLE(answer)
                .writeIntLE(0);
        final DlgAnswer packet = new DlgAnswer();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
