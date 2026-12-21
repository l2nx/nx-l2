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
package app.l2nx.highfive.entity.itemcontainer;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.partition.WorldPartition;

@SingleWriter
public class PlayerFreight extends ItemContainer {
    private final Player owner;

    private final int ownerId;

    public PlayerFreight(int objectId) {
        owner = null;
        ownerId = objectId;
        restore();
    }

    public PlayerFreight(Player owner) {
        this.owner = owner;
        ownerId = owner.getObjectId();
    }

    // A freight of a character not loaded writes its rows at once.
    @Override
    protected ItemHolding holder() {
        return owner == null ? null : owner.getItemHolding();
    }

    @Override
    public Player getOwner() {
        WorldPartition.assertOwner();
        return owner;
    }

    @Override
    public int getOwnerId() {
        WorldPartition.assertOwner();
        return ownerId;
    }

    @Override
    public ItemLocation getBaseLocation() {
        WorldPartition.assertOwner();
        return ItemLocation.FREIGHT;
    }

    @Override
    public String getName() {
        WorldPartition.assertOwner();
        return "Freight";
    }

    @Override
    public boolean validateCapacity(long slots) {
        WorldPartition.assertOwner();
        return (liveItems().size() + slots)
                <= (owner == null
                        ? PlayerConfig.ALT_FREIGHT_SLOTS
                        : PlayerConfig.ALT_FREIGHT_SLOTS + (int) owner.calcStat(Stat.FREIGHT_LIM, 0, null, null));
    }

    @Override
    public void refreshWeight() {
        WorldPartition.assertOwner();
    }
}
