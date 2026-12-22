/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import app.l2nx.highfive.data.xml.BuyListData;

public final class ShopTestObjects {
    private ShopTestObjects() {}

    public static Shops shops(BuyListData lists) {
        return new Shops(lists);
    }

    public static Multisells multisells() {
        return new Multisells();
    }
}
