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
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.creature.DoorRequestHolder;
import app.l2nx.highfive.entity.actor.holders.player.SummonRequestHolder;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.handler.AdminCommandHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Messages;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.time.Duration;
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
class DlgAnswerTest {
    private static final int SUMMONER = 268_439_090;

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

    /** The window of the client closes by itself after 30 seconds; the packet can come at any time. */
    @ParameterizedTest(name = "after {0} s, still allowed: {1}")
    @CsvSource({"29, true, 1", "31, true, 0", "1, false, 0"})
    void run_shouldSummon_onlyWhileTheOfferStands(int seconds, boolean allowed, int summoned) {
        final Player player = mock(Player.class);
        final Player summoner = mock(Player.class);
        when(summoner.getObjectId()).thenReturn(SUMMONER);
        when(summoner.getLocation()).thenReturn(new Location(1, 2, 3));
        final SummonRequestHolder offer =
                WorldLoopExtension.callInPass(() -> SummonRequestHolder.of(summoner, () -> allowed));
        when(player.removeScript(SummonRequestHolder.class)).thenReturn(offer);

        WorldLoopExtension.passAfter(Duration.ofSeconds(seconds));
        WorldLoopExtension.runInPass(
                () -> answer(player, MessageKey.C1_WISHES_TO_SUMMON_YOU_FROM_S2_DO_YOU_ACCEPT, 1, SUMMONER));

        verify(player, times(summoned)).teleToLocation(offer.place(), true);
    }

    @ParameterizedTest(name = "still allowed: {0}")
    @CsvSource({"true, 1", "false, 0"})
    void run_shouldOpenTheGate_onlyWhenThePlayerStillMay(boolean allowed, int opened) {
        final Player player = mock(Player.class);
        final Door gate = mock(Door.class);
        when(player.getTarget()).thenReturn(gate);
        when(player.removeScript(DoorRequestHolder.class)).thenReturn(new DoorRequestHolder(gate, () -> allowed));

        WorldLoopExtension.runInPass(() -> answer(player, MessageKey.WOULD_YOU_LIKE_TO_OPEN_THE_GATE, 1, 0));

        verify(gate, times(opened)).openMe();
    }

    private static void answer(Player player, int answer) {
        answer(player, MessageKey.S1_3, answer, 0);
    }

    private static void answer(Player player, MessageKey question, int answer, int requester) {
        final GameClient client = mock(GameClient.class);
        when(client.getPlayer()).thenReturn(player);
        final ByteBuf frame = Unpooled.buffer()
                .writeIntLE(P267Messages.id(question).getId())
                .writeIntLE(answer)
                .writeIntLE(requester);
        final DlgAnswer packet = new DlgAnswer();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
