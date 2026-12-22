/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import lombok.Getter;
import lombok.Setter;

/** What a store sells or buys, in the order its owner has put it. */
@Getter
public final class StoreList {
    private List<StoreRow> rows = List.of();
    /** Another one each time the owner fills the list anew. */
    private Object edition = new Object();
    /** The text over the head of the owner, {@code null} without one. */
    @Setter
    private String title;
    /** A customer buys all of it or nothing. */
    @Setter
    private boolean soldAsAWhole;

    StoreList() {}

    public boolean isEmpty() {
        return rows.isEmpty();
    }

    public void clear() {
        rows = List.of();
        edition = new Object();
    }

    void add(StoreRow row) {
        final List<StoreRow> longer = new ArrayList<>(rows);
        longer.add(row);
        rows = List.copyOf(longer);
    }

    /** @return {@code null} when no such item is on sale */
    public StoreRow rowOfItem(int itemHandle) {
        return rows.stream()
                .filter(row -> row.itemHandle() == itemHandle)
                .findFirst()
                .orElse(null);
    }

    /** @return {@code null} when the store does not ask for it */
    public StoreRow rowOfTemplate(int itemTemplateId) {
        return rows.stream()
                .filter(row -> row.itemTemplateId() == itemTemplateId)
                .findFirst()
                .orElse(null);
    }

    /** @param dealt one of the rows, the very same */
    void take(StoreRow dealt, long count) {
        change(row -> row == dealt ? row.withCount(row.count() - count) : row);
    }

    /** Rows with nothing left disappear. */
    void change(UnaryOperator<StoreRow> change) {
        rows = rows.stream().map(change).filter(row -> row.count() > 0).toList();
    }
}
