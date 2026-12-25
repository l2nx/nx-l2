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
package app.l2nx.highfive.vehicle;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.vehicle.view.VoyageAnnounced;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.util.function.Consumer;

@SingleWriter
public class BoatManager {
    private final Int2ObjectMap<Vehicle> boats = new Int2ObjectLinkedOpenHashMap<>();

    public static final int TALKING_ISLAND = 1;
    public static final int GLUDIN_HARBOR = 2;
    public static final int RUNE_HARBOR = 3;

    // Boat object id to the harbor it holds, so a deleted boat frees its dock.
    private final Int2IntMap heldDocks = new Int2IntOpenHashMap();

    public static BoatManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    protected BoatManager() {}

    public Vehicle getNewBoat(int x, int y, int z, int heading) {
        WorldPartition.assertOwner();
        if (!GameSettings.VEHICLE.get().boats()) {
            return null;
        }

        final Vehicle boat = new Vehicle(VehicleKind.BOAT);
        boat.setHeading(heading);
        boat.spawnMe(x, y, z);

        boats.put(boat.getObjectId(), boat);
        return boat;
    }

    public Vehicle getBoat(int boatId) {
        WorldPartition.assertOwner();
        return boats.get(boatId);
    }

    public void holdDock(Vehicle boat, int harbor) {
        WorldPartition.assertOwner();
        heldDocks.put(boat.getObjectId(), harbor);
    }

    public void releaseDock(Vehicle boat) {
        WorldPartition.assertOwner();
        heldDocks.remove(boat.getObjectId());
    }

    public boolean dockBusy(int h) {
        WorldPartition.assertOwner();
        return heldDocks.containsValue(h);
    }

    /** Shows the event to everybody near one of the two places. */
    public void tell(VehiclePathPoint point1, VehiclePathPoint point2, ViewEvent event) {
        WorldPartition.assertOwner();
        Audience.emit(event, send -> forEachNear(point1, point2, player -> send.accept(player.getPort())));
    }

    /** Announces the lines to everybody near one of the two places. */
    public void announce(VehiclePathPoint point1, VehiclePathPoint point2, MessageKey... lines) {
        WorldPartition.assertOwner();
        for (MessageKey line : lines) {
            tell(point1, point2, new VoyageAnnounced(line));
        }
    }

    private static void forEachNear(VehiclePathPoint point1, VehiclePathPoint point2, Consumer<Player> action) {
        final int heardWithin = GameSettings.VEHICLE.get().heardWithin();
        for (Player player : World.getPlayers()) {
            if (player.isInsideRadius2D(point1, heardWithin) || player.isInsideRadius2D(point2, heardWithin)) {
                action.accept(player);
            }
        }
    }

    private static class SingletonHolder {
        protected static final BoatManager INSTANCE = new BoatManager();
    }
}
