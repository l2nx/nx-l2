/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.olympiad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.status.CreatureStatus;
import app.l2nx.highfive.partition.WorldLoopExtension;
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

    private final Player defaulted = player(GAME);
    private final Player opponent = player(GAME);

    private static Player player(int game) {
        final Player player = mock(Player.class);
        when(player.getOlympiadGameId()).thenReturn(game);
        StandIns.withVitals(player);
        when(player.getMaxHp()).thenReturn(100);
        return player;
    }

    private static Participant participant(int objectId, Player player) {
        final Participant participant = new Participant(objectId, 1);
        participant.setPlayer(player);
        return participant;
    }

    @Nested
    class PlayersStatusBack {
        private void endTheMatchOfWhomeverDefaulted() {
            WorldLoopExtension.runInPass(() -> {
                final Participant one = participant(1, defaulted);
                one.setDefaulted(true);
                new OlympiadGameNonClassed(GAME, new Participant[] {one, participant(2, opponent)}).playersStatusBack();
            });
        }

        @Test
        void playersStatusBack_shouldFreeBothOfTheMatch_whenOneHasDefaulted() {
            endTheMatchOfWhomeverDefaulted();

            for (Player player : new Player[] {defaulted, opponent}) {
                verify(player).setOlympiadGameId(-1);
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
            when(defaulted.getOlympiadGameId()).thenReturn(ANOTHER_GAME);

            endTheMatchOfWhomeverDefaulted();

            verify(defaulted, never()).setOlympiadGameId(-1);
        }
    }
}
