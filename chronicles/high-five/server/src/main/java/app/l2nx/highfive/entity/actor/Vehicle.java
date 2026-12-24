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
package app.l2nx.highfive.entity.actor;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.movement.Routes;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.RelationUpdates;
import app.l2nx.highfive.replication.view.Despawned;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.vehicle.Voyage;
import app.l2nx.highfive.vehicle.view.VehicleSailed;
import app.l2nx.highfive.vehicle.view.VehicleShown;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectArraySet;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.util.Collection;
import java.util.Set;
import java.util.function.Consumer;

/** A ship in the world: where it is, how it sails, who is on board. What it may do is in {@code app.l2nx.highfive.vehicle}. */
@SingleWriter
public final class Vehicle extends WorldObject {
    /** No data says how large a vehicle is; far more than any deck and the way from it to the shore. */
    private static final int REACH = 1_000;

    /** Of its speed, for an airship without fuel. */
    private static final double CRAWL = 0.05f;

    private final VehicleKind kind;
    private final Helm helm;
    private final Voyage voyage = new Voyage();

    // Dense and in boarding order: a step walks a copy, which is one arraycopy.
    private final ObjectArraySet<Player> passengers = new ObjectArraySet<>();

    // Whose turn to follow into the next region has not come yet: a step later nobody is queued again.
    private final Set<Player> behind = new ReferenceOpenHashSet<>();

    private double speed;
    private int rotationSpeed;
    private int dockId;
    private Location oustLoc;
    private boolean teleporting;
    private boolean waitsForPassengers;

    public Vehicle(VehicleKind kind) {
        this(kind, null);
    }

    /** @param helm {@code null} for one that sails by a timetable */
    public Vehicle(VehicleKind kind, Helm helm) {
        super(IdManager.getInstance().getNextId());
        setInstanceType(InstanceType.Vehicle);
        this.kind = kind;
        this.helm = helm;
    }

    public VehicleKind kind() {
        WorldPartition.assertOwner();
        return kind;
    }

    public boolean isBoat() {
        WorldPartition.assertOwner();
        return kind == VehicleKind.BOAT;
    }

    public boolean isAirShip() {
        WorldPartition.assertOwner();
        return kind == VehicleKind.AIRSHIP;
    }

    /** @return {@code null} for one that sails by a timetable */
    public Helm helm() {
        WorldPartition.assertOwner();
        return helm;
    }

    public Voyage voyage() {
        WorldPartition.assertOwner();
        return voyage;
    }

    public boolean isMoving() {
        WorldPartition.assertOwner();
        return voyage.isUnderWay();
    }

    /** Units a second; without fuel an airship crawls, but not in a dock. */
    public double speed() {
        WorldPartition.assertOwner();
        return (helm != null) && (helm.fuel() == 0) && !isInDock() ? speed * CRAWL : speed;
    }

    public int rotationSpeed() {
        WorldPartition.assertOwner();
        return rotationSpeed;
    }

    public void setSpeeds(int speed, int rotationSpeed) {
        WorldPartition.assertOwner();
        this.speed = speed;
        this.rotationSpeed = rotationSpeed;
    }

    /** The zone of the dock it lies in, 0 for none. */
    public int getDockId() {
        WorldPartition.assertOwner();
        return dockId;
    }

    public boolean isInDock() {
        WorldPartition.assertOwner();
        return dockId > 0;
    }

    public void setInDock(int d) {
        WorldPartition.assertOwner();
        dockId = d;
    }

    public void setOustLoc(Location oustLoc) {
        WorldPartition.assertOwner();
        this.oustLoc = oustLoc;
    }

    public Location getOustLoc() {
        WorldPartition.assertOwner();
        return oustLoc != null ? oustLoc : MapRegionData.getInstance().getNearestTownRespawn(this);
    }

    /** Whether it takes a passenger along to another place right now. */
    public boolean isTeleporting() {
        WorldPartition.assertOwner();
        return teleporting;
    }

    public void setTeleporting(boolean teleporting) {
        WorldPartition.assertOwner();
        this.teleporting = teleporting;
    }

    /** @return whether a place relative to the vehicle, as clients report it, can be one on its deck */
    public static boolean isOnDeck(int x, int y, int z) {
        WorldPartition.assertOwner();
        return (Math.abs((long) x) <= REACH) && (Math.abs((long) y) <= REACH) && (Math.abs((long) z) <= REACH);
    }

    /** Whether a place in the world is one where players board the vehicle and leave it. */
    public boolean isNear(int x, int y, int z) {
        WorldPartition.assertOwner();
        return calculateDistance3D(x, y, z) < REACH;
    }

    /**
     * A passenger may have left without telling, on foot, by a skill or a teleport: then the vehicle is not with them. Under
     * way it is with all it carries, one that it has yet to bring into the next region too.
     */
    public boolean isWith(Player passenger) {
        WorldPartition.assertOwner();
        return (getInstanceId() == passenger.getInstanceId())
                && ((isMoving() && carries(passenger)) || isNear(passenger.getX(), passenger.getY(), passenger.getZ()));
    }

