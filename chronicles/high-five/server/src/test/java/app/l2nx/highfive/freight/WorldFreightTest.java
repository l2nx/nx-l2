/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.freight;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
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
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.freight.repository.FreightSendTransaction;
import app.l2nx.highfive.item.ItemReservations;
import app.l2nx.highfive.item.ItemRows;
import app.l2nx.highfive.item.repository.CommittedItem;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.util.StatSet;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
                mock(ItemRows.class),
                new ValueTransactionSubmitter(
                        new Captured(),
                        mock(TaskScheduler.class),
                        WorldLoopExtension.callInPass(WorldPartition::writeBehind)),
                mock(BackgroundQueries.class));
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
        final Item item = new Item(
                registry.allocateTransient(),
                new EtcItem(new StatSet(Map.of("item_id", itemId, "name", "Stack", "is_stackable", true))));
        item.setCount(count);
        LiveItems.add(item);
        inventory.addItem(ItemProcessType.NONE, item, null, null);
        return item;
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
