/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.itemauction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.entity.item.auction.ItemAuctionState;
import app.l2nx.highfive.itemauction.repository.ItemAuctionRepository;
import app.l2nx.highfive.itemauction.repository.ItemAuctionRow;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ItemAuctionManagerTest {
    private static final int AUCTION_ID = 7;

    private final ItemAuctionRepository repository = mock(ItemAuctionRepository.class);
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    // Retries of a failed write, as the scheduler would run them after their pause.
    private final List<Runnable> retries = new ArrayList<>();
    private final ItemAuctionManager manager =
            new ItemAuctionManager(repository, new BackgroundQueries(Runnable::run, scheduler));

    @Nested
    class Create {
        @ParameterizedTest(name = "{0}")
        @MethodSource("failures")
        void create_shouldStoreTheAuctionAgain_unlessTheDatabaseRefusedIt(
                RuntimeException failure, int expectedWrites, List<Integer> expectedIds) {
            when(scheduler.getClock()).thenReturn(Clock.systemUTC());
            when(scheduler.schedule(any(Runnable.class), any(Instant.class))).thenAnswer(call -> {
                retries.add(call.getArgument(0));
                return null;
            });
            final ItemAuctionRow auction = ItemAuctionRow.builder()
                    .instanceId(32_320)
                    .auctionItemId(1)
                    .startingTime(Instant.EPOCH)
                    .endingTime(Instant.EPOCH.plusSeconds(3600))
                    .state(ItemAuctionState.CREATED)
                    .build();
            when(repository.create(auction)).thenThrow(failure).thenReturn(AUCTION_ID);
            final List<Integer> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> manager.create(auction, actual::add));
            while (!retries.isEmpty()) {
                retries.removeFirst().run();
            }
            WorldLoopExtension.passAfter(Duration.ZERO);

            verify(repository, times(expectedWrites)).create(auction);
            assertThat(actual).isEqualTo(expectedIds);
        }

        static Stream<Arguments> failures() {
            return Stream.of(
                    Arguments.of(
                            Named.of("a failed write", new DataAccessResourceFailureException("database down")),
                            2,
                            List.of(AUCTION_ID)),
                    Arguments.of(
                            Named.of("a refused write", new DataIntegrityViolationException("refused")), 1, List.of()));
        }
    }
}
