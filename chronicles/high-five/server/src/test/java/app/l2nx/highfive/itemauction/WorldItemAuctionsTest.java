/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.itemauction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.persistence.value.ValueOutcome;
import app.l2nx.engine.core.persistence.value.ValueTransaction;
import app.l2nx.engine.core.persistence.value.ValueTransactionSubmitter;
import app.l2nx.engine.core.persistence.value.ValueTransactionType;
import app.l2nx.engine.core.persistence.value.ValueTransactions;
import app.l2nx.engine.core.persistence.value.item.CommittedItemRow;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.item.ItemReservations;
import app.l2nx.highfive.item.ItemRows;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.auction.ItemAuctionRepository;
import app.l2nx.highfive.util.StatSet;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WorldItemAuctionsTest {
    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final UUID winnerId = EntityIds.next();
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final List<Consumer<ValueOutcome<List<CommittedItemRow>>>> pending = new ArrayList<>();
    private final List<Item> created = new ArrayList<>();
    private int finished;
    private WorldItemAuctions auctions;

    @BeforeEach
    void setUp() {
        new IdManager(registry);
        when(scheduler.getClock()).thenReturn(Clock.systemUTC());
        auctions = new WorldItemAuctions(
                registry,
                new ItemReservations(registry),
                mock(ItemRows.class),
                mock(ItemAuctionRepository.class),
                new ValueTransactionSubmitter(
                        new Captured(), scheduler, WorldLoopExtension.callInPass(WorldPartition::writeBehind)),
                mock(BackgroundQueries.class),
                scheduler);
    }

    @Test
    void finish_shouldCreateTheItemOnceTheWinnerSettled_andReleaseTheWinnerOnTheCommit() {
        WorldLoopExtension.runInPass(() -> {
            WorldPartition.loadedCharacters().startLoading(winnerId);
            auctions.finish(1, registry.handleOf(winnerId), this::newItem, () -> finished++);
        });
        assertThat(created).as("while the winner loads").isEmpty();

        WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().loadEnded(winnerId));
        assertThat(created).as("once settled").hasSize(1);
        assertThat(inFlight()).as("until the outcome").isTrue();

        WorldLoopExtension.runInPass(
                () -> pending.getFirst().accept(new ValueOutcome.Committed<>(List.of(), EntityIds.next())));

        assertThat(inFlight()).as("after the commit").isFalse();
        assertThat(finished).isOne();
    }

    @Test
    void finish_shouldReleaseTheWinnerAndTryAgainOnceItSettled_whenTheTransactionFailed() {
        WorldLoopExtension.runInPass(
                () -> auctions.finish(1, registry.handleOf(winnerId), this::newItem, () -> finished++));

        WorldLoopExtension.runInPass(
                () -> pending.getFirst().accept(new ValueOutcome.Failed<>(new IllegalStateException("lost"))));

        assertThat(inFlight()).as("after the failure").isFalse();
        assertThat(finished).isZero();
        final ArgumentCaptor<Runnable> retry = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler).schedule(retry.capture(), any(Instant.class));

        WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().startLoading(winnerId));
        retry.getValue().run();
        WorldLoopExtension.passAfter(Duration.ZERO);
        assertThat(created).as("while the winner loads").hasSize(1);

        WorldLoopExtension.runInPass(() -> WorldPartition.loadedCharacters().loadEnded(winnerId));
        assertThat(created).as("once settled").hasSize(2);
    }

    private Item newItem() {
        final Item item = new Item(
                registry.allocateTransient(), new EtcItem(new StatSet(Map.of("item_id", 20_000_090, "name", "Prize"))));
        LiveItems.add(item);
        created.add(item);
        return item;
    }

    private boolean inFlight() {
        return WorldLoopExtension.callInPass(
                () -> WorldPartition.inFlightAggregates().isInFlight(winnerId));
    }

    // Every captured outcome is a List<CommittedItemRow> outcome, so the cast is safe.
    @SuppressWarnings("unchecked")
    private final class Captured implements ValueTransactions {
        @Override
        public <R> void submit(ValueTransaction<R> tx, Executor resultLoop, Consumer<ValueOutcome<R>> onOutcome) {
            pending.add(outcome -> onOutcome.accept((ValueOutcome<R>) outcome));
        }

        @Override
        public void lookup(
                ValueTransactionType type,
                UUID idempotencyKey,
                Executor resultLoop,
                Consumer<ValueOutcome<Void>> onOutcome) {
            throw new UnsupportedOperationException();
        }
    }
}
