/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop.view;

import app.l2nx.highfive.data.holders.PrimeShopProductHolder;

/** A product in a list of the item mall. */
public record MallProduct(int id, int category, int price) {
    public static MallProduct of(PrimeShopProductHolder product) {
        return new MallProduct(product.getProductId(), product.getCategory(), product.getPrice());
    }
}
