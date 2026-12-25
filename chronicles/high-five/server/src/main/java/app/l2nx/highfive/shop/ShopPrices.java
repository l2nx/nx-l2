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
package app.l2nx.highfive.shop;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.custom.MerchantZeroSellPriceConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.item.ItemTemplate;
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
                ? (long) (product.getPrice() * GameSettings.RATES.get().siegeGuardPrice() * tax)
                : (long) (product.getPrice() * tax);
    }

    /** @return for all pieces of the stack, what was paid for them */
    public static long refund(Item item) {
        return resale(item) * item.getCount();
    }

    /** @return what a merchant pays for one piece */
    public static long resale(Item item) {
        return resale(item.getTemplate());
    }

    /** @return the most adena one new piece brings back: sold to a merchant as it is, or as the crystals it breaks into */
    public static long worth(ItemTemplate item) {
        if (!item.isCrystallizable()) {
            return resale(item);
        }
        final ItemTemplate crystal = ItemData.getInstance().getTemplate(item.getCrystalItemId());
        return Math.max(resale(item), item.getCrystalCount() * resale(crystal));
    }

    private static long resale(ItemTemplate item) {
        return MerchantZeroSellPriceConfig.MERCHANT_ZERO_SELL_PRICE ? 0 : item.getReferencePrice() / 2;
    }
}
