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
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerRefund;
import java.util.List;

/** What a player has sold and may take back, until they leave the game. */
public final class Refunds {
    private static final ComponentKey<Sold> SOLD = ComponentKey.of(Sold.class);

    private Refunds() {}

    private record Sold(PlayerRefund things) {}

    /** @return in the order they were sold; nothing on a server that gives nothing back */
    public static List<Item> itemsOf(Player player) {
        final Sold sold = SOLD.get(player);
        return (sold == null) || !GameSettings.SHOP.get().buyingBack()
                ? List.of()
                : List.copyOf(sold.things().getItems());
    }

    /** Where a sold thing goes. */
    public static PlayerRefund of(Player player) {
        Sold sold = SOLD.get(player);
        if (sold == null) {
            sold = new Sold(new PlayerRefund(player));
            SOLD.attach(player, sold);
        }
        return sold.things();
    }

    public static void clear(Player player) {
        final Sold sold = SOLD.get(player);
        if (sold != null) {
            sold.things().deleteMe();
            SOLD.detach(player);
        }
    }
}
