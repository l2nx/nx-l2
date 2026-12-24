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
package app.l2nx.highfive.entity;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.engine.core.session.outbound.Audience;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.view.TimerShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.enums.creature.InstanceType;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.actor.instance.Servitor;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.item.enums.ShotType;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.handler.ActionClickHandler;
import app.l2nx.highfive.handler.ActionShiftHandler;
import app.l2nx.highfive.handler.IActionClickHandler;
import app.l2nx.highfive.handler.IActionShiftHandler;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.interfaces.IPositionable;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.network.GameClientGroup.Lane;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.replication.ReplicationLane;
import app.l2nx.highfive.replication.view.Despawned;
import app.l2nx.highfive.util.LocationUtil;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.function.Consumer;

/**
 * Base class for all interactive objects.
 */
@SingleWriter
public abstract class WorldObject extends ListenersContainer implements IPositionable {
    private String name;
    private int objectId;
    private WorldRegion worldRegion;
    private final Location location = new Location(0, 0, -10000);
    private InstanceType instanceType;

    private boolean spawned;

    private boolean invisible;

    // Null until the first viewer.
    private Viewers viewers;
    // By lane; it and each entry are null until the first change.
    private ChangedState[] changedState;

    private HashMap<String, Object> scripts;

    // Keys and components in turn, read and written by ComponentKey only; null while there is none.
    Object[] components;

    public WorldObject(int objectId) {
        setInstanceType(InstanceType.WorldObject);
        this.objectId = objectId;
    }

    public String getName() {
        WorldPartition.assertOwner();
        return name;
    }

    public void setName(String name) {
        WorldPartition.assertOwner();
        this.name = name;
    }

    public int getObjectId() {
        WorldPartition.assertOwner();
        return objectId;
    }

    // For toString only: logging calls it from any thread, where the checked getter would throw.
    protected final int uncheckedObjectId() {
        return objectId;
    }

    public WorldRegion getWorldRegion() {
        WorldPartition.assertOwner();
        return worldRegion;
    }

    @Override
    public Location getLocation() {
        WorldPartition.assertOwner();
        return new Location(
                location.getX(), location.getY(), location.getZ(), location.getHeading(), location.getInstanceId());
    }

    public InstanceType getInstanceType() {
        WorldPartition.assertOwner();
        return instanceType;
    }

    protected void setInstanceType(InstanceType instanceType) {
        this.instanceType = instanceType;
    }

    public boolean isSpawned() {
        WorldPartition.assertOwner();
        return spawned;
    }

    public void setSpawned(boolean spawned) {
        WorldPartition.assertOwner();
        this.spawned = spawned;
    }

    void addViewer(Player viewer, Lane lane) {
        if (viewers == null) {
            viewers = new Viewers();
        }
        viewers.add(viewer, lane);
    }

    void removeViewer(Player viewer, Lane lane) {
        // Null while they all go at once.
        if (viewers != null) {
            viewers.remove(viewer, lane);
        }
    }

    /** @return those who are leaving, {@code null} for nobody; the caller takes the object out of their views */
    Viewers takeOutViewers(Parting parting) {
        return viewers == null ? null : viewers.takeOut(parting);
    }

    /** Tells neither the instances nor any viewer, unlike {@link #setInstanceId}. */
    void moveToInstance(int instanceId) {
        location.setInstanceId(instanceId);
    }

    /** Leaves the object without viewers; {@code null} when it had none. The caller takes it out of their views. */
    Viewers dropViewers() {
        final Viewers last = viewers;
        viewers = null;
        return (last == null) || last.isEmpty() ? null : last;
    }

    public int viewerCount() {
        WorldPartition.assertOwner();
        return viewers == null ? 0 : viewers.size();
    }

    /** {@code null} while every viewer sees the object whole. */
    /** By the numbers of the viewers: for thousands in a crowd a row of bits and no walk. */
    void collectViewers(BitSet numbers) {
        final Crowd crowd = crowd();
        if (crowd != null) {
            crowd.collectViewers(numbers);
        } else {
            forEachViewer(viewer -> numbers.set(viewer.clientView().number()));
        }
    }

    public Crowd crowd() {
        WorldPartition.assertOwner();
        return viewers == null ? null : viewers.crowd();
    }

