/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import org.junit.jupiter.api.AfterEach;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BlockCheckerPacketsTest {
    private static final int ARENA = 0;
    private static final int RED = 0;
    private static final int BLUE = 1;

    private final Player red = WorldTestObjects.player(1);
    private final Player blue = WorldTestObjects.player(2);
    private final Player outsider = WorldTestObjects.player(3);

    @BeforeEach
    void openTheQueue() {
        WorldLoopExtension.runInPass(() -> {
            final HandysBlockCheckerManager arenas = HandysBlockCheckerManager.getInstance();
            arenas.startUpParticipantsQueue();
            arenas.getHolder(ARENA).addPlayer(red, RED);
            arenas.getHolder(ARENA).addPlayer(blue, BLUE);
        });
    }

    @AfterEach
    void closeTheQueue() {
        WorldLoopExtension.runInPass(() -> {
            HandysBlockCheckerManager.getInstance().setArenaFree(ARENA);
            HandysBlockCheckerManager.getInstance().clearPaticipantQueueByArenaId(ARENA);
        });
    }

    @Test
    void run_shouldCountNoVote_whileTheMatchRuns() {
        WorldLoopExtension.runInPass(() -> HandysBlockCheckerManager.getInstance().setArenaBeingUsed(ARENA));

        send(red, new RequestExCubeGameReadyAnswer(), ARENA, 1);

        assertThat(votes()).isZero();
    }

    @Test
    void run_shouldChangeTheTeam_onlyOfAParticipant() {
        send(outsider, new RequestExCubeGameChangeTeam(), ARENA, RED);
        assertThat(teamOf(outsider)).isEqualTo(-1);

        send(red, new RequestExCubeGameChangeTeam(), ARENA, BLUE);
        assertThat(teamOf(red)).isEqualTo(BLUE);
    }

    /** Two of two have to agree: more than a half starts the match. */
    @Test
    void run_shouldCountEachParticipantOnce() {
        send(outsider, new RequestExCubeGameReadyAnswer(), ARENA, 1);
        send(outsider, new RequestExCubeGameReadyAnswer(), ARENA, 1);
        send(red, new RequestExCubeGameReadyAnswer(), ARENA, 1);
        send(red, new RequestExCubeGameReadyAnswer(), ARENA, 1);
        assertThat(votes()).isEqualTo(1);
    }

    @ParameterizedTest(name = "arena {0}")
    @CsvSource({"-1", "4"})
    void run_shouldIgnoreAnArenaThatDoesNotExist(int arena) {
        send(red, new RequestExCubeGameReadyAnswer(), arena, 1);
        send(red, new RequestExCubeGameChangeTeam(), arena, BLUE);

        assertThat(votes()).isZero();
        assertThat(teamOf(red)).isEqualTo(RED);
    }

    private static int votes() {
        return WorldLoopExtension.callInPass(
                () -> HandysBlockCheckerManager.getInstance().votes(ARENA));
    }

    private static int teamOf(Player player) {
        return WorldLoopExtension.callInPass(
                () -> HandysBlockCheckerManager.getInstance().getHolder(ARENA).getPlayerTeam(player));
    }

    private static void send(Player player, ClientPacket packet, int arena, int argument) {
        final GameClient client = mock(GameClient.class);
        when(client.getPlayer()).thenReturn(player);
        // The client numbers the arenas from -1.
        final ByteBuf frame = Unpooled.buffer().writeIntLE(arena - 1).writeIntLE(argument);
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        WorldLoopExtension.runInPass(packet::run);
    }
}
