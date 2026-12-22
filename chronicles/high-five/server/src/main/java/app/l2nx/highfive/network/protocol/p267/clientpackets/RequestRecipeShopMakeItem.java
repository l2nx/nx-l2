/*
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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.managers.RecipeManager;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.LocationUtil;

public class RequestRecipeShopMakeItem extends ClientPacket {
    private int id;
    private int recipeId;

    /** What the customer saw. */
    private long price;

    @Override
    protected void readImpl() {
        id = readInt();
        recipeId = readInt();
        price = readLong();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        if (!getClient().getFloodProtectors().canManufacture()) {
            return;
        }

        final Player manufacturer = World.getPlayer(id);
        if (manufacturer == null) {
            return;
        }

        if ((manufacturer.getInstanceId() != player.getInstanceId()) && (player.getInstanceId() != -1)) {
            return;
        }

        if (PrivateStores.isOpen(player)) {
            player.sendMessage("You cannot create items while trading.");
            return;
        }

        if (PrivateStores.kindOf(manufacturer) != PrivateStoreType.MANUFACTURE) {
            // player.sendMessage("You cannot create items while trading.");
            return;
        }

        if (player.isCrafting() || manufacturer.isCrafting()) {
            player.sendMessage("You are currently in Craft Mode.");
            return;
        }

        if (LocationUtil.checkIfInRange(150, player, manufacturer, true)) {
            RecipeManager.getInstance().requestManufactureItem(manufacturer, recipeId, player, price);
        }
    }
}
