/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.itemauction.repository;

import app.l2nx.engine.core.persistence.value.ValueContext;
import app.l2nx.engine.core.persistence.value.ValueRefusal;
import app.l2nx.engine.core.persistence.value.ValueTransaction;
import app.l2nx.engine.core.persistence.value.ValueTransactionType;
import app.l2nx.engine.core.persistence.value.item.CommittedItemRow;
import app.l2nx.engine.core.persistence.value.item.Holder;
import app.l2nx.engine.core.persistence.value.item.ItemRowState;
import app.l2nx.engine.core.persistence.value.item.ItemTransfer;
import app.l2nx.highfive.item.ItemRows;
import app.l2nx.highfive.repository.auction.ItemAuctionRepository;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.Builder;

/**
 * @param warehouseStacks the stacks of an online winner's warehouse, absolute; {@code null}: the winner is offline
 */
@Builder(toBuilder = true)
public record ItemAuctionFinishTransaction(
        ItemRows rows,
        ItemAuctionRepository auctions,
        UUID idempotencyKey,
        int auctionId,
        UUID winnerId,
        ItemRowState item,
        List<ItemRowState> warehouseStacks)
        implements ValueTransaction<List<CommittedItemRow>> {
    public enum Refusal {
        ALREADY_FINISHED,
        ADENA_LIMIT
    }

    @Override
    public ValueTransactionType type() {
        return ValueTransactionType.ITEM_AUCTION_FINISH;
    }

    @Override
    public Set<UUID> holders() {
        return Set.of(winnerId);
    }

    @Override
    public List<CommittedItemRow> execute(ValueContext context) throws ValueRefusal {
        if (!auctions.finish(auctionId, winnerId)) {
            throw new ValueRefusal(Refusal.ALREADY_FINISHED);
        }
        final ItemTransfer won = rows.create(Holder.warehouse(winnerId), item, warehouseStacks, Refusal.ADENA_LIMIT);
        context.recordAll(won.movements());
        return won.rows();
    }
}
