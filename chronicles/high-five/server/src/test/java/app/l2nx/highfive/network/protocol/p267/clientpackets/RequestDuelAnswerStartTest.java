/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.RequestKind;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.DuelManager;
import app.l2nx.highfive.network.GameClient;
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
class RequestDuelAnswerStartTest {
    private final Player challenger = WorldTestObjects.player(1);
    private final Player challenged = WorldTestObjects.player(2);
    private final DuelManager duels = mock(DuelManager.class);

    @ParameterizedTest(name = "challenged to {0}, the answer says {1}")
    @CsvSource({"DUEL, 1, 0", "DUEL, 0, 0", "PARTY_DUEL, 0, 1", "PARTY_DUEL, 1, 1"})
    void run_shouldStartTheDuelOfTheChallenge_whateverTheAnswerSays(RequestKind challenge, int answered, int started) {
        lead(challenger, true);
        lead(challenged, true);

        accept(challenge, answered);

        verify(duels).addDuel(challenger, challenged, started);
    }

    @ParameterizedTest(name = "in a party {0}, its leader {1}")
    @CsvSource({"false, false", "true, false"})
    void run_shouldStartNothing_whenTheChallengedLeadsNoPartyAnyMore(boolean inParty, boolean leads) {
        lead(challenger, true);
        if (inParty) {
            lead(challenged, leads);
        }

        accept(RequestKind.PARTY_DUEL, 1);

        verify(duels, never()).addDuel(any(), any(), anyInt());
    }

    private static void lead(Player player, boolean leads) {
        final Party party = mock(Party.class);
        when(party.isLeader(player)).thenReturn(leads);
        when(player.getParty()).thenReturn(party);
    }

    private void accept(RequestKind challenge, int answered) {
        when(challenged.getActiveRequester(challenge)).thenReturn(challenger);
        final GameClient client = mock(GameClient.class);
        when(client.getPlayer()).thenReturn(challenged);
        final ByteBuf frame =
                Unpooled.buffer().writeIntLE(answered).writeIntLE(0).writeIntLE(1);
        final RequestDuelAnswerStart packet = new RequestDuelAnswerStart();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }

        try (MockedStatic<DuelManager> manager = mockStatic(DuelManager.class)) {
            manager.when(DuelManager::getInstance).thenReturn(duels);
            WorldLoopExtension.runInPass(packet::run);
        }
    }
}
