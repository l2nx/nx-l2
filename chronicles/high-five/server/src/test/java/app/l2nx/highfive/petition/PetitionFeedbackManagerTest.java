/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.petition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.petition.repository.PetitionFeedbackRepository;
import app.l2nx.highfive.petition.repository.PetitionFeedbackRow;
import app.l2nx.highfive.repository.world.model.PetitionFeedback;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PetitionFeedbackManagerTest {
    private final PetitionFeedbackRepository repository = mock(PetitionFeedbackRepository.class);
    private final List<Runnable> executor = new ArrayList<>();
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final UUID characterId = EntityIds.next();
    private final UUID gmCharacterId = EntityIds.next();
    private final PetitionFeedbackManager manager = new PetitionFeedbackManager(
            repository, new BackgroundQueries(executor::add, scheduler), new IdManager(registry));
    private final PetitionFeedback feedback = PetitionFeedback.builder()
            .objectId(registry.handleOf(characterId))
            .gmObjectId(registry.handleOf(gmCharacterId))
            .rating(4)
            .message("Thanks")
            .createdAt(Instant.parse("2026-01-05T12:00:00Z"))
            .build();

    @Nested
    class Save {
        @Test
        void save_shouldInsertTheFeedbackOfTheCharacterAndTheGmOffTheLoop() {
            WorldLoopExtension.runInPass(() -> manager.save(feedback));

            verifyNoInteractions(repository);
            WorldLoopExtension.drain(executor);
            final ArgumentCaptor<PetitionFeedbackRow> row = ArgumentCaptor.captor();
            verify(repository).insert(row.capture());
            assertThat(row.getValue())
                    .extracting(
                            PetitionFeedbackRow::characterId,
                            PetitionFeedbackRow::gmCharacterId,
                            PetitionFeedbackRow::rating,
                            PetitionFeedbackRow::message)
                    .containsExactly(characterId, gmCharacterId, 4, "Thanks");
        }

        @Test
        void save_shouldInsertTheSameRowAgainAfterAPause_whenTheInsertFails() {
            when(scheduler.getClock()).thenReturn(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
            doThrow(new QueryTimeoutException("statement timeout"))
                    .doNothing()
                    .when(repository)
                    .insert(any(PetitionFeedbackRow.class));

            WorldLoopExtension.runInPass(() -> manager.save(feedback));
            WorldLoopExtension.drain(executor);
            // The handles may be gone by the retry: the row keeps the characters they named at the rating.
            registry.release(feedback.objectId());
            registry.release(feedback.gmObjectId());
            final ArgumentCaptor<Runnable> retry = ArgumentCaptor.captor();
            verify(scheduler).schedule(retry.capture(), eq(Instant.EPOCH.plusSeconds(1)));
            retry.getValue().run();
            WorldLoopExtension.drain(executor);

            final ArgumentCaptor<PetitionFeedbackRow> rows = ArgumentCaptor.captor();
            verify(repository, times(2)).insert(rows.capture());
            assertThat(rows.getAllValues()).as("the retry writes the same row").containsOnly(rows.getValue());
            assertThat(rows.getValue().characterId()).isEqualTo(characterId);
        }
    }
}
