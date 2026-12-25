/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.itemauction;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.persistence.ScheduledRetry;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.persistence.value.ValueOutcomeHandler;
import app.l2nx.engine.core.persistence.value.ValueTransactionSubmitter;
import app.l2nx.engine.core.persistence.value.item.CommittedItemRow;
import app.l2nx.engine.core.persistence.value.item.IncomingTargets;
import app.l2nx.engine.core.persistence.value.item.ItemMovement;
import app.l2nx.engine.core.persistence.value.item.ItemRowState;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.item.ItemReservations;
import app.l2nx.highfive.item.ItemRows;
import app.l2nx.highfive.itemauction.repository.ItemAuctionFinishTransaction;
import app.l2nx.highfive.itemauction.repository.ItemAuctionRepository;
import app.l2nx.highfive.partition.OfflineRows;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.References;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class WorldItemAuctions {
    private static WorldItemAuctions instance;

    private final IdentityRegistry registry;
    private final ItemReservations reservations;
    private final ItemRows rows;
    private final ItemAuctionRepository auctions;
    private final ValueTransactionSubmitter submitter;
    private final BackgroundQueries queries;
    private final TaskScheduler scheduler;

    WorldItemAuctions(
            IdentityRegistry registry,
            ItemReservations reservations,
            ItemRows rows,
            ItemAuctionRepository auctions,
            ValueTransactionSubmitter submitter,
            BackgroundQueries queries,
            TaskScheduler scheduler) {
        this.registry = registry;
        this.reservations = reservations;
        this.rows = rows;
        this.auctions = auctions;
        this.submitter = submitter;
        this.queries = queries;
        this.scheduler = scheduler;
        instance = this;
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static WorldItemAuctions getInstance() {
        return instance;
    }

    public void finish(int auctionId, int winnerHandle, Supplier<Item> newItem, Runnable onFinished) {
        WorldPartition.assertOwner();
        final Attempt attempt = new Attempt(
                auctionId,
                winnerHandle,
                References.required(registry, winnerHandle),
                newItem,
                onFinished,
                new ScheduledRetry(scheduler, "Finish of item auction " + auctionId));
        OfflineRows.whenSettled(winnerHandle, () -> start(attempt));
    }

    private void start(Attempt attempt) {
        final UUID winnerId = attempt.winnerId();
        // A winner still saving after logout owns its warehouse in memory: no delta write, no reservation.
        final boolean outsideWorld = (World.getPlayer(attempt.winnerHandle()) == null)
                && WorldPartition.loadedCharacters().find(winnerId).isPresent();
        if (outsideWorld) {
            retry(attempt, new IllegalStateException("Winner " + winnerId + " is leaving the world"));
            return;
        }
        final Item item = attempt.newItem().get();
        item.setOwnerId(attempt.winnerHandle());
        item.setItemLocation(ItemLocation.WAREHOUSE);
        final ItemRowState row = reservations.row(winnerId, item);
        final Player winner = World.getPlayer(attempt.winnerHandle());
        final IncomingTargets targets = winner == null ? null : reserveWarehouse(winner, winnerId, item);
        if ((winner != null) && (targets == null)) {
            LiveItems.remove(item);
            retry(attempt, new IllegalStateException("A warehouse stack of " + winnerId + " is pending"));
            return;
        }

        final ItemAuctionFinishTransaction finish = ItemAuctionFinishTransaction.builder()
                .rows(rows)
                .auctions(auctions)
                .idempotencyKey(EntityIds.next())
                .auctionId(attempt.auctionId())
                .winnerId(winnerId)
                .item(row)
                .warehouseStacks(targets == null ? null : targets.stacks())
                .build();
        submitter.submit(finish, WorldPartition::offer, new ValueOutcomeHandler<>() {
            @Override
            public void committed(List<CommittedItemRow> result) {
                delivered(attempt, finish, item, targets, result);
            }

            @Override
            public void replayed(UUID subjectId, List<ItemMovement> movements) {
                final List<UUID> itemIds = IncomingTargets.changedItems(movements, winnerId);
                queries.runUntilAnswered(
                        () -> rows.rows(itemIds),
                        WorldPartition::offer,
                        read -> delivered(attempt, finish, item, targets, read));
            }

            @Override
            public void refused(Enum<?> reason, String param) {
                notDelivered(finish, item, targets);
                if (reason == ItemAuctionFinishTransaction.Refusal.ALREADY_FINISHED) {
                    // An earlier attempt committed and its answer was lost: the item is in the warehouse.
                    attempt.onFinished().run();
                } else {
                    log.error("Item auction {} not finished: {}", attempt.auctionId(), reason);
                }
            }

            @Override
            public void failed() {
                notDelivered(finish, item, targets);
                retry(attempt, new IllegalStateException("The finish did not commit"));
            }

            @Override
            public void busy() {
                release(item, targets);
                retry(attempt, new IllegalStateException("Winner " + winnerId + " is in another write"));
            }
        });
    }

    private IncomingTargets reserveWarehouse(Player winner, UUID winnerId, Item item) {
        final List<ItemRowState> stacks = new ArrayList<>();
        final IntSet newStacks = new IntOpenHashSet();
        if (item.isStackable()) {
            final Item stack = winner.getWarehouse().getItemByItemIdIncludingPending(item.getId());
            if (stack == null) {
                newStacks.add(item.getId());
            } else {
                stacks.add(reservations.row(winnerId, stack));
            }
        }
        return reservations.reserveIncoming(winner.getObjectId(), winnerId, stacks, null, newStacks);
    }

    private void delivered(
            Attempt attempt,
            ItemAuctionFinishTransaction finish,
            Item item,
            IncomingTargets targets,
            List<CommittedItemRow> committed) {
        LiveItems.remove(item);
        try {
            if (targets != null) {
                reservations.applyIncoming(targets, committed);
            }
        } finally {
            submitter.end(finish);
            attempt.onFinished().run();
        }
    }

    private void notDelivered(ItemAuctionFinishTransaction finish, Item item, IncomingTargets targets) {
        try {
            release(item, targets);
        } finally {
            submitter.end(finish);
        }
    }

    private void release(Item item, IncomingTargets targets) {
        LiveItems.remove(item);
        if (targets != null) {
            reservations.release(targets);
        }
    }

    private void retry(Attempt attempt, Throwable cause) {
        attempt.retry()
                .again(
                        () -> WorldPartition.offer(
                                () -> OfflineRows.whenSettled(attempt.winnerHandle(), () -> start(attempt))),
                        cause);
    }

    private record Attempt(
            int auctionId,
            int winnerHandle,
            UUID winnerId,
            Supplier<Item> newItem,
            Runnable onFinished,
            ScheduledRetry retry) {}
}