    /** Only for an object that has viewers. */
    public Crowd becomeCrowd() {
        WorldPartition.assertOwner();
        viewers.becomeCrowd(this);
        return viewers.crowd();
    }

    public void endCrowd() {
        WorldPartition.assertOwner();
        viewers.endCrowd();
    }

    public ChangedState changedState(ReplicationLane lane) {
        WorldPartition.assertOwner();
        if (changedState == null) {
            changedState = new ChangedState[ReplicationLane.values().length];
        }
        if (changedState[lane.ordinal()] == null) {
            changedState[lane.ordinal()] = new ChangedState();
        }
        return changedState[lane.ordinal()];
    }

    /**
     * The players whose clients have this object, never the player itself. The action may change who they are. One
     * packet or event for all of them goes to {@link #forEachViewerPort}.
     */
    public void forEachViewer(Consumer<Player> action) {
        WorldPartition.assertOwner();
        if ((viewers == null) || viewers.isEmpty()) {
            return;
        }

        viewers.forEach(viewer -> {
            if (viewer.clientView().contains(this)) {
                action.accept(viewer);
            }
        });
    }

    /** The clients of {@link #forEachViewer} for a broadcast; one port may stand for many of them. */
    public void forEachViewerPort(Consumer<ClientPort> action) {
        WorldPartition.assertOwner();
        if (viewers != null) {
            viewers.forEachPort(action);
        }
    }

    public boolean isInvisible() {
        WorldPartition.assertOwner();
        return invisible;
    }

    public boolean isInstanceTypes(InstanceType... instanceTypes) {
        WorldPartition.assertOwner();
        return instanceType.isTypes(instanceTypes);
    }

    public void onAction(Player player) {
        WorldPartition.assertOwner();
        onAction(player, true);
    }

    public void onAction(Player player, boolean interact) {
        WorldPartition.assertOwner();
        final IActionClickHandler handler = ActionClickHandler.getInstance().getHandler(getInstanceType());
        if (handler != null) {
            handler.onAction(player, this, interact);
        }

        player.getPort().emit(ActionCancelled.INSTANCE);
    }

    public void onActionShift(Player player) {
        WorldPartition.assertOwner();
        final IActionShiftHandler handler = ActionShiftHandler.getInstance().getHandler(getInstanceType());
        if (handler != null) {
            handler.onAction(player, this, true);
        }

        player.getPort().emit(ActionCancelled.INSTANCE);
    }

    public void onForcedAttack(Player player) {
        WorldPartition.assertOwner();
        player.getPort().emit(ActionCancelled.INSTANCE);
    }

    public void onSpawn() {
        WorldPartition.assertOwner();
    }

    public boolean decayMe() {
        WorldPartition.assertOwner();
        spawned = false;
        try {
            World.removeVisibleObject(this, worldRegion);
        } finally {
            World.removeObject(this);
        }
        return true;
    }

    // The new id changes hashCode: take the object out of every hash-based collection before calling this.
    public void refreshId() {
        WorldPartition.assertOwner();
        World.removeObject(this);
        IdManager.getInstance().releaseId(getObjectId());
        objectId = IdManager.getInstance().getNextId();
    }

    public boolean spawnMe() {
        WorldPartition.assertOwner();
        ScriptManager.getInstance().checkNotStaging("A spawn");
        spawned = true;
        setWorldRegion(World.regionAt(this));

        World.addObject(this);

        worldRegion.addVisibleObject(this);

        World.addVisibleObject(this, getWorldRegion());

        onSpawn();

        return true;
    }

    public void spawnMe(int x, int y, int z) {
        WorldPartition.assertOwner();
        int spawnX = x;
        if (spawnX > World.WORLD_X_MAX) {
            spawnX = World.WORLD_X_MAX - 5000;
        }

        if (spawnX < World.WORLD_X_MIN) {
            spawnX = World.WORLD_X_MIN + 5000;
        }

        int spawnY = y;
        if (spawnY > World.WORLD_Y_MAX) {
            spawnY = World.WORLD_Y_MAX - 5000;
        }

        if (spawnY < World.WORLD_Y_MIN) {
            spawnY = World.WORLD_Y_MIN + 5000;
        }

        // Set before spawning: once spawned, setXYZ would update the world region itself.
        setXYZ(spawnX, spawnY, z);

        spawnMe();
    }

