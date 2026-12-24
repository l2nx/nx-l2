/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.PetitionManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminPetitionTest {
    private static final int PETITION = 7;

    private final Player admin = mock(Player.class);
    private final Player target = mock(Player.class);
    private final PetitionManager petitions = mock(PetitionManager.class);

    @BeforeEach
    void select() {
        when(admin.getTarget()).thenReturn(target);
        when(target.isPlayer()).thenReturn(true);
        when(target.asPlayer()).thenReturn(target);
        when(petitions.submitPetition(any(), anyString(), anyInt())).thenReturn(PETITION);
    }

    /** The lines of a player with two consultations would all go to the first game master. */
    @ParameterizedTest(name = "the game master: {0}")
    @ValueSource(booleans = {true, false})
    void force_shouldBeRefused_whenOneOfTheTwoTalksInAnotherPetition(boolean gameMaster) {
        when(petitions.isPlayerInConsultation(gameMaster ? admin : target)).thenReturn(true);

        assertThat(force()).isFalse();

        verify(petitions, never()).submitPetition(any(), anyString(), anyInt());
        verify(admin).sendSysMessage("You or your target already talk in a petition.");
    }

    @Test
    void force_shouldBeginTheConsultation_whenNeitherTalksInAnother() {
        assertThat(force()).isTrue();

        verify(petitions).acceptPetition(admin, PETITION);
    }

    private boolean force() {
        return WorldLoopExtension.callInPass(() -> {
            try (MockedStatic<PetitionManager> managers = mockStatic(PetitionManager.class)) {
                managers.when(PetitionManager::getInstance).thenReturn(petitions);
                return new AdminPetition().onCommand("admin_force_peti Come here", admin);
            }
        });
    }
}
