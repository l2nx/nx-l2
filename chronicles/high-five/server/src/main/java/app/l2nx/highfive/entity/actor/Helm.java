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
package app.l2nx.highfive.entity.actor;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldPartition;

/** Of the airship of a clan: an object of its own for the clients, who holds it, and the fuel. */
@SingleWriter
public final class Helm {
    public static final int MAX_FUEL = 600;

    /** What the captain is shown to hold. */
    public static final int ITEM = 13556;

    private final int clanId;
    private int handle = IdManager.getInstance().getNextId();
    private Player captain;
    private int fuel;
    private boolean summonPaid;

    public Helm(int clanId) {
        this.clanId = clanId;
    }

    public int clanId() {
        WorldPartition.assertOwner();
        return clanId;
    }

    public int handle() {
        WorldPartition.assertOwner();
        return handle;
    }

    /** Before the next airship of the clan: clients may still know the handle of the last one. */
    public void refreshHandle() {
        WorldPartition.assertOwner();
        IdManager.getInstance().releaseId(handle);
        handle = IdManager.getInstance().getNextId();
    }

    /** @return {@code null} while the helm is free */
    public Player captain() {
        WorldPartition.assertOwner();
        return captain;
    }

    public void setCaptain(Player captain) {
        WorldPartition.assertOwner();
        this.captain = captain;
    }

    public int fuel() {
        WorldPartition.assertOwner();
        return fuel;
    }

    public void setFuel(int fuel) {
        WorldPartition.assertOwner();
        this.fuel = Math.clamp(fuel, 0, MAX_FUEL);
    }

    /** From the payment until the airship is put away, also over a restart of the server, which takes the airship away. */
    public boolean isSummonPaid() {
        WorldPartition.assertOwner();
        return summonPaid;
    }

    public void setSummonPaid(boolean summonPaid) {
        WorldPartition.assertOwner();
        this.summonPaid = summonPaid;
    }

    /** Whether the player steers the airship it is on. */
    public static boolean isHeldBy(Player player) {
        WorldPartition.assertOwner();
        final Vehicle vehicle = Vehicle.of(player);
        return (vehicle != null) && (vehicle.helm() != null) && (vehicle.helm().captain() == player);
    }
}
