/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.minigame.BlockChecker;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.teleport.ReturnPlace;
import org.junit.jupiter.api.AfterEach;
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
class HandysBlockCheckerManagerTest {
    private static final int ARENA = 0;
    private static final int RED = 0;
    private static final int LEAVER = 1;

    @Nested
    class AddPlayerToArena {
        @Test
        void addPlayerToArena_shouldRefuseAnApplicantOfTheOlympiad_whoStaysOne() {
            final Player applicant = WorldTestObjects.player(1);
            final OlympiadManager olympiad = mock(OlympiadManager.class);
            when(olympiad.isRegistered(applicant)).thenReturn(true);

            try (MockedStatic<OlympiadManager> manager = mockStatic(OlympiadManager.class)) {
                manager.when(OlympiadManager::getInstance).thenReturn(olympiad);
                WorldLoopExtension.runInPass(() -> {
                    HandysBlockCheckerManager.getInstance().startUpParticipantsQueue();
                    assertThat(HandysBlockCheckerManager.getInstance().addPlayerToArena(applicant, ARENA))
                            .isFalse();
                    assertThat(HandysBlockCheckerManager.getInstance()
                                    .getHolder(ARENA)
                                    .getAllPlayers())
                            .isEmpty();
                });
            }

            verify(olympiad, never()).unRegisterNoble(any());
            verify(applicant)
                    .tell(
                            MessageKey
                                    .APPLICANTS_FOR_THE_OLYMPIAD_UNDERGROUND_COLISEUM_OR_KRATEI_S_CUBE_MATCHES_CANNOT_REGISTER);
        }
    }

    @Nested
    class OnDisconnect {
        // The manager outlives the class, and the loop that would end the penalty does not.
        @AfterEach
        void takeThePenaltyBack() {
            WorldLoopExtension.runInPass(
                    () -> HandysBlockCheckerManager.getInstance().removePenalty(LEAVER));
        }

        @Test
        void onDisconnect_shouldReturnTheCharacterToTheLobbyAtTheNextLogin_whenThePlayerLeavesDuringTheMatch() {
            final Player leaver = WorldTestObjects.player(LEAVER);
            WorldLoopExtension.runInPass(() -> Teams.set(leaver, Team.RED));
            when(leaver.getInventory()).thenReturn(mock(PlayerInventory.class));

            final Location place = WorldLoopExtension.callInPass(() -> {
                final HandysBlockCheckerManager manager = HandysBlockCheckerManager.getInstance();
                manager.startUpParticipantsQueue();
                manager.getHolder(ARENA).addPlayer(leaver, RED);
                manager.getHolder(ARENA).addPlayer(WorldTestObjects.player(2), RED);
                BlockChecker.enter(leaver, ARENA);

                manager.onDisconnect(leaver);
                manager.clearPaticipantQueueByArenaId(ARENA);
                return ReturnPlace.take(leaver);
            });

            assertThat(place).isEqualTo(new Location(-57478, -60367, -2370));
        }
    }
}
