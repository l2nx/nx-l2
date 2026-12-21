/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.mechanics.siege.manor;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.partition.WorldPartition;

/**
 * @author xban1x
 */
@SingleWriter
public class SeedProduction {
    private final int id;
    private final long price;
    private final long startAmount;
    private long amount;

    public SeedProduction(int id, long amount, long price, long startAmount) {
        this.id = id;
        this.amount = amount;
        this.price = price;
        this.startAmount = startAmount;
    }

    public int getId() {
        WorldPartition.assertOwner();
        return id;
    }

    public long getPrice() {
        WorldPartition.assertOwner();
        return price;
    }

    public long getStartAmount() {
        WorldPartition.assertOwner();
        return startAmount;
    }

    public long getAmount() {
        WorldPartition.assertOwner();
        return amount;
    }

    public void setAmount(long amount) {
        WorldPartition.assertOwner();
        this.amount = amount;
    }

    public boolean decreaseAmount(long value) {
        WorldPartition.assertOwner();
        if ((amount - value) < 0) {
            return false;
        }

        amount -= value;
        return true;
    }
}
