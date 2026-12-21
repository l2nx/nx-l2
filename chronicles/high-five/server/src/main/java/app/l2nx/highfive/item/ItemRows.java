/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.item;

import app.l2nx.engine.core.persistence.value.ValueRefusal;
import app.l2nx.engine.core.persistence.value.item.CommittedItemRow;
import app.l2nx.engine.core.persistence.value.item.Holder;
import app.l2nx.engine.core.persistence.value.item.HolderType;
import app.l2nx.engine.core.persistence.value.item.ItemMovement;
import app.l2nx.engine.core.persistence.value.item.ItemRowState;
import app.l2nx.engine.core.persistence.value.item.ItemTransfer;
import app.l2nx.engine.core.persistence.value.item.ReservedItem;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * An online side is written with its absolute counts from memory under an owner condition, an offline side by delta.
 * Every row update bumps the version, so a save from a memory that has not applied the move fails.
 *
 * <p>{@code adenaLimit} is the caller's refusal when an adena stack would pass the most a character may hold.
 */
public interface ItemRows {
    /** Inserts the row of an item created since its owner's last save; a row already inserted is left as it is. */
    void insertUnstored(ItemRowState row);

    /**
     * Moves reserved items of an online character into another holder of a character.
     *
     * @param online the stacks of an online target, absolute; {@code null}: an offline target, by delta with merge
     */
    ItemTransfer moveTo(Holder target, List<ReservedItem> items, List<ItemRowState> online, Enum<?> adenaLimit)
            throws ValueRefusal;

    /**
     * @param created the new item's row, carrying the holder's owner and location
     * @param online the stacks of an online target, absolute; {@code null}: an offline target, by delta with merge
     */
    ItemTransfer create(Holder target, ItemRowState created, List<ItemRowState> online, Enum<?> adenaLimit)
            throws ValueRefusal;

    /**
     * Opens the stacks a holder of a character takes arrivals into, for one transaction.
     *
     * @param online the stacks of an online target, absolute; {@code null}: an offline target, by delta with merge
     */
    Arrivals arrivals(Holder target, List<ItemRowState> online);

    /**
     * @param online the adena row of an online holder, absolute; {@code null}: an offline holder, by delta
     */
    ItemTransfer adena(Holder holder, long delta, ItemRowState online, Enum<?> adenaLimit) throws ValueRefusal;

    int countRows(Holder holder);

    void setCount(UUID itemId, UUID ownerId, long count);

    /** Committed rows, outside a transaction too (a replay). */
    List<CommittedItemRow> rows(List<UUID> itemIds);

    /** Arrivals into one holder: the stacks they merged into and what each row took. */
    interface Arrivals {
        /**
         * Merges into the holder's stack of the template; empty when the template does not stack or the holder has no
         * stack of it, and the caller moves its row in.
         */
        Optional<UUID> merge(int itemTemplateId, long count, Enum<?> adenaLimit) throws ValueRefusal;

        /** A row the caller moved in: later arrivals of a stackable template merge into it. */
        void movedIn(int itemTemplateId, UUID itemId, long count);

        ItemLocation location();

        /** The slot a row moved in takes: the inventory's, or none. */
        Integer slot();

        /** The committed rows that took arrivals, with what arrived in each. */
        List<CommittedItemRow> rows();
    }

    static ItemMovement movement(HolderType holderType, UUID holderId, int itemTemplateId, UUID itemId, long delta) {
        return ItemMovement.builder()
                .holderType(holderType)
                .holderId(holderId)
                .itemTemplateId(itemTemplateId)
                .itemId(itemId)
                .delta(delta)
                .build();
    }
}
