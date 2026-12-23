/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.olympiad;

import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.custom.DualboxCheckConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.status.PlayerStatus;
import app.l2nx.highfive.managers.AntiFeedManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("DualboxCheckConfig")
class AbstractOlympiadGameTest {
    private static final int GAME = 7;
    private static final int ANOTHER_GAME = 8;

    private final int participantsPerAddress = DualboxCheckConfig.DUALBOX_CHECK_MAX_OLYMPIAD_PARTICIPANTS_PER_IP;
    private final AntiFeedManager addresses = mock(AntiFeedManager.class);
    private MockedStatic<AntiFeedManager> bridge;
    private final Player defaulted = player(GAME);
    private final Player opponent = player(GAME);

    private static Player player(int game) {
        final Player player = mock(Player.class);
        when(player.getOlympiadGameId()).thenReturn(game);
        when(player.getStatus()).thenReturn(mock(PlayerStatus.class));
        return player;
    }

    private static Participant participant(int objectId, Player player) {
        final Participant participant = new Participant(objectId, 1);
        participant.setPlayer(player);
        return participant;
    }

    @BeforeEach
    void limitTheAddress() {
        DualboxCheckConfig.DUALBOX_CHECK_MAX_OLYMPIAD_PARTICIPANTS_PER_IP = 1;
        bridge = mockStatic(AntiFeedManager.class);
        bridge.when(AntiFeedManager::getInstance).thenReturn(addresses);
    }

    @AfterEach
    void restore() {
        bridge.close();
        DualboxCheckConfig.DUALBOX_CHECK_MAX_OLYMPIAD_PARTICIPANTS_PER_IP = participantsPerAddress;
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
                verify(addresses).removePlayer(AntiFeedManager.OLYMPIAD_ID, player);
            }
        }

        @Test
        void playersStatusBack_shouldLeaveTheAddressAlone_whenWhoeverDefaultedLeftAStoreOpen() {
            when(defaulted.isInOfflineMode()).thenReturn(true);

            endTheMatchOfWhomeverDefaulted();

            verify(defaulted).setOlympiadGameId(-1);
            verify(addresses, never()).removePlayer(AntiFeedManager.OLYMPIAD_ID, defaulted);
        }

        /** It may be dead or somewhere in the open world: the match gives it nothing. */
        @Test
        void playersStatusBack_shouldNotHealWhoeverDefaulted() {
            endTheMatchOfWhomeverDefaulted();

            verify(defaulted, never()).setCurrentHp(anyDouble());
            verify(opponent).setCurrentHp(anyDouble());
        }

        @Test
        void playersStatusBack_shouldLeaveWhoeverDefaultedAlone_whenItIsInAnotherMatchByNow() {
            when(defaulted.getOlympiadGameId()).thenReturn(ANOTHER_GAME);

            endTheMatchOfWhomeverDefaulted();

            verify(defaulted, never()).setOlympiadGameId(-1);
        }
    }
}
