/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterTransmogRepository;
import java.time.Clock;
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
class TransmogManagerTest {
    private final CharacterTransmogRepository repository = mock(CharacterTransmogRepository.class);
    private final List<Runnable> executor = new ArrayList<>();
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final TransmogManager manager =
            new TransmogManager(repository, new BackgroundQueries(executor::add, scheduler));

    @Nested
    class AddForAccount {
        @Test
        void addForAccount_shouldInsertOffTheLoop() {
            final UUID accountId = EntityIds.next();

            WorldLoopExtension.runInPass(() -> manager.addForAccount(accountId, List.of(6379, 6380)));

            verifyNoInteractions(repository);
            WorldLoopExtension.drain(executor);
            verify(repository).addForAccount(accountId, List.of(6379, 6380));
        }

        @Test
        void addForAccount_shouldHoldTheAccountInFlight_untilTheUnlocksAreStored() {
            final UUID accountId = EntityIds.next();

            WorldLoopExtension.runInPass(() -> manager.addForAccount(accountId, List.of(6379)));
            final boolean whileWriting = WorldLoopExtension.callInPass(
                    () -> WorldPartition.inFlightAggregates().isInFlight(accountId));
            WorldLoopExtension.drain(executor);
            final boolean afterTheWrite = WorldLoopExtension.callInPass(
                    () -> WorldPartition.inFlightAggregates().isInFlight(accountId));

            assertThat(whileWriting).isTrue();
            assertThat(afterTheWrite).isFalse();
        }

        @Test
        void addForAccount_shouldWriteAfterTheOneInFlight() {
            final UUID accountId = EntityIds.next();

            WorldLoopExtension.runInPass(() -> {
                manager.addForAccount(accountId, List.of(6379));
                manager.addForAccount(accountId, List.of(6380));
            });
            final int queuedWithTheFirst = executor.size();
            WorldLoopExtension.drain(executor);

            assertThat(queuedWithTheFirst).isEqualTo(1);
            verify(repository).addForAccount(accountId, List.of(6380));
        }

        @Test
        void addForAccount_shouldStoreTheUnlocksAgainAfterAPause_andHoldTheAccountUntilStored_whenTheWriteFails() {
            final UUID accountId = EntityIds.next();
            when(scheduler.getClock()).thenReturn(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
            doThrow(new QueryTimeoutException("statement timeout"))
                    .doNothing()
                    .when(repository)
                    .addForAccount(accountId, List.of(6379));

            WorldLoopExtension.runInPass(() -> manager.addForAccount(accountId, List.of(6379)));
            WorldLoopExtension.drain(executor);
            final boolean afterTheFailure = WorldLoopExtension.callInPass(
                    () -> WorldPartition.inFlightAggregates().isInFlight(accountId));
            final ArgumentCaptor<Runnable> retry = ArgumentCaptor.captor();
            verify(scheduler).schedule(retry.capture(), eq(Instant.EPOCH.plusSeconds(1)));
            retry.getValue().run();
            WorldLoopExtension.drain(executor);
            final boolean afterTheRetry = WorldLoopExtension.callInPass(
                    () -> WorldPartition.inFlightAggregates().isInFlight(accountId));

            assertThat(afterTheFailure)
                    .as("account held after the failed write")
                    .isTrue();
            assertThat(afterTheRetry).as("account held after the stored retry").isFalse();
            verify(repository, times(2)).addForAccount(accountId, List.of(6379));
        }

        @Test
        void addForAccount_shouldEndTheAccountMark_whenTheWriteIsRefused() {
            final UUID accountId = EntityIds.next();
            doThrow(new IllegalStateException("bug")).when(repository).addForAccount(accountId, List.of(6379));

            WorldLoopExtension.runInPass(() -> manager.addForAccount(accountId, List.of(6379)));
            WorldLoopExtension.drain(executor);

            assertThat(WorldLoopExtension.callInPass(
                            () -> WorldPartition.inFlightAggregates().isInFlight(accountId)))
                    .isFalse();
            verify(scheduler, never()).schedule(any(Runnable.class), any(Instant.class));
        }
    }
}
