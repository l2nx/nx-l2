/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.view;

import app.l2nx.highfive.data.holders.PrimeShopProductHolder;
import lombok.Builder;

/** A product in a list of the item mall. */
/** One item, sold in portions of {@code count}. */
@Builder(toBuilder = true)
public record MallProduct(
        int id, int category, int price, int itemTemplateId, int count, int weight, boolean tradable) {
    public static MallProduct of(PrimeShopProductHolder product) {
        return builder()
                .id(product.getProductId())
                .category(product.getCategory())
                .price(product.getPrice())
                .itemTemplateId(product.getItemId())
                .count(product.getItemCount())
                .weight(product.getItemWeight())
                .tradable(product.isTradable())
                .build();
    }
}
