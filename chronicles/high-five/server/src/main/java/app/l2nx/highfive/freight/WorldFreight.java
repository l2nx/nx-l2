/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.freight;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.persistence.value.ValueOutcomeHandler;
import app.l2nx.engine.core.persistence.value.ValueTransactionSubmitter;
import app.l2nx.engine.core.persistence.value.item.CommittedItemRow;
import app.l2nx.engine.core.persistence.value.item.IncomingTargets;
import app.l2nx.engine.core.persistence.value.item.ItemMovement;
import app.l2nx.engine.core.persistence.value.item.ItemRowState;
import app.l2nx.engine.core.persistence.value.item.ReservedItem;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.holders.ItemHolder;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.freight.repository.FreightSendTransaction;
import app.l2nx.highfive.item.ItemReservations;
import app.l2nx.highfive.item.ItemRows;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

/**
 * Both characters stay in flight until the outcome, so an offline receiver's character selection waits for it; memory
 * applies the commit.
 */
@Component
public class WorldFreight {
    private static WorldFreight instance;

    private final IdentityRegistry registry;
    private final ItemReservations reservations;
    private final ItemRows rows;
    private final ValueTransactionSubmitter submitter;
    private final BackgroundQueries queries;

    WorldFreight(
            IdentityRegistry registry,
            ItemReservations reservations,
            ItemRows rows,
            ValueTransactionSubmitter submitter,
            BackgroundQueries queries) {
        this.registry = registry;
        this.reservations = reservations;
        this.rows = rows;
        this.submitter = submitter;
        this.queries = queries;
        instance = this;
    }

    // TODO: remove getInstance when callers receive the bean through their constructor (#41).
    public static WorldFreight getInstance() {
        return instance;
    }

    /**
     * Sends items the caller checked as freightable and takes the fee in the same transaction.
     *
     * @param onOutcome called once, on the loop
     */
    public void send(
            Player sender, int receiverHandle, List<ItemHolder> items, long fee, Consumer<FreightOutcome> onOutcome) {
        WorldPartition.assertOwner();
        final UUID senderId = registry.idOf(sender.getObjectId());
        final UUID receiverId = registry.idOf(receiverHandle);
        final List<ReservedItem> sent = new ArrayList<>(items.size());
        final IntSet handles = new IntOpenHashSet();
        for (ItemHolder held : items) {
            final Item item = sender.getInventory().getItemByObjectId(held.getId());
            if ((item == null) || !handles.add(item.getObjectId())) {
                onOutcome.accept(FreightOutcome.BUSY);
                return;
            }
            sent.add(new ReservedItem(reservations.row(senderId, item), held.getCount()));
        }
        final List<ReservedItem> leaving = new ArrayList<>(sent);
        ItemRowState feeRow = null;
        if (fee > 0) {
            // The caller checked the balance against the fee, so the adena stack exists.
            final Item adena = sender.getInventory().getAdenaInstance();
            feeRow = reservations.row(senderId, adena);
            handles.add(adena.getObjectId());
            leaving.add(new ReservedItem(feeRow, fee));
        }

        if (!begin(senderId, receiverId, receiverHandle)) {
            onOutcome.accept(FreightOutcome.BUSY);
            return;
        }
        if (!WorldPartition.pendingItems().reserve(handles)) {
            end(senderId, receiverId);
            onOutcome.accept(FreightOutcome.BUSY);
            return;
        }
        final Player receiver = World.getPlayer(receiverHandle);
        final IncomingTargets targets = receiver == null ? null : reserveFreight(receiver, receiverId, sent);
        if ((receiver != null) && (targets == null)) {
            reservations.release(leaving);
            end(senderId, receiverId);
            onOutcome.accept(FreightOutcome.BUSY);
            return;
        }

        final Claim claim = new Claim(sender, senderId, receiverId, leaving, targets, onOutcome);
        submitter.submit(
                FreightSendTransaction.builder()
                        .rows(rows)
                        .idempotencyKey(EntityIds.next())
                        .senderId(senderId)
                        .receiverId(receiverId)
                        .items(sent)
                        .fee(feeRow)
                        .feeAmount(fee)
                        .receiverStacks(targets == null ? null : targets.stacks())
                        .freightSlots(PlayerConfig.ALT_FREIGHT_SLOTS)
                        .build(),
                WorldPartition::offer,
                new ValueOutcomeHandler<>() {
                    @Override
                    public void committed(FreightSendTransaction.Sent result) {
                        applied(claim, result.senderRows(), result.receiverRows());
                    }

                    @Override
                    public void replayed(UUID subjectId, List<ItemMovement> movements) {
                        final List<UUID> senderItems = IncomingTargets.changedItems(movements, senderId);
                        final List<UUID> receiverItems = IncomingTargets.changedItems(movements, receiverId);
                        queries.runUntilAnswered(
                                () -> List.of(rows.rows(senderItems), rows.rows(receiverItems)),
                                WorldPartition::offer,
                                read -> applied(claim, read.getFirst(), read.getLast()));
                    }

                    @Override
                    public void refused(Enum<?> reason, String param) {
                        notApplied(claim, FreightOutcome.FREIGHT_FULL);
                    }

                    @Override
                    public void failed() {
                        notApplied(claim, FreightOutcome.BUSY);
                    }
                });
    }

