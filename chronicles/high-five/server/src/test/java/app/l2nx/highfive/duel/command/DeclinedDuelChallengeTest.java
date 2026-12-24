/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.duel.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.duel.DuelAnswer;
import app.l2nx.highfive.duel.DuelChallenge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.request.PlayerRequest;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.RequestingPlayers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DeclinedDuelChallengeTest {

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

    @ParameterizedTest(name = "party duel {0}, answered with {1}")
    @CsvSource({"false, DECLINED", "true, REFUSES_ALL"})
    void handle_shouldKeepTheChallengerFromAskingAgainAtOnce(boolean party, DuelAnswer answer) {
        when(invited.getAppearance()).thenReturn(mock(PlayerAppearance.class));
        final DuelChallenge challenge = new DuelChallenge(party);
        invite(challenge);

        WorldLoopExtension.runInPass(
                () -> new AnswerDuelChallengeHandler().handle(invited, new AnswerDuelChallenge(answer)));

        assertThat(mayAskAgain(challenge)).isFalse();
        verify(inviter)
                .tell(ServerTextShown.builder(ServerText.DECLINED_JUST_NOW)
                        .text("Bob")
                        .build());
    }
}