    public int getId() {
        WorldPartition.assertOwner();
        return 0;
    }

    public abstract void sendInfo(Player player);

    /** {@link #sendInfo} for many: who looks the same to all of them writes its frames once. */
    public void showTo(Collection<Player> viewers) {
        WorldPartition.assertOwner();
        viewers.forEach(this::sendInfo);
    }

    /**
     * Undoes {@link #sendInfo}: an object that spawns more than itself on the client takes the rest back too.
     *
     * @param viewers as in {@link Audience#emit}, walked once per object taken back
     */
    protected void sendDespawn(Consumer<Consumer<ClientPort>> viewers) {
        Audience.emit(new Despawned(objectId), viewers);
    }

    public void sendPacket(ServerPacket packet) {
        WorldPartition.assertOwner();
    }

    /** Shows it to the player behind this object: himself, or the owner of a summon; nobody for anything else. */
    public void tell(ViewEvent event) {
        WorldPartition.assertOwner();
    }

    /** A text of the server without parameters. */
    public final void tell(TextKey key) {
        WorldPartition.assertOwner();
        tell(ServerTextShown.of(key));
    }

    /** A message without parameters. */
    public final void tell(MessageKey key) {
        WorldPartition.assertOwner();
        tell(MessageShown.of(key));
    }

    public Attackable asAttackable() {
        WorldPartition.assertOwner();
        return null;
    }

    public Creature asCreature() {
        WorldPartition.assertOwner();
        return null;
    }

    public Door asDoor() {
        WorldPartition.assertOwner();
        return null;
    }

    public Monster asMonster() {
        WorldPartition.assertOwner();
        return null;
    }

    public Npc asNpc() {
        WorldPartition.assertOwner();
        return null;
    }

    public Pet asPet() {
        WorldPartition.assertOwner();
        return null;
    }

    public Playable asPlayable() {
        WorldPartition.assertOwner();
        return null;
    }

    /**
     * The player on whose side this object acts: the player itself, or the master of a summon, a trap, a decoy or an
     * effect point.
     * @return {@code null} when no player stands behind it: an NPC, a trap of the datapack, a door
     */
    public Player controller() {
        WorldPartition.assertOwner();
        return null;
    }

    // TODO: goes with the new script API; the server itself asks controller() or matches the type.
    public final Player asPlayer() {
        WorldPartition.assertOwner();
        return controller();
    }

    public Servitor asServitor() {
        WorldPartition.assertOwner();
        return null;
    }

    public Summon asSummon() {
        WorldPartition.assertOwner();
        return null;
    }

