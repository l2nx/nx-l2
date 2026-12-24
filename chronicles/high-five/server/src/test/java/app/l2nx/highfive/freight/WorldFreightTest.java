/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.freight;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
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
import app.l2nx.engine.core.persistence.value.item.HolderType;
import app.l2nx.engine.core.persistence.value.item.ItemMovement;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.freight.repository.FreightSendTransaction;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.item.ItemReservations;
import app.l2nx.highfive.item.ItemRows;
import app.l2nx.highfive.item.PlayerFreight;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.item.PlayerWarehouse;
import app.l2nx.highfive.item.repository.CommittedItem;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.ints.IntList;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.MockedStatic;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class WorldFreightTest {
    private static final int ARROW_ID = 20_000_080;
    private static final long FEE = 10;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final UUID senderId = EntityIds.next();
    private final UUID receiverId = EntityIds.next();
    private final Player sender = mock(Player.class);
    private final PlayerInventory inventory = new PlayerInventory(sender);
    private final List<Consumer<ValueOutcome<FreightSendTransaction.Sent>>> pending = new ArrayList<>();
    private final List<FreightOutcome> actual = new ArrayList<>();
    private final ItemRows rows = mock(ItemRows.class);
    private final BackgroundQueries queries = mock(BackgroundQueries.class);
    private WorldFreight freight;

    enum Outcome {
        COMMITTED(FreightOutcome.SENT, 0, 90),
        REFUSED(FreightOutcome.FREIGHT_FULL, 5, 100),
        FAILED(FreightOutcome.BUSY, 5, 100);

        private final FreightOutcome told;
        private final long arrowsLeft;
        private final long adenaLeft;

        Outcome(FreightOutcome told, long arrowsLeft, long adenaLeft) {
            this.told = told;
            this.arrowsLeft = arrowsLeft;
            this.adenaLeft = adenaLeft;
        }
    }

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        new IdManager(registry);
        new ItemManager(mock(ItemRepository.class), registry, mock(WorldMail.class), mock(BackgroundQueries.class));
        final Field field = Player.class.getDeclaredField("inventory");
        field.setAccessible(true);
        field.set(sender, inventory);
        when(sender.getObjectId()).thenReturn(registry.handleOf(senderId));
        when(sender.getCharacterId()).thenReturn(senderId);
        when(sender.getInventory()).thenReturn(inventory);
        when(sender.getItemHolding()).thenReturn(new ItemHolding(() -> senderId, _ -> {}));
        freight = new WorldFreight(
                registry,
                new ItemReservations(registry),
                rows,
                new ValueTransactionSubmitter(
                        new Captured(),
                        mock(TaskScheduler.class),
                        WorldLoopExtension.callInPass(WorldPartition::writeBehind)),
                queries);
    }

    /** The next registry gives the same handles again. */
    @AfterEach
    void forgetTheItems() {
        WorldLoopExtension.runInPass(LiveItems::forgetAll);
    }

    /** What is refused before the transaction moves nothing and holds nobody. */
    @Nested
    class Busy {
        private final Player leaving = mock(Player.class);

        @Test
        void send_shouldRefuse_whenAnItemIsNotHeldOrNamedTwice() {
            WorldLoopExtension.runInPass(() -> {
                final int arrows = held(ARROW_ID, 5).getObjectId();
                held(Inventory.ADENA_ID, 100);

                send(new ItemHolder(arrows, 1), new ItemHolder(arrows + 1_000, 1));
                send(new ItemHolder(arrows, 1), new ItemHolder(arrows, 1));

                assertNothingHappened(2, arrows);
            });
        }

        @Test
        void send_shouldRefuse_whileTheReceiverLoadsOrLeaves() {
            WorldLoopExtension.runInPass(() -> {
                final int arrows = held(ARROW_ID, 5).getObjectId();
                held(Inventory.ADENA_ID, 100);

                WorldPartition.loadedCharacters().startLoading(receiverId);
                send(new ItemHolder(arrows, 5));
                WorldPartition.loadedCharacters().loadEnded(receiverId);

                WorldPartition.loadedCharacters().loaded(receiverId, leaving);
                send(new ItemHolder(arrows, 5));
                WorldPartition.loadedCharacters().entered(receiverId, leaving);
                send(new ItemHolder(arrows, 5));
                WorldPartition.loadedCharacters().release(receiverId, leaving);

                assertNothingHappened(3, arrows);
            });
        }

        @Test
        void send_shouldRefuse_whenAnItemIsInAnotherTransfer() {
            WorldLoopExtension.runInPass(() -> {
                final IntList arrows = IntList.of(held(ARROW_ID, 5).getObjectId());
                held(Inventory.ADENA_ID, 100);

                WorldPartition.pendingItems().reserve(arrows);
                send(new ItemHolder(arrows.getInt(0), 5));
                WorldPartition.pendingItems().release(arrows);

                assertNothingHappened(1, arrows.getInt(0));
            });
        }

        @Test
        void send_shouldReleaseTheItems_whenTheReceiverIsInAnotherWrite() {
            WorldLoopExtension.runInPass(() -> {
                final int arrows = held(ARROW_ID, 5).getObjectId();
                held(Inventory.ADENA_ID, 100);

                WorldPartition.inFlightAggregates().tryBegin(receiverId);
                send(new ItemHolder(arrows, 5));
                WorldPartition.inFlightAggregates().end(receiverId);

                assertNothingHappened(1, arrows);
            });
        }

        private void assertNothingHappened(int refusals, int arrows) {
            assertThat(actual).hasSize(refusals).containsOnly(FreightOutcome.BUSY);
            assertThat(pending).as("transactions").isEmpty();
            assertThat(count(arrows)).isEqualTo(5);
            assertThat(pending(arrows)).isFalse();
            assertThat(pending(inventory.getAdenaInstance().getObjectId())).isFalse();
            assertThat(List.of(inFlight(senderId), inFlight(receiverId))).containsOnly(false);
        }
    }

    @Test
    void send_shouldLeaveTheAdenaAlone_whenItCostsNothing() {
        WorldLoopExtension.runInPass(() -> {
            final int arrows = held(ARROW_ID, 5).getObjectId();
            final int adena = held(Inventory.ADENA_ID, 100).getObjectId();

            freight.send(sender, registry.handleOf(receiverId), List.of(new ItemHolder(arrows, 5)), 0, actual::add);

            assertThat(pending(arrows)).isTrue();
            assertThat(pending(adena)).isFalse();
            pending.getFirst().accept(answer(Outcome.FAILED, arrows, adena));
        });
    }

    /** The freight is in memory then, and follows the rows. */
    @Nested
    class ToSomebodyInTheWorld {
        private final Player receiver = mock(Player.class);
        private final PlayerFreight stored = new PlayerFreight(receiver);
        private MockedStatic<ItemData> itemData;

        @BeforeEach
        void enter() {
            final PlayerInventory bag = mock(PlayerInventory.class);
            final PlayerWarehouse warehouse = mock(PlayerWarehouse.class);
            when(receiver.getObjectId()).thenReturn(registry.handleOf(receiverId));
            when(receiver.getItemHolding()).thenReturn(new ItemHolding(() -> receiverId, _ -> {}));
            when(receiver.getInventory()).thenReturn(bag);
            when(receiver.getWarehouse()).thenReturn(warehouse);
            when(receiver.getFreight()).thenReturn(stored);
            final ItemData templates = mock(ItemData.class);
            when(templates.getTemplate(ARROW_ID)).thenReturn(stackable(ARROW_ID));
            itemData = mockStatic(ItemData.class);
            itemData.when(ItemData::getInstance).thenReturn(templates);
            WorldLoopExtension.runInPass(() -> {
                World.addObject(sender);
                World.addObject(receiver);
            });
        }

        @AfterEach
        void leave() {
            itemData.close();
            WorldLoopExtension.runInPass(() -> {
                World.removeObject(sender);
                World.removeObject(receiver);
            });
        }

        @Test
        void send_shouldAddToTheStackOfTheReceiver() {
            WorldLoopExtension.runInPass(() -> {
                final int arrows = held(ARROW_ID, 20).getObjectId();
                final int adena = held(Inventory.ADENA_ID, 100).getObjectId();
                final int theirs = put(stored, ARROW_ID, 7).getObjectId();

                send(new ItemHolder(arrows, 5));
                assertThat(pending(theirs)).isTrue();
                pending.getFirst()
                        .accept(new ValueOutcome.Committed<>(
                                new FreightSendTransaction.Sent(
                                        List.of(left(arrows, ARROW_ID, 15), left(adena, Inventory.ADENA_ID, 90)),
                                        List.of(arrived(theirs, 12))),
                                null));

                assertThat(actual).containsExactly(FreightOutcome.SENT);
                assertThat(count(arrows)).isEqualTo(15);
                assertThat(count(adena)).isEqualTo(90);
                assertThat(stored.getItemByObjectId(theirs).getCount()).isEqualTo(12);
                assertThat(List.of(pending(arrows), pending(adena), pending(theirs)))
                        .containsOnly(false);
            });
        }

        @Test
        void send_shouldPutTheItemIntoTheFreight_whenTheReceiverHasNoneOfItsKind() {
            WorldLoopExtension.runInPass(() -> {
                final int arrows = held(ARROW_ID, 5).getObjectId();
                final int adena = held(Inventory.ADENA_ID, 100).getObjectId();
                final CommittedItem moved = arrived(arrows, 5);

                send(new ItemHolder(arrows, 5));
                pending.getFirst()
                        .accept(new ValueOutcome.Committed<>(
                                new FreightSendTransaction.Sent(
                                        List.of(left(adena, Inventory.ADENA_ID, 90), moved), List.of(moved)),
                                null));

                assertThat(inventory.getInventoryItemCount(ARROW_ID, -1)).isZero();
                assertThat(stored.getItems()).singleElement().satisfies(item -> {
                    assertThat(item.getId()).isEqualTo(ARROW_ID);
                    assertThat(item.getCount()).isEqualTo(5);
                });
            });
        }

        @Test
        void send_shouldReleaseTheSender_whenTheStackOfTheReceiverIsInAnotherTransfer() {
            WorldLoopExtension.runInPass(() -> {
                final int arrows = held(ARROW_ID, 5).getObjectId();
                final int adena = held(Inventory.ADENA_ID, 100).getObjectId();
                final IntList theirs = IntList.of(put(stored, ARROW_ID, 7).getObjectId());

                WorldPartition.pendingItems().reserve(theirs);
                send(new ItemHolder(arrows, 5));

                assertThat(actual).containsExactly(FreightOutcome.BUSY);
                assertThat(pending).as("transactions").isEmpty();
                assertThat(List.of(pending(arrows), pending(adena))).containsOnly(false);
                assertThat(pending(theirs.getInt(0)))
                        .as("of the other transfer")
                        .isTrue();
                WorldPartition.pendingItems().release(theirs);
            });
        }

        /** The answer to the commit was lost: what moved is read again. */
        @Test
        void send_shouldFollowTheRows_whenTheTransactionHadBeenCommittedBefore() {
            doAnswer(call -> {
                        call.<Consumer<Object>>getArgument(2)
                                .accept(call.<Supplier<Object>>getArgument(0).get());
                        return null;
                    })
                    .when(queries)
                    .runUntilAnswered(any(), any(), any());
            WorldLoopExtension.runInPass(() -> {
                final int arrows = held(ARROW_ID, 20).getObjectId();
                final int adena = held(Inventory.ADENA_ID, 100).getObjectId();
                final int theirs = put(stored, ARROW_ID, 7).getObjectId();
                final CommittedItem arrowsLeft = left(arrows, ARROW_ID, 15);
                final CommittedItem adenaLeft = left(adena, Inventory.ADENA_ID, 90);
                final CommittedItem taken = arrived(theirs, 12);
                when(rows.rows(List.of(adenaLeft.itemId(), arrowsLeft.itemId())))
                        .thenReturn(List.of(adenaLeft, arrowsLeft));
                when(rows.rows(List.of(taken.itemId()))).thenReturn(List.of(taken));

                send(new ItemHolder(arrows, 5));
                pending.getFirst()
                        .accept(new ValueOutcome.Replayed<>(
                                null,
                                null,
                                List.of(
                                        movement(HolderType.INVENTORY, senderId, adenaLeft, -FEE),
                                        movement(HolderType.INVENTORY, senderId, arrowsLeft, -5),
                                        movement(HolderType.FREIGHT, receiverId, taken, 5))));

                assertThat(actual).containsExactly(FreightOutcome.SENT);
                assertThat(count(arrows)).isEqualTo(15);
                assertThat(count(adena)).isEqualTo(90);
                assertThat(stored.getItemByObjectId(theirs).getCount()).isEqualTo(12);
                assertThat(List.of(inFlight(senderId), inFlight(receiverId))).containsOnly(false);
            });
        }

        private CommittedItem left(int handle, int itemId, long count) {
            return row(handle, itemId, count)
                    .ownerId(senderId)
                    .location(ItemLocation.INVENTORY)
                    .build();
        }

        private CommittedItem arrived(int handle, long count) {
            return row(handle, ARROW_ID, count)
                    .ownerId(receiverId)
                    .location(ItemLocation.FREIGHT)
                    .build();
        }

        private static ItemMovement movement(HolderType type, UUID holder, CommittedItem row, long delta) {
            return ItemMovement.builder()
                    .holderType(type)
                    .holderId(holder)
                    .itemTemplateId(row.itemTemplateId())
                    .itemId(row.itemId())
                    .delta(delta)
                    .build();
        }
    }

    private void send(ItemHolder... items) {
        freight.send(sender, registry.handleOf(receiverId), List.of(items), FEE, actual::add);
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Outcome.class)
    void send_shouldHoldBothCharactersAndTheItems_untilTheOutcomeReleasesThem(Outcome outcome) {
        final int[] handles = WorldLoopExtension.callInPass(() -> {
            World.addObject(sender);
            final int arrows = held(ARROW_ID, 5).getObjectId();
            final int adena = held(Inventory.ADENA_ID, 100).getObjectId();
            freight.send(sender, registry.handleOf(receiverId), List.of(new ItemHolder(arrows, 5)), FEE, actual::add);
            return new int[] {arrows, adena};
        });

        assertThat(WorldLoopExtension.callInPass(() ->
                        List.of(inFlight(senderId), inFlight(receiverId), pending(handles[0]), pending(handles[1]))))
                .as("in flight")
                .containsOnly(true);

        WorldLoopExtension.runInPass(() -> {
            pending.getFirst().accept(answer(outcome, handles[0], handles[1]));
            World.removeObject(sender);
        });

        assertThat(WorldLoopExtension.callInPass(() ->
                        List.of(inFlight(senderId), inFlight(receiverId), pending(handles[0]), pending(handles[1]))))
                .as("after the outcome")
                .containsOnly(false);
        assertThat(actual).containsExactly(outcome.told);
        assertThat(WorldLoopExtension.callInPass(() -> List.of(count(handles[0]), count(handles[1]))))
                .as("arrows and adena of the sender")
                .containsExactly(outcome.arrowsLeft, outcome.adenaLeft);
    }

    private ValueOutcome<FreightSendTransaction.Sent> answer(Outcome outcome, int arrows, int adena) {
        return switch (outcome) {
            case COMMITTED -> {
                final CommittedItem sent = row(arrows, ARROW_ID, 5)
                        .ownerId(receiverId)
                        .location(ItemLocation.FREIGHT)
                        .build();
                final CommittedItem paidFrom = row(adena, Inventory.ADENA_ID, 90)
                        .ownerId(senderId)
                        .location(ItemLocation.INVENTORY)
                        .build();
                yield new ValueOutcome.Committed<>(
                        new FreightSendTransaction.Sent(List.of(paidFrom, sent), List.of(sent)), null);
            }
            case REFUSED -> new ValueOutcome.Refused<>(FreightSendTransaction.Refusal.FREIGHT_FULL, null);
            case FAILED -> new ValueOutcome.Failed<>(new IllegalStateException("lost"));
        };
    }

    private CommittedItem.CommittedItemBuilder row(int handle, int itemId, long count) {
        return CommittedItem.builder()
                .itemId(registry.assignId(handle))
                .itemTemplateId(itemId)
                .count(count)
                .elementals(List.of())
                .version(1);
    }

    private long count(int handle) {
        final Item item = inventory.getItemByObjectId(handle);
        return item == null ? 0 : item.getCount();
    }

    private Item held(int itemId, long count) {
        return put(inventory, itemId, count);
    }

    private Item put(ItemContainer container, int itemId, long count) {
        final Item item = new Item(registry.allocateTransient(), stackable(itemId));
        item.setCount(count);
        LiveItems.add(item);
        container.addItem(ItemProcessType.NONE, item, null, null);
        return item;
    }

    private static EtcItem stackable(int itemId) {
        return new EtcItem(new StatSet(Map.of("item_id", itemId, "name", "Stack", "is_stackable", true)));
    }

    private static boolean inFlight(UUID characterId) {
        return WorldPartition.inFlightAggregates().isInFlight(characterId);
    }

    private static boolean pending(int handle) {
        return WorldPartition.pendingItems().isPending(handle);
    }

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
