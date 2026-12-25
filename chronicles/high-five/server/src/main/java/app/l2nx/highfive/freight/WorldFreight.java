/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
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
import app.l2nx.highfive.config.GameSettings;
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
import app.l2nx.highfive.repository.References;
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

    public WorldFreight(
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
        final UUID senderId = sender.getCharacterId();
        final UUID receiverId = References.required(registry, receiverHandle);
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

        // A receiver loading, or in memory outside the world (an offline trader of the account), owns its freight
        // there.
        final Player receiver = World.getPlayer(receiverHandle);
        if (WorldPartition.loadedCharacters().isBusy(receiverId)
                || ((receiver == null)
                        && WorldPartition.loadedCharacters().find(receiverId).isPresent())
                || !WorldPartition.pendingItems().reserve(handles)) {
            onOutcome.accept(FreightOutcome.BUSY);
            return;
        }
        final IncomingTargets targets = receiver == null ? null : reserveFreight(receiver, receiverId, sent);
        if ((receiver != null) && (targets == null)) {
            reservations.release(leaving);
            onOutcome.accept(FreightOutcome.BUSY);
            return;
        }

        final FreightSendTransaction transaction = FreightSendTransaction.builder()
                .rows(rows)
                .idempotencyKey(EntityIds.next())
                .senderId(senderId)
                .receiverId(receiverId)
                .items(sent)
                .fee(feeRow)
                .feeAmount(fee)
                .receiverStacks(targets == null ? null : targets.stacks())
                .freightSlots(GameSettings.FREIGHT.get().slots())
                .build();
        final Claim claim = new Claim(sender, transaction, leaving, targets, onOutcome);
        submitter.submit(transaction, WorldPartition::offer, new ValueOutcomeHandler<>() {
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

            @Override
            public void busy() {
                release(claim);
                claim.onOutcome().accept(FreightOutcome.BUSY);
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
            reservations.applyLeaving(
                    claim.sender().getObjectId(), claim.transaction().senderId(), claim.leaving(), senderRows);
        } finally {
            try {
                if (claim.targets() != null) {
                    reservations.applyIncoming(claim.targets(), receiverRows);
                }
            } finally {
                submitter.end(claim.transaction());
                claim.onOutcome().accept(FreightOutcome.SENT);
            }
        }
    }

    private void notApplied(Claim claim, FreightOutcome outcome) {
        try {
            release(claim);
        } finally {
            submitter.end(claim.transaction());
            claim.onOutcome().accept(outcome);
        }
    }

    private void release(Claim claim) {
        reservations.release(claim.leaving());
        if (claim.targets() != null) {
            reservations.release(claim.targets());
        }
    }

    private record Claim(
            Player sender,
            FreightSendTransaction transaction,
            List<ReservedItem> leaving,
            IncomingTargets targets,
            Consumer<FreightOutcome> onOutcome) {}
}
