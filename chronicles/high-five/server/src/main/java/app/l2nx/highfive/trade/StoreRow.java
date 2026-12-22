/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.trade;

/**
 * @param itemHandle of the item on sale; 0 in the list of a store that buys, which asks for any item of the template
 * @param count how many are still to be sold or bought
 * @param price of one piece
 */
public record StoreRow(int itemHandle, int itemTemplateId, long count, long price) {
    StoreRow withCount(long left) {
        return new StoreRow(itemHandle, itemTemplateId, left, price);
    }
}