    public boolean isArtefact() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isAttackable() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isCreature() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isCubic() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isDoor() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isFakePlayer() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isFence() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isMonster() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isNpc() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isPet() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isPlayable() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isPlayer() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isServitor() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isSummon() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isTrap() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isWalker() {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isTargetable() {
        WorldPartition.assertOwner();
        return true;
    }

    public boolean isInsideZone(ZoneId zone) {
        WorldPartition.assertOwner();
        return false;
    }

    public boolean isChargedShot(ShotType type) {
        WorldPartition.assertOwner();
        return false;
    }

    public void setChargedShot(ShotType type, boolean charged) {
        WorldPartition.assertOwner();
    }

    public void rechargeShots(boolean physical, boolean magical) {
        WorldPartition.assertOwner();
    }

    public <T> T addScript(T script) {
        WorldPartition.assertOwner();
        if (scripts == null) {
            scripts = new HashMap<>();
        }

        scripts.put(script.getClass().getName(), script);
        return script;
    }

    @SuppressWarnings("unchecked")
    public <T> T removeScript(Class<T> script) {
        WorldPartition.assertOwner();
        if (scripts == null) {
            return null;
        }

        return (T) scripts.remove(script.getName());
    }

    @SuppressWarnings("unchecked")
    public <T> T getScript(Class<T> script) {
        WorldPartition.assertOwner();
        if (scripts == null) {
            return null;
        }

        return (T) scripts.get(script.getName());
    }

    public void removeStatusListener(Creature object) {
        WorldPartition.assertOwner();
    }

    public void setXYZInvisible(int x, int y, int z) {
        WorldPartition.assertOwner();
        int correctX = x;
        if (correctX > World.WORLD_X_MAX) {
            correctX = World.WORLD_X_MAX - 5000;
        }

        if (correctX < World.WORLD_X_MIN) {
            correctX = World.WORLD_X_MIN + 5000;
        }

        int correctY = y;
        if (correctY > World.WORLD_Y_MAX) {
            correctY = World.WORLD_Y_MAX - 5000;
        }

        if (correctY < World.WORLD_Y_MIN) {
            correctY = World.WORLD_Y_MIN + 5000;
        }

        setXYZ(correctX, correctY, z);
        setSpawned(false);
    }

    public void setLocationInvisible(ILocational loc) {
        WorldPartition.assertOwner();
        setXYZInvisible(loc.getX(), loc.getY(), loc.getZ());
    }

    public void setWorldRegion(WorldRegion region) {
        WorldPartition.assertOwner();
        if ((region == null) && (worldRegion != null)) {
            worldRegion.removeVisibleObject(this);
        }

        worldRegion = region;
    }

    @Override
    public int getX() {
        WorldPartition.assertOwner();
        return location.getX();
    }

    @Override
    public int getY() {
        WorldPartition.assertOwner();
        return location.getY();
    }

    @Override
    public int getZ() {
        WorldPartition.assertOwner();
        return location.getZ();
    }

    @Override
    public int getHeading() {
        WorldPartition.assertOwner();
        return location.getHeading();
    }

    @Override
    public int getInstanceId() {
        WorldPartition.assertOwner();
        return location.getInstanceId();
    }

    public boolean isInInstance() {
        WorldPartition.assertOwner();
        return location.getInstanceId() > 0;
    }

    @Override
    public void setXYZ(int newX, int newY, int newZ) {
        WorldPartition.assertOwner();
        location.setXYZ(newX, newY, newZ);

        if (spawned) {
            final WorldRegion newRegion = World.regionAt(this);
            if ((newRegion != null) && (newRegion != worldRegion)) {
                final WorldRegion oldRegion = worldRegion;
                if (oldRegion != null) {
                    oldRegion.removeVisibleObject(this);
                }

                newRegion.addVisibleObject(this);
                // Set before the switch, whose sends may take this object out of the world again.
                setWorldRegion(newRegion);
                World.switchRegion(this, oldRegion, newRegion);
            }
        }
    }

    @Override
    public void setXYZ(ILocational loc) {
        WorldPartition.assertOwner();
        setXYZ(loc.getX(), loc.getY(), loc.getZ());
    }

    @Override
    public void setHeading(int newHeading) {
        WorldPartition.assertOwner();
        location.setHeading(newHeading);
    }

    /**
     * 0 is the global instance. Only takes the object out of the views of the old instance: nearly every caller teleports
     * next, and that shows it in the new one. A caller that does not calls {@link World#updateVisibility}.
     */
    @Override
    public void setInstanceId(int instanceId) {
        WorldPartition.assertOwner();
        final int oldInstanceId = getInstanceId();
        if ((instanceId < 0) || (oldInstanceId == instanceId)) {
            return;
        }

        final Instance newI = InstanceManager.getInstance().getInstance(instanceId);
        if (newI == null) {
            return;
        }

        final Instance oldI = InstanceManager.getInstance().getInstance(oldInstanceId);

        if (this instanceof Player player) {
            if ((oldInstanceId > 0) && (oldI != null)) {
                oldI.removePlayer(objectId);
                if (oldI.isShowTimer()) {
                    sendInstanceUpdate(oldI, true);
                }
            }

            if (instanceId > 0) {
                newI.addPlayer(objectId);
                if (newI.isShowTimer()) {
                    sendInstanceUpdate(newI, false);
                }
            }
        } else if (isNpc()) {
            final Npc npc = asNpc();
            if ((oldInstanceId > 0) && (oldI != null)) {
                oldI.removeNpc(npc);
            }

            if (instanceId > 0) {
                newI.addNpc(npc);
            }
        }

        location.setInstanceId(instanceId);
        if ((this instanceof Player self) && self.hasSummon()) {
            // Before the views change, so the owner keeps seeing it.
            self.getSummon().setInstanceId(instanceId);
        }
        World.hideUnseen(this);
    }

    private void sendInstanceUpdate(Instance instance, boolean hide) {
        final int startTime = (int) ((ClockBridge.gameMillis() - instance.getInstanceStartTime()) / 1000);
        final int endTime = (int) ((instance.getInstanceEndTime() - instance.getInstanceStartTime()) / 1000);
        final boolean countsUp = instance.isTimerIncrease();
        tell(TimerShown.builder()
                .handle(controller().getObjectId())
                .gone(hide)
                .countsUp(countsUp)
                .from(countsUp ? startTime : (endTime - startTime))
                .to(countsUp ? endTime : 0)
                .line((instance.getTimerText() == null) ? null : new NpcLine.Text(instance.getTimerText()))
                .build());
    }

    @Override
    public void setLocation(Location loc) {
        WorldPartition.assertOwner();
        location.setXYZ(loc.getX(), loc.getY(), loc.getZ());
        location.setHeading(loc.getHeading());
        location.setInstanceId(loc.getInstanceId());
    }

    public double calculateDistance2D(int x, int y, int z) {
        WorldPartition.assertOwner();
        return distance2D(x, y);
    }

    public double calculateDistance2D(ILocational loc) {
        WorldPartition.assertOwner();
        if (loc == null) {
            return Double.MAX_VALUE;
        }

        return distance2D(loc.getX(), loc.getY());
    }

    public double calculateDistance3D(int x, int y, int z) {
        WorldPartition.assertOwner();
        return distance3D(x, y, z);
    }

    public double calculateDistance3D(ILocational loc) {
        WorldPartition.assertOwner();
        if (loc == null) {
            return Double.MAX_VALUE;
        }

        return distance3D(loc.getX(), loc.getY(), loc.getZ());
    }

    public double calculateDirectionTo(ILocational target) {
        WorldPartition.assertOwner();
        return LocationUtil.calculateAngleFrom(this, target);
    }

    public void setInvisible(boolean invisible) {
        WorldPartition.assertOwner();
        this.invisible = invisible;

        // Each viewer that stays gets the new state once: those who lose the object leave first, new ones come last.
        if (invisible) {
            World.updateVisibility(this);
            broadcastInfo();
        } else {
            broadcastInfo();
            World.updateVisibility(this);
        }
    }

    public boolean isVisibleFor(Player player) {
        WorldPartition.assertOwner();
        return !invisible || player.isGM();
    }

    public void broadcastInfo() {
        WorldPartition.assertOwner();
        final List<Player> viewers = new ArrayList<>();
        forEachViewer(viewers::add);
        showTo(viewers);
        final Crowd crowd = crowd();
        if (crowd != null) {
            crowd.appearanceSentToAll();
        }
    }

    public boolean isInWorldWith(WorldObject other) {
        WorldPartition.assertOwner();
        return isSpawned() && other.isSpawned() && (getInstanceId() == other.getInstanceId());
    }

    public boolean isInSurroundingRegion(WorldObject worldObject) {
        WorldPartition.assertOwner();
        if (worldObject == null) {
            return false;
        }

        final WorldRegion worldRegion = worldObject.getWorldRegion();
        if (worldRegion == null) {
            return false;
        }

        if (this.worldRegion == null) {
            return false;
        }

        return worldRegion.isSurroundingRegion(this.worldRegion);
    }

    @Override
    public boolean equals(Object obj) {
        return (obj instanceof WorldObject other) && (other.objectId == objectId);
    }

    @Override
    public int hashCode() {
        return Integer.hashCode(objectId);
    }

    @Override
    public String toString() {
        final StringBuilder sb = new StringBuilder();
        sb.append(getClass().getSimpleName());
        sb.append(':');
        sb.append(name);
        sb.append('[');
        sb.append(objectId);
        sb.append(']');
        return sb.toString();
    }

    // Owner checked once by callers; position read directly because these are the hottest geometry paths.
    private double distance2D(int x, int y) {
        final double dx = x - location.getX();
        final double dy = y - location.getY();
        return Math.sqrt((dx * dx) + (dy * dy));
    }

    private double distance3D(int x, int y, int z) {
        final double dx = x - location.getX();
        final double dy = y - location.getY();
        final double dz = z - location.getZ();
        return Math.sqrt((dx * dx) + (dy * dy) + (dz * dz));
    }
}
