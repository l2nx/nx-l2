/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.config.custom.MerchantZeroSellPriceConfig;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.type.EtcItemType;
import app.l2nx.highfive.mechanics.buylist.Product;

/** The only place that knows a price, so that a player pays what the window says. */
public final class ShopPrices {
    private ShopPrices() {}

    /** @return for one piece, all taxes included */
    public static long offer(Product product, int taxPercent) {
        final double tax = 1 + (taxPercent / 100.0);
        // The posting tickets of mercenaries.
        return product.getItem().getItemType() == EtcItemType.CASTLE_GUARD
                ? (long) (product.getPrice() * RatesConfig.RATE_SIEGE_GUARDS_PRICE * tax)
                : (long) (product.getPrice() * tax);
    }

    /** @return for all pieces of the stack, what was paid for them */
    public static long refund(Item item) {
        return resale(item) * item.getCount();
    }

    /** @return what a merchant pays for one piece */
    public static long resale(Item item) {
        return MerchantZeroSellPriceConfig.MERCHANT_ZERO_SELL_PRICE ? 0 : item.getReferencePrice() / 2;
    }
}
