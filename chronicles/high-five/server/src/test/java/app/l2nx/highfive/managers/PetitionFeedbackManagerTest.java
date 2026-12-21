/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.world.PetitionFeedbackRepository;
import app.l2nx.highfive.repository.world.model.PetitionFeedback;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PetitionFeedbackManagerTest {
    private final PetitionFeedbackRepository repository = mock(PetitionFeedbackRepository.class);
    private final List<Runnable> executor = new ArrayList<>();
    private final PetitionFeedbackManager manager =
            new PetitionFeedbackManager(repository, new BackgroundQueries(executor::add, mock(TaskScheduler.class)));

    @Nested
    class Save {
        @Test
        void save_shouldInsertOffTheLoop() {
            final PetitionFeedback feedback = PetitionFeedback.builder()
                    .objectId(268_435_456)
                    .gmObjectId(268_435_457)
                    .rating(4)
                    .message("Thanks")
                    .createdAt(Instant.parse("2026-01-05T12:00:00Z"))
                    .build();

            WorldLoopExtension.runInPass(() -> manager.save(feedback));

            verifyNoInteractions(repository);
            executor.forEach(Runnable::run);
            verify(repository).insert(feedback);
        }
    }
}
