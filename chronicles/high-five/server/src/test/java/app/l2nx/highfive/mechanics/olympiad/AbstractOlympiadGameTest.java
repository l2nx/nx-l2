/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.olympiad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.status.CreatureStatus;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AbstractOlympiadGameTest {
    private static final int GAME = 7;
    private static final int ANOTHER_GAME = 8;

    private final Player defaulted = player();
    private final Player opponent = player();

    private static Player player() {
        final Player player = mock(Player.class);
        StandIns.withVitals(player);
        when(player.getMaxHp()).thenReturn(100);
        return player;
    }

    private static int matchOf(Player player) {
        return WorldLoopExtension.callInPass(() -> OlympiadMatches.idOf(player));
    }

    private static Participant participant(int objectId, Player player) {
        final Participant participant = new Participant(objectId, 1);
        participant.setPlayer(player);
        return participant;
    }

    @Nested
    class Tell {
        @Test
        void tell_shouldReachBothTeamsWithOneMessage_andPassByWhoeverIsGone() {
            final List<Player> there = List.of(fighter(1), fighter(2), fighter(3), fighter(4), fighter(5));
            WorldLoopExtension.runInPass(() -> {
                final Participant gone = participant(268_435_999, null);
                new OlympiadGameTeams(
                                GAME,
                                new Participant[] {
                                    participant(1, there.get(0)),
                                    participant(2, there.get(1)),
                                    participant(3, there.get(2))
                                },
                                new Participant[] {participant(4, there.get(3)), participant(5, there.get(4)), gone})
                        .tell(MessageShown.of(MessageKey.THERE_IS_NO_VICTOR_THE_MATCH_ENDS_IN_A_TIE));
            });

            for (Player player : there) {
                verify(player.getPort()).emitShared(any());
                verify(player, never()).tell(any(ViewEvent.class));
            }
        }

        private Player fighter(int objectId) {
            final Player player = player(GAME);
            when(player.getObjectId()).thenReturn(objectId);
            when(player.isOnline()).thenReturn(true);
            final ClientPort port = mock(ClientPort.class);
            when(player.getPort()).thenReturn(port);
            return player;
        }
    }

    @Nested
    class PlayersStatusBack {
        private void endTheMatchOfWhomeverDefaulted() {
            endTheMatchOfWhomeverDefaulted(GAME);
        }

        /** @param now the match whoever defaulted is in when this one ends */
        private void endTheMatchOfWhomeverDefaulted(int now) {
            WorldLoopExtension.runInPass(() -> {
                final Participant one = participant(1, defaulted);
                one.setDefaulted(true);
                final OlympiadGameNonClassed game =
                        new OlympiadGameNonClassed(GAME, new Participant[] {one, participant(2, opponent)});
                OlympiadMatches.take(defaulted, now);
                game.playersStatusBack();
            });
        }

        @Test
        void playersStatusBack_shouldFreeBothOfTheMatch_whenOneHasDefaulted() {
            endTheMatchOfWhomeverDefaulted();

            for (Player player : new Player[] {defaulted, opponent}) {
                assertThat(matchOf(player)).isEqualTo(OlympiadMatches.NONE);
            }
        }

        /** It may be dead or somewhere in the open world: the match gives it nothing. */
        @Test
        void playersStatusBack_shouldNotHealWhoeverDefaulted() {
            endTheMatchOfWhomeverDefaulted();

            verify(defaulted, never()).broadcastStatusUpdate();
            verify(opponent, atLeastOnce()).broadcastStatusUpdate();
        }

        /** The timer stops with the last point that comes back, and at full HP none does. */
        @Test
        void playersStatusBack_shouldStartNoRegeneration_forWhomItHasHealed() {
            final CreatureStatus status = opponent.getStatus();

            endTheMatchOfWhomeverDefaulted();

            assertThat(WorldLoopExtension.<Double>callInPass(
                            () -> opponent.vitals().hp()))
                    .isEqualTo(100);
            verify(status, never()).startHpMpRegeneration();
        }

        @Test
        void playersStatusBack_shouldLeaveWhoeverDefaultedAlone_whenItIsInAnotherMatchByNow() {
            endTheMatchOfWhomeverDefaulted(ANOTHER_GAME);

            assertThat(matchOf(defaulted)).isEqualTo(ANOTHER_GAME);
        }
    }
}
