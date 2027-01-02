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
package app.l2nx.highfive.petition.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.PetitionManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.petition.PetitionFeedbackManager;
import app.l2nx.highfive.petition.PetitionRatings;
import app.l2nx.highfive.petition.PetitionSettings;
import app.l2nx.highfive.repository.world.model.PetitionFeedback;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.PETITION")
class PetitionHandlersTest {
    private final Player player = mock(Player.class);

    @Nested
    class Submit {
        private final PetitionManager petitions = mock(PetitionManager.class);
        private final GmListTable gameMasters = mock(GmListTable.class);
        private final MockedStatic<PetitionManager> managers = mockStatic(PetitionManager.class);
        private final MockedStatic<GmListTable> tables = mockStatic(GmListTable.class);
        private final ChangedSetting<PetitionSettings> configured =
                ChangedSetting.of(GameSettings.PETITION, "per-day=5", "waiting=25");

        @BeforeEach
        void aGameMasterIsThere() {
            managers.when(PetitionManager::getInstance).thenReturn(petitions);
            tables.when(GmListTable::getInstance).thenReturn(gameMasters);
            when(gameMasters.isGmOnline(false)).thenReturn(true);
            when(petitions.isPetitioningAllowed()).thenReturn(true);
        }

        @AfterEach
        void restore() {
            configured.close();
            managers.close();
            tables.close();
        }

        private void submit(String text, int type) {
            new SubmitPetitionHandler().handle(player, new SubmitPetition(text, type));
        }

        @Test
        void handle_shouldSubmitAPetition_ofTheGreatestLength() {
            submit("x".repeat(255), 9);

            verify(petitions).submitPetition(player, "x".repeat(255), 9);
        }

        @Test
        void handle_shouldRefuseALongerOne() {
            submit("x".repeat(256), 1);

            verify(player).tell(MessageKey.PETITIONS_CANNOT_EXCEED_255_CHARACTERS);
            verify(petitions, never()).submitPetition(any(), any(), anyInt());
        }

        @Test
        void handle_shouldRefuseMoreThanADayAllows() {
            when(petitions.getPetitionCountToday(player)).thenReturn(5);

            submit("Hi", 1);

            verify(player)
                    .tell(MessageShown.builder(
                                    MessageKey
                                            .WE_HAVE_RECEIVED_S1_PETITIONS_FROM_YOU_TODAY_AND_THAT_IS_THE_MAXIMUM_THAT_YOU_CAN_SUBMIT_IN_ONE_DAY_YOU_CANNOT_SUBMIT_ANY_MORE_PETITIONS)
                            .number(5)
                            .build());
            verify(petitions, never()).submitPetition(any(), any(), anyInt());
        }

        /** More may wait than are allowed, once a reload has made the limit smaller. */
        @ParameterizedTest
        @ValueSource(ints = {25, 26})
        void handle_shouldRefuse_whileTooManyWait(int waiting) {
            when(petitions.getPendingPetitionCount()).thenReturn(waiting);

            submit("Hi", 1);

            verify(player).tell(MessageKey.THE_PETITION_SYSTEM_IS_CURRENTLY_UNAVAILABLE_PLEASE_TRY_AGAIN_LATER);
            verify(petitions, never()).submitPetition(any(), any(), anyInt());
        }

        @ParameterizedTest
        @ValueSource(ints = {-1, 0, 10})
        void handle_shouldIgnoreATypeTheGameDoesNotHave(int type) {
            submit("Hi", type);

            verify(petitions, never()).submitPetition(any(), any(), anyInt());
        }
    }

    @Nested
    class Rate {
        private final PetitionFeedbackManager feedbacks = mock(PetitionFeedbackManager.class);
        private final MockedStatic<PetitionFeedbackManager> managers = mockStatic(PetitionFeedbackManager.class);

        @BeforeEach
        void aConsultationIsOver() {
            managers.when(PetitionFeedbackManager::getInstance).thenReturn(feedbacks);
            final Player gameMaster = mock(Player.class);
            when(gameMaster.getObjectId()).thenReturn(7);
            WorldLoopExtension.runInPass(() -> PetitionRatings.await(player, gameMaster));
        }

        @AfterEach
        void closeManagers() {
            managers.close();
        }

        private void rate(int rating, String comment) {
            WorldLoopExtension.runInPass(
                    () -> new RatePetitionHandler().handle(player, new RatePetition(rating, comment)));
        }

        @Test
        void handle_shouldSaveOneRating_withoutAComment() {
            rate(4, null);

            final ArgumentCaptor<PetitionFeedback> saved = ArgumentCaptor.forClass(PetitionFeedback.class);
            verify(feedbacks).save(saved.capture());
            assertThat(saved.getValue().gmObjectId()).isEqualTo(7);
            assertThat(saved.getValue().message()).isNull();
            assertThat(WorldLoopExtension.<Integer>callInPass(() -> PetitionRatings.whomToRate(player)))
                    .isNull();
        }

        @Test
        void handle_shouldCutALongComment() {
            rate(4, "m".repeat(1_000));

            final ArgumentCaptor<PetitionFeedback> saved = ArgumentCaptor.forClass(PetitionFeedback.class);
            verify(feedbacks).save(saved.capture());
            assertThat(saved.getValue().message()).hasSize(255);
        }

        @Test
        void handle_shouldSaveNothing_whenTheRatingIsNoneOrNobodyWasConsulted() {
            rate(5, null);
            rate(-1, null);
            WorldLoopExtension.runInPass(() -> PetitionRatings.rated(player));
            rate(4, null);

            verify(feedbacks, never()).save(any());
        }
    }
}
