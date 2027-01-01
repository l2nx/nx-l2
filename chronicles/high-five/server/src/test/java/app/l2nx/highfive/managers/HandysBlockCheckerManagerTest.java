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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Teams;
import app.l2nx.highfive.entity.actor.enums.creature.Team;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.mechanics.olympiad.OlympiadManager;
import app.l2nx.highfive.mechanics.undergroundColiseum.UCWaiting;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.minigame.BlockChecker;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.teleport.ReturnPlace;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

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
            when(olympiad.isRegisteredInComp(applicant)).thenReturn(true);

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

        @Test
        void addPlayerToArena_shouldRefuseAPlayer_whosePartyIsOnAListOfTheColiseum() {
            final Player applicant = WorldTestObjects.player(1);
            final Party party = mock(Party.class);
            final UCWaiting waiting = mock(UCWaiting.class);
            when(party.getUCState()).thenReturn(waiting);
            when(applicant.getParty()).thenReturn(party);

            try (MockedStatic<OlympiadManager> manager = mockStatic(OlympiadManager.class)) {
                manager.when(OlympiadManager::getInstance).thenReturn(mock(OlympiadManager.class));
                WorldLoopExtension.runInPass(() -> {
                    HandysBlockCheckerManager.getInstance().startUpParticipantsQueue();
                    assertThat(HandysBlockCheckerManager.getInstance().addPlayerToArena(applicant, ARENA))
                            .isFalse();
                });
            }

            verify(applicant)
                    .tell(
                            MessageKey
                                    .APPLICANTS_FOR_THE_OLYMPIAD_UNDERGROUND_COLISEUM_OR_KRATEI_S_CUBE_MATCHES_CANNOT_REGISTER);
        }
    }

    @Nested
    class RemovePlayer {
        private static final int BLUE = 1;

        private final Player leaver = WorldTestObjects.player(LEAVER);
        private final Player other = WorldTestObjects.player(2);

        // The manager outlives the class, and the loop that would end the penalty does not.
        @AfterEach
        void cleanUp() {
            WorldLoopExtension.runInPass(() -> {
                HandysBlockCheckerManager.getInstance().removePenalty(LEAVER);
                HandysBlockCheckerManager.getInstance().startUpParticipantsQueue();
            });
        }

        @ParameterizedTest(name = "the match runs: {0}")
        @ValueSource(booleans = {true, false})
        void removePlayer_shouldSendTheOtherTeamBack_onlyWhenItEndsAMatch(boolean runs) {
            when(other.getInventory()).thenReturn(mock(PlayerInventory.class));
            WorldLoopExtension.runInPass(() -> {
                final HandysBlockCheckerManager manager = HandysBlockCheckerManager.getInstance();
                manager.startUpParticipantsQueue();
                manager.getHolder(ARENA).addPlayer(other, RED);
                manager.getHolder(ARENA).addPlayer(leaver, BLUE);
                ReflectionTestUtils.setField(manager.getHolder(ARENA).getEvent(), "started", runs);

                manager.removePlayer(leaver, ARENA, BLUE);
            });
            final List<Player> left = WorldLoopExtension.callInPass(() ->
                    HandysBlockCheckerManager.getInstance().getHolder(ARENA).getAllPlayers());

            assertThat(left).isEqualTo(runs ? List.of() : List.of(other));
            verify(other, times(runs ? 1 : 0)).stopAllEffects();
            verify(other, times(runs ? 1 : 0)).teleToLocation(-57478, -60367, -2370);
        }
    }

    @Nested
    class Majority {
        private static final int BLUE = 1;
        private static final int FREEZE = 6034;

        private final List<Player> waiting = IntStream.range(LEAVER, LEAVER + 4)
                .mapToObj(WorldTestObjects::player)
                .toList();
        private final SkillData skills = mock(SkillData.class);

        // The manager outlives the class, and the loop that would end the penalty does not.
        @AfterEach
        void cleanUp() {
            WorldLoopExtension.runInPass(() -> {
                final HandysBlockCheckerManager manager = HandysBlockCheckerManager.getInstance();
                waiting.forEach(player -> manager.removePenalty(player.getObjectId()));
                manager.setArenaFree(ARENA);
                manager.clearPaticipantQueueByArenaId(ARENA);
            });
        }

        @Test
        void removePlayer_shouldBeginTheMatch_whenTheVotesThatRemainAreAMajority() {
            askTwoOfEachTeam(manager -> {
                manager.vote(waiting.get(0), ARENA);
                manager.vote(waiting.get(1), ARENA);
                verify(skills, never()).getSkill(FREEZE, 1);

                manager.stopWaiting(waiting.get(2));

                assertThat(manager.votes(ARENA)).isZero();
            });

            verify(skills).getSkill(FREEZE, 1);
        }

        @Test
        void removePlayer_shouldBeginNothing_whenTheVotesThatRemainAreNoMajority() {
            askTwoOfEachTeam(manager -> {
                manager.vote(waiting.get(0), ARENA);

                manager.stopWaiting(waiting.get(2));

                assertThat(manager.votes(ARENA)).isEqualTo(1);
            });

            verify(skills, never()).getSkill(FREEZE, 1);
        }

        @Test
        void majority_shouldBeginOneMatch_whenItIsReachedTwiceInAPass() {
            askTwoOfEachTeam(manager -> {
                waiting.forEach(player -> manager.vote(player, ARENA));
                waiting.forEach(player -> manager.vote(player, ARENA));
                manager.stopWaiting(waiting.get(2));
            });

            verify(skills).getSkill(FREEZE, 1);
        }

        /** In the order of {@link #waiting} the teams are red, blue, red, blue. A match that begins takes its skills first. */
        private void askTwoOfEachTeam(Consumer<HandysBlockCheckerManager> questions) {
            try (MockedStatic<SkillData> data = mockStatic(SkillData.class)) {
                data.when(SkillData::getInstance).thenReturn(skills);
                WorldLoopExtension.runInPass(() -> {
                    final HandysBlockCheckerManager manager = HandysBlockCheckerManager.getInstance();
                    manager.startUpParticipantsQueue();
                    for (int i = 0; i < waiting.size(); i++) {
                        manager.getHolder(ARENA).addPlayer(waiting.get(i), i % 2 == 0 ? RED : BLUE);
                    }

                    questions.accept(manager);

                    // Nobody is left for the match itself, which is not the subject here.
                    manager.getHolder(ARENA).clearPlayers();
                });
            }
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
