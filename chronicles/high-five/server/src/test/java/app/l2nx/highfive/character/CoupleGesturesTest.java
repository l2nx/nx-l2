/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.ai.NextAction;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.character.view.CoupleGestureAsked;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.movement.view.Turned;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.RequestingPlayers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CoupleGesturesTest {
    private static final int HIGH_FIVE = 17;

    private final RequestingPlayers players = new RequestingPlayers();
    private Player alice;
    private Player bob;

    @BeforeEach
    void twoPlayersFaceEachOther() {
        alice = player("Alice");
        bob = player("Bob");
        when(alice.getTarget()).thenReturn(bob);
        standApart(50);
    }

    @AfterEach
    void leaveTheWorld() {
        players.close();
    }

    private Player player(String name) {
        final Player player = players.enter(name);
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn(name);
        when(player.getAppearance()).thenReturn(appearance);
        final PlayerAI ai = mock(PlayerAI.class);
        when(ai.getIntention()).thenReturn(Intention.IDLE);
        when(player.getAI()).thenReturn(ai);
        return player;
    }

    private void standApart(int distance) {
        when(alice.calculateDistance2D(bob)).thenReturn((double) distance);
        when(bob.calculateDistance2D(alice)).thenReturn((double) distance);
    }

    private void asks() {
        WorldLoopExtension.runInPass(() -> CoupleGestures.ask(alice, HIGH_FIVE));
    }

    private void answers(CoupleAnswer answer) {
        WorldLoopExtension.runInPass(() -> CoupleGestures.answer(bob, answer));
    }

    private boolean isBusy(Player player) {
        return WorldLoopExtension.callInPass(() -> PlayerRequests.isOpen(player));
    }

    @Test
    void ask_shouldPutTheQuestionToThePartner() {
        asks();

        verify(bob).tell(new CoupleGestureAsked(alice.getObjectId(), HIGH_FIVE));
        verify(alice)
                .tell(MessageShown.builder(MessageKey.YOU_HAVE_REQUESTED_A_COUPLE_ACTION_WITH_C1)
                        .player("Bob")
                        .build());
    }

    @ParameterizedTest
    @ValueSource(ints = {14, 126})
    void ask_shouldRefuse_whenThePartnerIsTooNearOrTooFar(int distance) {
        standApart(distance);

        asks();

        assertThat(isBusy(alice)).isFalse();
        verify(bob, never()).tell(any(CoupleGestureAsked.class));
        verify(alice)
                .tell(
                        MessageKey
                                .THE_REQUEST_CANNOT_BE_COMPLETED_BECAUSE_THE_TARGET_DOES_NOT_MEET_LOCATION_REQUIREMENTS);
    }

    @Test
    void ask_shouldTellTheAskingPlayer_whatKeepsThePartner() {
        WorldLoopExtension.runInPass(() -> Karma.set(bob, 1));

        asks();

        assertThat(isBusy(bob)).isFalse();
        verify(alice)
                .tell(MessageShown.builder(
                                MessageKey.C1_IS_IN_A_CHAOTIC_STATE_AND_CANNOT_BE_REQUESTED_FOR_A_COUPLE_ACTION)
                        .player("Bob")
                        .build());
    }

    // Or both would wait for an answer to a question nobody has seen.
    @Test
    void ask_shouldKeepNobodyBusy_untilTheWalkingPlayerArrives() {
        when(alice.isMoving()).thenReturn(true);

        asks();

        assertThat(isBusy(alice) || isBusy(bob)).isFalse();
        verify(bob, never()).tell(any(CoupleGestureAsked.class));

        final ArgumentCaptor<NextAction> later = ArgumentCaptor.forClass(NextAction.class);
        verify(alice.getAI()).setNextAction(later.capture());
        WorldLoopExtension.runInPass(() -> later.getValue().doAction());

        verify(bob).tell(new CoupleGestureAsked(alice.getObjectId(), HIGH_FIVE));
        assertThat(isBusy(alice) && isBusy(bob)).isTrue();
    }

    @Test
    void answer_shouldTurnBothAndShowTheGesture() {
        asks();
        try (MockedStatic<Replication> shown = mockStatic(Replication.class)) {
            answers(CoupleAnswer.ACCEPTED);

            for (Player one : new Player[] {alice, bob}) {
                shown.verify(() -> Replication.emit(eq(one), any(Turned.class)));
                shown.verify(() -> Replication.emit(one, GestureShown.of(one, HIGH_FIVE)));
            }
        }
        assertThat(isBusy(alice) || isBusy(bob)).isFalse();
    }

    @Test
    void answer_shouldFreeBoth_whenThePartnerDeclines() {
        asks();

        answers(CoupleAnswer.DECLINED);

        verify(alice).tell(MessageKey.THE_COUPLE_ACTION_WAS_DENIED);
        assertThat(isBusy(alice) || isBusy(bob)).isFalse();

        asks();
        assertThat(isBusy(bob)).as("asked again at once").isFalse();
    }

    @Test
    void answer_shouldDoNothing_whenNobodyAsked() {
        answers(CoupleAnswer.ACCEPTED);

        verify(alice, never()).tell(any(MessageKey.class));
    }
}
