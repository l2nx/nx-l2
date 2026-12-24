/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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

    /** Whether the player steers the airship it is on. */
    public static boolean isHeldBy(Player player) {
        WorldPartition.assertOwner();
        final Vehicle vehicle = Vehicle.of(player);
        return (vehicle != null) && (vehicle.helm() != null) && (vehicle.helm().captain() == player);
    }
}
