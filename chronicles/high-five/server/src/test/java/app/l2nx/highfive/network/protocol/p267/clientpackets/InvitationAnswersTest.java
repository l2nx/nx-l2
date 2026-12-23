/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.duel.DuelChallenge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.request.PlayerRequest;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.RequestingPlayers;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Much can happen between an invitation and its answer: what allowed the first is asked again for the second. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class InvitationAnswersTest {

    private final RequestingPlayers players = new RequestingPlayers();
    private final Player inviter = players.enter("Alice");
    private final Player invited = players.enter("Bob");

    @AfterEach
    void leaveTheWorld() {
        players.close();
    }

    private void invite(PlayerRequest invitation) {
        WorldLoopExtension.runInPass(() -> PlayerRequests.ask(inviter, invited, invitation));
    }

    private boolean mayAskAgain(PlayerRequest request) {
        return WorldLoopExtension.callInPass(() -> PlayerRequests.ask(inviter, invited, request));
    }

    @ParameterizedTest(name = "{1} answered with {2}")
    @MethodSource
    void refusal_shouldKeepTheInviterFromAskingAgainAtOnce(PlayerRequest request, ClientPacket answer, Object[] body) {
        when(invited.getAppearance()).thenReturn(mock(PlayerAppearance.class));
        invite(request);

        Packets.send(invited, answer, body);

        assertThat(mayAskAgain(request)).isFalse();
        verify(inviter)
                .tell(ServerTextShown.builder(ServerText.DECLINED_JUST_NOW)
                        .text("Bob")
                        .build());
    }

    static Stream<Arguments> refusal_shouldKeepTheInviterFromAskingAgainAtOnce() {
        return Stream.of(
                answered(new DuelChallenge(false), new RequestDuelAnswerStart(), 0, 0, 0),
                answered(new DuelChallenge(true), new RequestDuelAnswerStart(), 0, 0, -1));
    }

    private static Arguments answered(PlayerRequest request, ClientPacket answer, Object... body) {
        return Arguments.of(request, Named.of(answer.getClass().getSimpleName(), answer), body);
    }
}