    /**
     * Ends the walk of a player that steps ashore without a word to anybody: its client stands there already. A way told
     * now, or a stop at the place the server has walked it to, makes the client step back on board and off again until the
     * connection is closed for it.
     */
    public static void endWalkOnDeck(Player player) {
        WorldPartition.assertOwner();
        if (player.isMoving()) {
            player.move = null;
            Routes.stopAwaiting(player);
            player.getAI().setIntentionIdle();
        }
    }

    public Collection<Player> getPassengers() {
        WorldPartition.assertOwner();
        return ObjectLists.unmodifiable(new ObjectArrayList<>(passengers));
    }

    public boolean isEmpty() {
        WorldPartition.assertOwner();
        return passengers.isEmpty();
    }

    /** @return the ship the player is on, {@code null} ashore */
    public static Vehicle of(Player player) {
        WorldPartition.assertOwner();
        final Aboard aboard = player.aboard;
        return aboard == null ? null : (Vehicle) World.findObject(aboard.vehicleHandle());
    }

    public static boolean isAboard(Player player) {
        WorldPartition.assertOwner();
        return player.aboard != null;
    }

    /** Not one that has left its ship without telling, see {@link #isWith}. */
    public static boolean isStillAboard(Player player) {
        WorldPartition.assertOwner();
        return isAboard(player) && of(player).isWith(player);
    }

    public static boolean isOnBoat(Player player) {
        WorldPartition.assertOwner();
        final Vehicle vehicle = of(player);
        return (vehicle != null) && vehicle.isBoat();
    }

    public static boolean isOnAirship(Player player) {
        WorldPartition.assertOwner();
        final Vehicle vehicle = of(player);
        return (vehicle != null) && vehicle.isAirShip();
    }

    /** @return the place of a passenger from the middle of its ship */
    public static Location deckOf(Player passenger) {
        WorldPartition.assertOwner();
        return new Location(passenger.aboard.x(), passenger.aboard.y(), passenger.aboard.z());
    }

    public boolean carries(Player player) {
        WorldPartition.assertOwner();
        return passengers.contains(player);
    }

    /** The player stands there from now on; it comes on board by it, or walks on the deck. */
    public void setOnDeck(Player player, Location deck) {
        WorldPartition.assertOwner();
        final boolean comesAboard = passengers.add(player);
        player.aboard = new Aboard(getObjectId(), deck.getX(), deck.getY(), deck.getZ());
        if (comesAboard && isBoat()) {
            RelationUpdates.placeChanged(player);
        }
    }

    public void takeOff(Player player) {
        WorldPartition.assertOwner();
        final boolean goesAshore = passengers.remove(player);
        player.aboard = null;
        if (goesAshore && isBoat()) {
            RelationUpdates.placeChanged(player);
        }
    }

    /** Whether its passengers go ashore, or follow it through a teleport, one after another: until then it lies still. */
    public boolean waitsForPassengers() {
        WorldPartition.assertOwner();
        return waitsForPassengers;
    }

    public void setWaitsForPassengers(boolean waits) {
        WorldPartition.assertOwner();
        waitsForPassengers = waits;
    }

    /** With everybody on board. */
    public void carryTo(GeoPoint place) {
        WorldPartition.assertOwner();
        setXYZ(place.x(), place.y(), place.z());
        try (ScratchBuffers.Snapshot<Player> aboard = ScratchBuffers.snapshot(passengers)) {
            for (Player player : aboard) {
                if (player.getWorldRegion() == getWorldRegion()) {
                    bring(player);
                } else if (behind.add(player)) {
                    // New to everybody around: a full ship beside a crowded pier does not fit into one pass.
                    MassWork.run(Kind.CROWD, player, () -> {
                        behind.remove(player);
                        if (carries(player)) {
                            bring(player);
                        }
                    });
                }
            }
        }
    }

    private void bring(Player passenger) {
        passenger.setXYZ(getX(), getY(), getZ());
        passenger.revalidateZone(false);
    }

    /** Who comes up to it under way learns where it goes, too. */
    @Override
    public void sendInfo(Player player) {
        WorldPartition.assertOwner();
        if (!isVisibleFor(player)) {
            return;
        }
        player.tell(VehicleShown.of(this));
        final Player captain = helm == null ? null : helm.captain();
        if ((captain != null) && player.clientView().contains(captain)) {
            captain.sendInfo(player);
        }
        if (isMoving()) {
            player.tell(VehicleSailed.of(this));
        }
    }

    @Override
    protected void sendDespawn(Consumer<Consumer<ClientPort>> viewers) {
        super.sendDespawn(viewers);
        if (helm != null) {
            Audience.emit(new Despawned(helm.handle()), viewers);
        }
    }
}
