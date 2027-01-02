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
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.petition.PetitionRatings;
import app.l2nx.highfive.petition.view.PetitionRatingAsked;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PetitionManagerTest {
    private final PetitionManager manager = new PetitionManager();
    private MockedStatic<AdminData> admins;

    @BeforeEach
    void stubWorld() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        admins = mockStatic(AdminData.class);
        admins.when(AdminData::getInstance).thenReturn(mock(AdminData.class));
    }

    @AfterEach
    void releaseWorld() {
        admins.close();
    }

    @Nested
    class SubmitPetition {
        @Test
        void submitPetition_shouldTellTheGameMastersWithOneMessage() {
            final Player petitioner = Consultation.player(268_435_456, "Petitioner");
            final List<Player> told =
                    List.of(Consultation.player(268_435_457, "First"), Consultation.player(268_435_458, "Second"));
            final GmListTable gameMasters = mock(GmListTable.class);
            when(gameMasters.getAllGms(true)).thenReturn(told);

            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<GmListTable> tables = mockStatic(GmListTable.class)) {
                    tables.when(GmListTable::getInstance).thenReturn(gameMasters);
                    manager.submitPetition(petitioner, "Stuck in a wall", 1);
                }
            });

            for (Player gameMaster : told) {
                verify(gameMaster.getPort()).emitShared(any());
                verifyNoMoreInteractions(gameMaster.getPort());
            }
        }
    }

    @Nested
    class CompletePetition {
        @Test
        void completePetition_shouldMoveThePetitionToTheCompleted_whenItIsPending() {
            final Player petitioner = mock(Player.class);
            when(petitioner.getObjectId()).thenReturn(268_435_456);
            when(petitioner.getName()).thenReturn("Petitioner");

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final int petitionId = manager.submitPetition(petitioner, "Stuck in a wall", 1);
                final boolean completed = manager.completePetition(petitionId);
                return List.of(completed, manager.getPendingPetitionCount(), manager.getPetitionCountToday(petitioner));
            });

            assertThat(actual).containsExactly(true, 0, 1);
        }

        @Test
        void petitionsOfADay_shouldCountAnewTheNextDay(ManualGameClock clock) {
            final Player petitioner = Consultation.player(268_435_456, "Petitioner");
            WorldLoopExtension.runInPass(
                    () -> manager.completePetition(manager.submitPetition(petitioner, "Stuck in a wall", 1)));

            clock.advance(Duration.ofDays(1));

            assertThat(WorldLoopExtension.<Integer>callInPass(() -> manager.getPetitionCountToday(petitioner)))
                    .isZero();
        }
    }

    @Nested
    class Consultation {
        private final Player petitioner = player(268_435_456, "Petitioner");
        private final Player gm = player(268_435_457, "Gm");

        private static Integer whomToRate(Player player) {
            return WorldLoopExtension.callInPass(() -> PetitionRatings.whomToRate(player));
        }

        // The petition the game master sent himself comes first, so a search by either side would find it.
        @BeforeEach
        void accept() {
            when(gm.isGM()).thenReturn(true);
            WorldLoopExtension.runInPass(() -> {
                manager.submitPetition(gm, "My own", 1);
                manager.acceptPetition(gm, manager.submitPetition(petitioner, "Stuck in a wall", 1));
            });
        }

        @Test
        void consultationOf_shouldHoldThePetitionerWhoCameBack() {
            final Player returned = player(268_435_456, "Petitioner");
            when(petitioner.isOnline()).thenReturn(false);

            WorldLoopExtension.runInPass(() -> {
                manager.checkPetitionMessages(returned);

                assertThat(manager.consultationOf(gm)).containsExactly(returned, gm);
            });
        }

        @Test
        void vote_shouldNameTheGameMasterOfTheConsultationThatEnds() {
            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<PetitionManager> managers = mockStatic(PetitionManager.class)) {
                    managers.when(PetitionManager::getInstance).thenReturn(manager);
                    manager.endActivePetition(gm);
                }
            });

            assertThat(whomToRate(petitioner)).isEqualTo(268_435_457);
            verify(petitioner).tell(PetitionRatingAsked.INSTANCE);
        }

        /** With two consultations at once both votes named one game master, and the lines went to one as well. */
        @Test
        void acceptPetition_shouldBeRefused_whileThePetitionerTalksToAnotherGameMaster() {
            final Player another = player(268_435_459, "Another");
            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<PetitionManager> managers = mockStatic(PetitionManager.class)) {
                    managers.when(PetitionManager::getInstance).thenReturn(manager);
                    final int waiting = manager.submitPetition(petitioner, "Forced", 1);

                    assertThat(manager.acceptPetition(another, waiting)).isFalse();
                    assertThat(manager.isPlayerInConsultation(another)).isFalse();

                    manager.endActivePetition(gm);
                    assertThat(manager.acceptPetition(another, waiting)).isTrue();
                }
            });
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void vote_shouldNotOpen_whenNobodyHasAnsweredThePetition(boolean rejected) {
            final Player waiting = player(268_435_458, "Waiting");
            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<PetitionManager> managers = mockStatic(PetitionManager.class)) {
                    managers.when(PetitionManager::getInstance).thenReturn(manager);
                    final int petition = manager.submitPetition(waiting, "Nobody answers", 1);
                    if (rejected) {
                        manager.rejectPetition(gm, petition);
                    } else {
                        manager.cancelActivePetition(waiting);
                    }
                    assertThat(manager.isPlayerPetitionPending(waiting)).isFalse();
                }
            });

            assertThat(whomToRate(waiting)).isNull();
            verify(waiting, never()).tell(PetitionRatingAsked.INSTANCE);
        }

        @Test
        void consultationOf_shouldHoldThePetitionerWhoCameBack_whenAnotherPetitionOfHisWaits() {
            final Player waiting = player(268_435_458, "Waiting");
            final Player returned = player(268_435_458, "Waiting");
            final Player otherGm = player(268_435_459, "OtherGm");

            WorldLoopExtension.runInPass(() -> {
                manager.submitPetition(waiting, "Nobody answers", 1);
                manager.acceptPetition(otherGm, manager.submitPetition(waiting, "Forced", 1));
                manager.checkPetitionMessages(returned);

                assertThat(manager.consultationOf(otherGm)).containsExactly(returned, otherGm);
            });
        }

        @Test
        void consultationOf_shouldBeTheSameTwoForBoth_whoeverIsOnline() {
            WorldLoopExtension.runInPass(() -> {
                assertThat(manager.consultationOf(gm)).containsExactly(petitioner, gm);
                when(petitioner.isOnline()).thenReturn(false);
                assertThat(manager.consultationOf(gm)).containsExactly(gm);
                assertThat(manager.isAnswering(gm)).isTrue();
                assertThat(manager.isAnswering(petitioner)).isFalse();
            });
        }

        @Test
        void leaveConsultation_shouldFreeThePetitioner_whenTheAnsweringOneGoes() {
            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<PetitionManager> managers = mockStatic(PetitionManager.class)) {
                    managers.when(PetitionManager::getInstance).thenReturn(manager);

                    manager.leaveConsultation(petitioner);
                    assertThat(manager.isPlayerInConsultation(petitioner)).isTrue();

                    manager.leaveConsultation(gm);
                    assertThat(manager.isPlayerInConsultation(petitioner)).isFalse();
                    assertThat(manager.isPlayerPetitionPending(petitioner)).isFalse();
                }
            });
        }

        @Test
        void leaveConsultation_shouldFreeEveryPetitioner_whenTheAnsweringOneHasTwo() {
            final Player second = player(268_435_458, "Second");
            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<PetitionManager> managers = mockStatic(PetitionManager.class)) {
                    managers.when(PetitionManager::getInstance).thenReturn(manager);
                    manager.acceptPetition(gm, manager.submitPetition(second, "Forced", 1));

                    manager.leaveConsultation(gm);

                    assertThat(manager.isPlayerPetitionPending(petitioner)).isFalse();
                    assertThat(manager.isPlayerPetitionPending(second)).isFalse();
                }
            });
        }

        @Test
        void leaveConsultation_shouldKeepThePetitionTheGameMasterSentHimself() {
            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<PetitionManager> managers = mockStatic(PetitionManager.class)) {
                    managers.when(PetitionManager::getInstance).thenReturn(manager);
                    manager.leaveConsultation(gm);

                    assertThat(manager.isPlayerPetitionPending(gm)).isTrue();
                }
            });
        }

        private static Player player(int handle, String name) {
            final Player player = mock(Player.class);
            when(player.getObjectId()).thenReturn(handle);
            when(player.getName()).thenReturn(name);
            when(player.isOnline()).thenReturn(true);
            when(player.getPort()).thenReturn(mock(ClientPort.class));
            return player;
        }
    }

    @Nested
    class ViewPetition {
        @Test
        void viewPetition_shouldOfferTheGmNoActionOfThePetitioner() {
            final Player petitioner = mock(Player.class);
            when(petitioner.getObjectId()).thenReturn(268_435_456);
            when(petitioner.getName()).thenReturn("Petitioner");
            final Player gm = mock(Player.class);
            when(gm.isGM()).thenReturn(true);
            final HtmCache pages = mock(HtmCache.class);
            when(pages.getHtm(gm, "data/html/admin/petition.htm")).thenReturn("<html><body>%text%</body></html>");

            try (MockedStatic<HtmCache> cache = mockStatic(HtmCache.class)) {
                cache.when(HtmCache::getInstance).thenReturn(pages);
                WorldLoopExtension.runInPass(() -> manager.viewPetition(
                        gm,
                        manager.submitPetition(
                                petitioner, "<a action=\"bypass -h admin_changelvl Petitioner 100\">Accept</a>", 1)));
            }

            final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
            verify(gm).showHtml(page.capture());
            assertThat(page.getValue().shown().html()).contains("Accept").doesNotContain("<a", "=\"bypass");
        }
    }
}
