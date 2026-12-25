/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.PetDataTable;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.pet.PetRepository;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PetNameTableTest {
    private static final int PET_NPC_ID = 12_077;
    private static final int COLLAR_ID = 2_375;

    @Nested
    class CheckPetName {
        @Test
        void checkPetName_shouldAskTheDatabaseOffTheLoop_andAnswerOnTheLoop() {
            final PetRepository pets = mock(PetRepository.class);
            when(pets.nameExists("Rex", COLLAR_ID)).thenReturn(true);
            final List<Runnable> offLoop = new ArrayList<>();
            final PetNameTable table = new PetNameTable(
                    pets, new BackgroundQueries(offLoop::add, mock(TaskScheduler.class)), GameSettings.NAMES);
            final PetDataTable petData = mock(PetDataTable.class);
            when(petData.getPetItemsByNpc(PET_NPC_ID)).thenReturn(COLLAR_ID);
            final List<Boolean> answers = new ArrayList<>();

            try (MockedStatic<PetDataTable> bridge = mockStatic(PetDataTable.class)) {
                bridge.when(PetDataTable::getInstance).thenReturn(petData);
                WorldLoopExtension.runInPass(() -> table.checkPetName("Rex", PET_NPC_ID, answers::add));
            }
            verify(pets, never()).nameExists(anyString(), anyInt());

            offLoop.forEach(Runnable::run);
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(answers).containsExactly(true);
        }
    }
}
