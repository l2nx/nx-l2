/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.data.holders.PrimeShopProductHolder;
import lombok.Builder;

/** What a buyer gets for the price of a product. */
@Builder(toBuilder = true)
public record MallProductShown(int id, int price, int itemTemplateId, int count, int weight, boolean tradable)
        implements ViewEvent {
    public static MallProductShown of(PrimeShopProductHolder product) {
        return MallProductShown.builder()
                .id(product.getProductId())
                .price(product.getPrice())
                .itemTemplateId(product.getItemId())
                .count(product.getItemCount())
                .weight(product.getItemWeight())
                .tradable(product.isTradable())
                .build();
    }
}
