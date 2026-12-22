/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.freight.repository;

import app.l2nx.engine.core.persistence.value.ValueContext;
import app.l2nx.engine.core.persistence.value.ValueRefusal;
import app.l2nx.engine.core.persistence.value.ValueTransaction;
import app.l2nx.engine.core.persistence.value.ValueTransactionType;
import app.l2nx.engine.core.persistence.value.item.CommittedItemRow;
import app.l2nx.engine.core.persistence.value.item.Holder;
import app.l2nx.engine.core.persistence.value.item.HolderType;
import app.l2nx.engine.core.persistence.value.item.IncomingTargets;
import app.l2nx.engine.core.persistence.value.item.ItemMovement;
import app.l2nx.engine.core.persistence.value.item.ItemRowState;
import app.l2nx.engine.core.persistence.value.item.ItemTransfer;
import app.l2nx.engine.core.persistence.value.item.ReservedItem;
import app.l2nx.highfive.item.ItemRows;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.Builder;

/**
 * An online receiver's stacks come from memory; an offline receiver's freight is written by delta and its capacity
 * counted in SQL.
 *
 * @param fee the sender's adena row the fee is taken from; {@code null} when the fee is 0
 * @param receiverStacks the stacks of an online receiver's freight, absolute; {@code null}: the receiver is offline
 * @param freightSlots how many rows an offline receiver's freight may hold
 */
@Builder(toBuilder = true)
public record FreightSendTransaction(
        ItemRows rows,
        UUID idempotencyKey,
        UUID senderId,
        UUID receiverId,
        List<ReservedItem> items,
        ItemRowState fee,
        long feeAmount,
        List<ItemRowState> receiverStacks,
        int freightSlots)
        implements ValueTransaction<FreightSendTransaction.Sent> {
    public enum Refusal {
        FREIGHT_FULL,
        ADENA_LIMIT
    }

    @Builder(toBuilder = true)
    public record Sent(List<CommittedItemRow> senderRows, List<CommittedItemRow> receiverRows) {
        public Sent {
            senderRows = List.copyOf(senderRows);
            receiverRows = List.copyOf(receiverRows);
        }
    }

    @Override
    public ValueTransactionType type() {
        return ValueTransactionType.FREIGHT_SEND;
    }

    @Override
    public Set<UUID> holders() {
        return Set.of(senderId, receiverId);
    }

    @Override
    public Sent execute(ValueContext context) throws ValueRefusal {
        final Holder freight = new Holder(HolderType.FREIGHT, receiverId);
        final List<ItemMovement> movements = new ArrayList<>();
        List<ReservedItem> sent = items;
        if (feeAmount > 0) {
            movements.addAll(rows.adena(Holder.inventory(senderId), -feeAmount, fee, Refusal.ADENA_LIMIT)
                    .movements());
            // Adena sent from the stack the fee came from moves from what the fee left.
            sent = items.stream()
                    .map(item -> item.row().itemId().equals(fee.itemId())
                            ? new ReservedItem(item.row().withCount(item.row().count() - feeAmount), item.count())
                            : item)
                    .toList();
        }
        final ItemTransfer moved = rows.moveTo(freight, sent, receiverStacks, Refusal.ADENA_LIMIT);
        // Counted after the move: the refusal rolls it back, and the move already merged what it could.
        if ((receiverStacks == null) && (rows.countRows(freight) > freightSlots)) {
            throw new ValueRefusal(Refusal.FREIGHT_FULL);
        }
        movements.addAll(moved.movements());
        context.recordAll(movements);
        return new Sent(rows.rows(IncomingTargets.changedItems(movements, senderId)), moved.rows());
    }
}
