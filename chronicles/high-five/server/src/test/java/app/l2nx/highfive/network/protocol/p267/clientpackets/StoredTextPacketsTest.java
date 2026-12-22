/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.PetitionFeedbackManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.world.model.PetitionFeedback;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class StoredTextPacketsTest {
    private final Player player = mock(Player.class);

    @Test
    void run_shouldStoreOneShortRating_forOneConsultation() {
        when(player.getLastPetitionGmId()).thenReturn(7);
        doAnswer(call -> when(player.getLastPetitionGmId()).thenReturn(call.getArgument(0)))
                .when(player)
                .setLastPetitionGmId(anyInt());
        final PetitionFeedbackManager ratings = mock(PetitionFeedbackManager.class);

        try (MockedStatic<PetitionFeedbackManager> manager = mockStatic(PetitionFeedbackManager.class)) {
            manager.when(PetitionFeedbackManager::getInstance).thenReturn(ratings);
            Packets.send(player, new RequestPetitionFeedback(), 0, 4, "m".repeat(1_000));
            Packets.send(player, new RequestPetitionFeedback(), 0, 0, "again");
        }

        final ArgumentCaptor<PetitionFeedback> actual = ArgumentCaptor.forClass(PetitionFeedback.class);
        verify(ratings).save(actual.capture());
        assertThat(actual.getValue().message()).hasSize(255);
    }
}