    private IncomingTargets reserveFreight(Player receiver, UUID receiverId, List<ReservedItem> sent) {
        final List<ItemRowState> stacks = new ArrayList<>();
        final IntSet handles = new IntOpenHashSet();
        final IntSet newStacks = new IntOpenHashSet();
        for (ReservedItem item : sent) {
            final ItemTemplate template =
                    ItemData.getInstance().getTemplate(item.row().itemTemplateId());
            if ((template == null) || !template.isStackable()) {
                continue;
            }
            final Item stack = receiver.getFreight().getItemByItemIdIncludingPending(template.getId());
            if (stack == null) {
                newStacks.add(template.getId());
            } else if (handles.add(stack.getObjectId())) {
                stacks.add(reservations.row(receiverId, stack));
            }
        }
        return reservations.reserveIncoming(receiver.getObjectId(), receiverId, stacks, null, newStacks);
    }

    // Each apply releases its marks first, so a failing one leaves nothing reserved.
    private void applied(Claim claim, List<CommittedItemRow> senderRows, List<CommittedItemRow> receiverRows) {
        try {
            reservations.applyLeaving(claim.sender().getObjectId(), claim.senderId(), claim.leaving(), senderRows);
        } finally {
            try {
                if (claim.targets() != null) {
                    reservations.applyIncoming(claim.targets(), receiverRows);
                }
            } finally {
                end(claim.senderId(), claim.receiverId());
                claim.onOutcome().accept(FreightOutcome.SENT);
            }
        }
    }

    private void notApplied(Claim claim, FreightOutcome outcome) {
        try {
            reservations.release(claim.leaving());
            if (claim.targets() != null) {
                reservations.release(claim.targets());
            }
        } finally {
            end(claim.senderId(), claim.receiverId());
            claim.onOutcome().accept(outcome);
        }
    }

    // Both characters or neither. A receiver loading, or in memory outside the world (an offline trader of the
    // account), owns its freight there.
    private static boolean begin(UUID senderId, UUID receiverId, int receiverHandle) {
        if (!beginOne(senderId)) {
            return false;
        }
        if (WorldPartition.loadedCharacters().isBusy(receiverId)
                || ((World.getPlayer(receiverHandle) == null)
                        && WorldPartition.loadedCharacters().find(receiverId).isPresent())
                || !beginOne(receiverId)) {
            WorldPartition.inFlightAggregates().end(senderId);
            return false;
        }
        return true;
    }

    private static boolean beginOne(UUID characterId) {
        return !WorldPartition.writeBehind().isLinked(characterId)
                && WorldPartition.inFlightAggregates().tryBegin(characterId);
    }

    private static void end(UUID senderId, UUID receiverId) {
        WorldPartition.inFlightAggregates().end(senderId);
        WorldPartition.inFlightAggregates().end(receiverId);
    }

    private record Claim(
            Player sender,
            UUID senderId,
            UUID receiverId,
            List<ReservedItem> leaving,
            IncomingTargets targets,
            Consumer<FreightOutcome> onOutcome) {}
}
