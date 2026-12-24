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
