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
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.vehicle.view.VoyageAnnounced;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.function.Consumer;
import org.springframework.stereotype.Component;

@Component
@SingleWriter
public class BoatManager {
    private final Int2ObjectMap<Vehicle> boats = new Int2ObjectLinkedOpenHashMap<>();

    // By the handle of the boat.
    private final Int2ObjectMap<FerryDock> heldDocks = new Int2ObjectOpenHashMap<>();

    // TODO (#41): the handlers receive the bean through their constructor.
    private static BoatManager instance;

    BoatManager() {
        instance = this;
    }

    public static BoatManager getInstance() {
        WorldPartition.assertOwner();
        return instance;
    }

    public boolean areSwitchedOn() {
        WorldPartition.assertOwner();
        return GameSettings.VEHICLE.get().boats();
    }

    public Vehicle getNewBoat(int x, int y, int z, int heading) {
        WorldPartition.assertOwner();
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

    public void holdDock(Vehicle boat, FerryDock dock) {
        WorldPartition.assertOwner();
        heldDocks.put(boat.getObjectId(), dock);
    }

    public void releaseDock(Vehicle boat) {
        WorldPartition.assertOwner();
        heldDocks.remove(boat.getObjectId());
    }

    public boolean isHeld(FerryDock dock) {
        WorldPartition.assertOwner();
        return heldDocks.containsValue(dock);
    }

    /** Shows the event to everybody near one of the two places. */
    public void tell(Location point1, Location point2, ViewEvent event) {
        WorldPartition.assertOwner();
        Audience.emit(event, send -> forEachNear(point1, point2, player -> send.accept(player.getPort())));
    }

    /** Announces the lines to everybody near one of the two places. */
    public void announce(Location point1, Location point2, MessageKey... lines) {
        WorldPartition.assertOwner();
        for (MessageKey line : lines) {
            tell(point1, point2, new VoyageAnnounced(line));
        }
    }

    private static void forEachNear(Location point1, Location point2, Consumer<Player> action) {
        final int heardWithin = GameSettings.VEHICLE.get().heardWithin();
        for (Player player : World.getPlayers()) {
            if (player.isInsideRadius2D(point1, heardWithin) || player.isInsideRadius2D(point2, heardWithin)) {
                action.accept(player);
            }
        }
    }
}
