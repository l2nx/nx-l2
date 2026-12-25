/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.itemauction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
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
import app.l2nx.engine.core.persistence.value.item.HolderType;
import app.l2nx.engine.core.persistence.value.item.ItemMovement;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.item.ItemReservations;
import app.l2nx.highfive.item.ItemRows;
import app.l2nx.highfive.item.PlayerFreight;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.item.PlayerWarehouse;
import app.l2nx.highfive.item.repository.CommittedItem;
import app.l2nx.highfive.itemauction.repository.ItemAuctionFinishTransaction;
import app.l2nx.highfive.itemauction.repository.ItemAuctionRepository;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.IntList;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WorldItemAuctionsTest {
    private static final int PRIZE_ID = 20_000_091;
    private static final EtcItem STACKABLE =
            new EtcItem(new StatSet(Map.of("item_id", PRIZE_ID, "name", "Prizes", "is_stackable", true)));

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final UUID winnerId = EntityIds.next();
    private final TaskScheduler scheduler = mock(TaskScheduler.class);
    private final List<Consumer<ValueOutcome<List<CommittedItemRow>>>> pending = new ArrayList<>();
    private final List<Item> created = new ArrayList<>();
    private final ItemRows rows = mock(ItemRows.class);
    private final BackgroundQueries queries = mock(BackgroundQueries.class);
    private int finished;
    private WorldItemAuctions auctions;

    @BeforeEach
    void setUp() {
        new IdManager(registry);
        when(scheduler.getClock()).thenReturn(Clock.systemUTC());
        auctions = new WorldItemAuctions(
                registry,
                new ItemReservations(registry),
                rows,
                mock(ItemAuctionRepository.class),
                new ValueTransactionSubmitter(
                        new Captured(), scheduler, WorldLoopExtension.callInPass(WorldPartition::writeBehind)),
                queries,
                scheduler);
    }

    /** The next registry gives the same handles again. */
    @AfterEach
    void forgetTheItems() {
        WorldLoopExtension.runInPass(LiveItems::forgetAll);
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

    /** An earlier attempt has committed and its answer was lost: the prize is in the warehouse already. */
    @Test
    void finish_shouldEndWithoutASecondPrize_whenTheAuctionHadBeenFinished() {
        WorldLoopExtension.runInPass(() -> {
            auctions.finish(1, registry.handleOf(winnerId), this::newItem, () -> finished++);
            pending.getFirst()
                    .accept(new ValueOutcome.Refused<>(ItemAuctionFinishTransaction.Refusal.ALREADY_FINISHED, null));
        });

        assertThat(finished).isOne();
        assertThat(inFlight()).isFalse();
        assertThat(isAlive(created.getFirst())).isFalse();
        verify(scheduler, never()).schedule(any(Runnable.class), any(Instant.class));
    }

    @Test
    void finish_shouldLeaveTheAuctionOpen_whenTheWinnerMayNotHoldThePrize() {
        WorldLoopExtension.runInPass(() -> {
            auctions.finish(1, registry.handleOf(winnerId), this::newItem, () -> finished++);
            pending.getFirst()
                    .accept(new ValueOutcome.Refused<>(ItemAuctionFinishTransaction.Refusal.ADENA_LIMIT, null));
        });

        assertThat(finished).isZero();
        assertThat(inFlight()).isFalse();
        assertThat(isAlive(created.getFirst())).isFalse();
    }

    @Test
    void finish_shouldTryAgainLater_whileTheWinnerIsInAnotherWrite() {
        WorldLoopExtension.runInPass(() -> {
            WorldPartition.inFlightAggregates().tryBegin(winnerId);
            auctions.finish(1, registry.handleOf(winnerId), this::newItem, () -> finished++);
            WorldPartition.inFlightAggregates().end(winnerId);
        });

        assertThat(pending).as("transactions").isEmpty();
        assertThat(finished).isZero();
        assertThat(isAlive(created.getFirst())).isFalse();
        verify(scheduler).schedule(any(Runnable.class), any(Instant.class));
    }

    /** Its warehouse is in memory and will be saved: a row written beside it would be lost. */
    @Test
    void finish_shouldTryAgainLater_whileTheWinnerLeavesTheWorld() {
        final Player leaving = mock(Player.class);
        WorldLoopExtension.runInPass(() -> {
            WorldPartition.loadedCharacters().loaded(winnerId, leaving);
            WorldPartition.loadedCharacters().entered(winnerId, leaving);
            auctions.finish(1, registry.handleOf(winnerId), this::newItem, () -> finished++);
            WorldPartition.loadedCharacters().release(winnerId, leaving);
        });

        assertThat(created).isEmpty();
        assertThat(finished).isZero();
        verify(scheduler).schedule(any(Runnable.class), any(Instant.class));
    }

    @Nested
    class WinnerInTheWorld {
        private final Player winner = mock(Player.class);
        private final PlayerWarehouse warehouse = new PlayerWarehouse(winner);
        private MockedStatic<ItemData> itemData;

        @BeforeEach
        void enter() {
            final PlayerInventory bag = mock(PlayerInventory.class);
            final PlayerFreight freight = mock(PlayerFreight.class);
            when(winner.getObjectId()).thenReturn(registry.handleOf(winnerId));
            when(winner.getItemHolding()).thenReturn(new ItemHolding(() -> winnerId, _ -> {}));
            when(winner.getInventory()).thenReturn(bag);
            when(winner.getWarehouse()).thenReturn(warehouse);
            when(winner.getFreight()).thenReturn(freight);
            final ItemData templates = mock(ItemData.class);
            when(templates.getTemplate(PRIZE_ID)).thenReturn(STACKABLE);
            itemData = mockStatic(ItemData.class);
            itemData.when(ItemData::getInstance).thenReturn(templates);
            WorldLoopExtension.runInPass(() -> World.addObject(winner));
        }

        @AfterEach
        void leave() {
            itemData.close();
            WorldLoopExtension.runInPass(() -> World.removeObject(winner));
        }

        @Test
        void finish_shouldAddThePrizeToTheStackInTheWarehouse() {
            WorldLoopExtension.runInPass(() -> {
                final Item stack = stored(7);
                auctions.finish(1, winner.getObjectId(), () -> stackOf(5), () -> finished++);
                assertThat(isPending(stack)).isTrue();

                pending.getFirst().accept(new ValueOutcome.Committed<>(List.of(row(stack, 12)), null));

                assertThat(stack.getCount()).isEqualTo(12);
                assertThat(warehouse.getItems()).containsExactly(stack);
                assertThat(isPending(stack)).isFalse();
                assertThat(finished).isOne();
            });
        }

        @Test
        void finish_shouldPutThePrizeIntoTheWarehouse_whenThereIsNoneOfItsKind() {
            WorldLoopExtension.runInPass(() -> {
                auctions.finish(1, winner.getObjectId(), () -> stackOf(5), () -> finished++);
                pending.getFirst().accept(new ValueOutcome.Committed<>(List.of(row(created.getFirst(), 5)), null));

                assertThat(warehouse.getItems())
                        .singleElement()
                        .extracting(Item::getCount)
                        .isEqualTo(5L);
                assertThat(finished).isOne();
            });
        }

        /** The answer to the commit was lost: what moved is read again. */
        @Test
        void finish_shouldFollowTheRows_whenTheTransactionHadBeenCommittedBefore() {
            doAnswer(call -> {
                        call.<Consumer<Object>>getArgument(2)
                                .accept(call.<Supplier<Object>>getArgument(0).get());
                        return null;
                    })
                    .when(queries)
                    .runUntilAnswered(any(), any(), any());
            WorldLoopExtension.runInPass(() -> {
                final Item stack = stored(7);
                final CommittedItem merged = row(stack, 12);
                when(rows.rows(List.of(merged.itemId()))).thenReturn(List.of(merged));

                auctions.finish(1, winner.getObjectId(), () -> stackOf(5), () -> finished++);
                pending.getFirst()
                        .accept(new ValueOutcome.Replayed<>(
                                null,
                                null,
                                List.of(ItemMovement.builder()
                                        .holderType(HolderType.WAREHOUSE)
                                        .holderId(winnerId)
                                        .itemTemplateId(PRIZE_ID)
                                        .itemId(merged.itemId())
                                        .delta(5)
                                        .build())));

                assertThat(stack.getCount()).isEqualTo(12);
                assertThat(finished).isOne();
                assertThat(WorldPartition.inFlightAggregates().isInFlight(winnerId))
                        .isFalse();
            });
        }

        @Test
        void finish_shouldTryAgainLater_whileTheStackIsInAnotherTransfer() {
            WorldLoopExtension.runInPass(() -> {
                final Item stack = stored(7);
                final IntList handle = IntList.of(stack.getObjectId());
                WorldPartition.pendingItems().reserve(handle);
                auctions.finish(1, winner.getObjectId(), () -> stackOf(5), () -> finished++);

                assertThat(pending).as("transactions").isEmpty();
                assertThat(isPending(stack)).as("of the other transfer").isTrue();
                WorldPartition.pendingItems().release(handle);
                assertThat(LiveItems.find(created.getFirst().getObjectId())).isNull();
            });

            assertThat(finished).isZero();
            verify(scheduler).schedule(any(Runnable.class), any(Instant.class));
        }

        private Item stored(long count) {
            final Item item = new Item(registry.allocateTransient(), STACKABLE);
            item.setCount(count);
            LiveItems.add(item);
            warehouse.addItem(ItemProcessType.NONE, item, null, null);
            return item;
        }

        private Item stackOf(long count) {
            final Item item = new Item(registry.allocateTransient(), STACKABLE);
            item.setCount(count);
            LiveItems.add(item);
            created.add(item);
            return item;
        }

        private CommittedItem row(Item item, long count) {
            return CommittedItem.builder()
                    .itemId(item.getPersistentId())
                    .ownerId(winnerId)
                    .location(ItemLocation.WAREHOUSE)
                    .itemTemplateId(PRIZE_ID)
                    .count(count)
                    .elementals(List.of())
                    .version(1)
                    .build();
        }

        private static boolean isPending(Item item) {
            return WorldPartition.pendingItems().isPending(item.getObjectId());
        }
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

    private static boolean isAlive(Item item) {
        return WorldLoopExtension.callInPass(() -> LiveItems.find(item.getObjectId()) == item);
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
