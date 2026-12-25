/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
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
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.instance.Decoy;
import app.l2nx.highfive.entity.actor.instance.Fence;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.taskmanagers.RandomAnimationTaskManager;
import it.unimi.dsi.fastutil.objects.ObjectArraySet;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/**
 * Collections handed out are read-only: the object sets as snapshots, as in {@link World}; the surrounding regions
 * as one immutable list.
 */
@SingleWriter
public class WorldRegion {
    private final ObjectArraySet<WorldObject> visibleObjects = new ObjectArraySet<>();
    // Each also in visibleObjects: a search for one kind walks no other. An Npc is also a trap or an effect point.
    private final ObjectArraySet<Creature> creatures = new ObjectArraySet<>();
    private final ObjectArraySet<Playable> playables = new ObjectArraySet<>();
    private final ObjectArraySet<Npc> npcs = new ObjectArraySet<>();
    private final ObjectArraySet<Decoy> decoys = new ObjectArraySet<>();
    private final ObjectArraySet<Door> doors = new ObjectArraySet<>();
    private final ObjectArraySet<Fence> fences = new ObjectArraySet<>();
    // Only the regions that exist, this one first. Replaced, never written, when one appears next to it: a loop may
    // move objects and so create regions, and goes on over the array it began with.
    private WorldRegion[] surroundingRegions;

    private final int regionX;

    private final int regionY;

    private final int regionZ;

    private boolean active = GameSettings.WORLD_REGIONS.get().alwaysAwake();

    private ScheduledFuture<?> neighborsTask = null;
    private int activeNeighbors;

    public WorldRegion(int regionX, int regionY, int regionZ) {
        this.regionX = regionX;
        this.regionY = regionY;
        this.regionZ = regionZ;
    }

    private void switchAI(boolean isOn) {
        if (visibleObjects.isEmpty()) {
            return;
        }

        // A snapshot: mobs too far from their spawn teleport back, which moves them out of this region. An object an
        // earlier iteration took out of the world is skipped.
        try (ScratchBuffers.Snapshot<WorldObject> objects = ScratchBuffers.snapshot(visibleObjects)) {
            for (int i = 0; i < objects.size(); i++) {
                final WorldObject wo = objects.get(i);
                if (!wo.isSpawned()) {
                    continue;
                }

                if (isOn) {
                    startAI(wo);
                } else {
                    stopAI(wo);
                }
            }
        }
    }

    private static void stopAI(WorldObject wo) {
        if (wo.isAttackable()) {
            final Attackable mob = wo.asAttackable();
            if (mob.isSleepless()) {
                return;
            }

            mob.setTarget(null);

            mob.stopMove(null);

            mob.stopAllEffects();

            mob.clearAggroList();
            mob.clearAttackByList();

            final Spawn spawn = mob.getSpawn();
            if ((spawn != null)
                    && (mob.calculateDistance2D(spawn)
                            > GameSettings.MONSTER.get().leash().drift())) {
                mob.teleToLocation(spawn);
            }

            if (mob.hasAI()) {
                mob.getAI().setIntentionIdle();
                mob.getAI().stopAITask();
            }

            mob.abortAttack();

            RandomAnimationTaskManager.getInstance().remove(mob);
        } else if (wo.isNpc()) {
            RandomAnimationTaskManager.getInstance().remove(wo.asNpc());
        }
    }

    private static void startAI(WorldObject wo) {
        if (wo.isAttackable()) {
            wo.asAttackable().getStatus().startHpMpRegeneration();
            RandomAnimationTaskManager.getInstance().add(wo.asNpc());
        } else if (wo.isNpc()) {
            RandomAnimationTaskManager.getInstance().add(wo.asNpc());
        }
    }

    public void incrementActiveNeighbors() {
        WorldPartition.assertOwner();
        activeNeighbors++;
    }

    public void decrementActiveNeighbors() {
        WorldPartition.assertOwner();
        activeNeighbors--;
    }

    public boolean areNeighborsActive() {
        WorldPartition.assertOwner();
        return GameSettings.WORLD_REGIONS.get().alwaysAwake() || (activeNeighbors > 0);
    }

    public boolean areNeighborsEmpty() {
        WorldPartition.assertOwner();
        for (int i = 0; i < surroundingRegions.length; i++) {
            final WorldRegion worldRegion = surroundingRegions[i];
            if (worldRegion.isActive() && !worldRegion.playables.isEmpty()) {
                return false;
            }
        }

        return true;
    }

    /** A new region sleeps: those a player has woken exist, see {@link #startActivation}. It counts the active ones. */
    void joinActivity() {
        // On the far edge of the world a region is in nobody's surroundings, so nobody would count it down again.
        if (GameSettings.WORLD_REGIONS.get().alwaysAwake()
                || (surroundingRegions.length == 0)
                || (surroundingRegions[0] != this)) {
            return;
        }

        for (WorldRegion region : surroundingRegions) {
            if (region.active) {
                activeNeighbors++;
            }
        }
    }

    public void setActive(boolean value) {
        WorldPartition.assertOwner();
        if (active == value) {
            return;
        }

        active = value;

        for (WorldRegion region : surroundingRegions) {
            if (value) {
                region.incrementActiveNeighbors();
            } else {
                region.decrementActiveNeighbors();
            }
        }

        switchAI(value);
    }

    /** Activates self at once but neighbors after a delay, so a player teleporting in and straight out wakes none. */
    private void startActivation() {
        setActive(true);

        if (neighborsTask != null) {
            neighborsTask.cancel(true);
            neighborsTask = null;
        }

        neighborsTask = WorldPartition.loop()
                .schedule(
                        () -> {
                            // An empty region counts as awake too, so it has to exist.
                            World.createAround(regionX, regionY, regionZ);
                            for (WorldRegion region : surroundingRegions) {
                                region.setActive(true);
                            }
                        },
                        GameSettings.WORLD_REGIONS.get().neighborsWakeAfter().toMillis(),
                        TimeUnit.MILLISECONDS);
    }

    /** Deactivation is delayed, since a player who just left may come straight back. */
    private void startDeactivation() {
        if (neighborsTask != null) {
            neighborsTask.cancel(true);
            neighborsTask = null;
        }

        neighborsTask = WorldPartition.loop()
                .schedule(
                        () -> {
                            for (WorldRegion worldRegion : surroundingRegions) {
                                if (worldRegion.areNeighborsEmpty()) {
                                    worldRegion.setActive(false);
                                }
                            }
                        },
                        GameSettings.WORLD_REGIONS.get().sleepAfter().toMillis(),
                        TimeUnit.MILLISECONDS);
    }

    public void addVisibleObject(WorldObject object) {
        WorldPartition.assertOwner();
        if (object == null) {
            return;
        }

        visibleObjects.add(object);
        if (object instanceof Creature creature) {
            creatures.add(creature);
        }
        if (object instanceof Playable playable) {
            playables.add(playable);
        } else if (object instanceof Npc npc) {
            npcs.add(npc);
        } else if (object instanceof Decoy decoy) {
            decoys.add(decoy);
        }

        if (object.isDoor()) {
            for (int i = 0; i < surroundingRegions.length; i++) {
                surroundingRegions[i].addDoor(object.asDoor());
            }
        } else if (object.isFence()) {
            for (int i = 0; i < surroundingRegions.length; i++) {
                surroundingRegions[i].addFence((Fence) object);
            }
        }

        if (object.isPlayable() && !active && !GameSettings.WORLD_REGIONS.get().alwaysAwake()) {
            startActivation();
        }
    }

    public void removeVisibleObject(WorldObject object) {
        WorldPartition.assertOwner();
        if (object == null) {
            return;
        }

        if (visibleObjects.isEmpty()) {
            return;
        }

        visibleObjects.remove(object);
        if (object instanceof Creature creature) {
            creatures.remove(creature);
        }
        if (object instanceof Playable playable) {
            playables.remove(playable);
        } else if (object instanceof Npc npc) {
            npcs.remove(npc);
        } else if (object instanceof Decoy decoy) {
            decoys.remove(decoy);
        }

        if (object.isDoor()) {
            for (int i = 0; i < surroundingRegions.length; i++) {
                surroundingRegions[i].removeDoor(object.asDoor());
            }
        } else if (object.isFence()) {
            for (int i = 0; i < surroundingRegions.length; i++) {
                surroundingRegions[i].removeFence((Fence) object);
            }
        }

        if (object.isPlayable()
                && areNeighborsEmpty()
                && !GameSettings.WORLD_REGIONS.get().alwaysAwake()) {
            startDeactivation();
        }
    }

    public Collection<WorldObject> getVisibleObjects() {
        WorldPartition.assertOwner();
        return List.copyOf(visibleObjects);
    }

    /** Live: only for loops that filter into a local result and call nothing that can move an object. */
    Collection<WorldObject> visibleObjectsView() {
        return visibleObjects;
    }

    /** As {@link #visibleObjectsView()}, but may leave out objects that are no {@code clazz}. */
    Collection<? extends WorldObject> visibleObjectsView(Class<?> clazz) {
        if (Playable.class.isAssignableFrom(clazz)) {
            return playables;
        }
        if (Npc.class.isAssignableFrom(clazz)) {
            return npcs;
        }
        if (clazz == Creature.class) {
            return creatures;
        }

        return clazz == Decoy.class ? decoys : visibleObjects;
    }

    public void addDoor(Door door) {
        WorldPartition.assertOwner();
        doors.add(door);
    }

    private void removeDoor(Door door) {
        doors.remove(door);
    }

    public boolean hasDoors() {
        WorldPartition.assertOwner();
        return !doors.isEmpty();
    }

    /** The predicate runs on a copy, never during a live walk, so it may change game state. */
    public boolean anyDoor(Predicate<Door> test) {
        WorldPartition.assertOwner();
        return anyOf(doors, test);
    }

    public boolean hasFences() {
        WorldPartition.assertOwner();
        return !fences.isEmpty();
    }

    /** The predicate runs on a copy, never during a live walk, so it may change game state. */
    public boolean anyFence(Predicate<Fence> test) {
        WorldPartition.assertOwner();
        return anyOf(fences, test);
    }

    private static <T> boolean anyOf(Collection<T> source, Predicate<T> test) {
        try (ScratchBuffers.Snapshot<T> snapshot = ScratchBuffers.snapshot(source)) {
            for (int i = 0; i < snapshot.size(); i++) {
                if (test.test(snapshot.get(i))) {
                    return true;
                }
            }

            return false;
        }
    }

    public void addFence(Fence fence) {
        WorldPartition.assertOwner();
        fences.add(fence);
    }

    private void removeFence(Fence fence) {
        fences.remove(fence);
    }

    public void setSurroundingRegions(WorldRegion[] regions) {
        WorldPartition.assertOwner();
        surroundingRegions = regions.clone();

        // Self first, so bulk operations update this region first.
        for (int i = 0; i < surroundingRegions.length; i++) {
            if (surroundingRegions[i] == this) {
                final WorldRegion first = surroundingRegions[0];
                surroundingRegions[0] = this;
                surroundingRegions[i] = first;
            }
        }
    }

    public boolean isSurroundingRegion(WorldRegion region) {
        WorldPartition.assertOwner();
        if (region == null) {
            return false;
        }

        return (Math.abs(regionX - region.regionX) <= 1)
                && (Math.abs(regionY - region.regionY) <= 1)
                && (Math.abs(regionZ - region.regionZ) <= 1);
    }

    public List<WorldRegion> getSurroundingRegions() {
        WorldPartition.assertOwner();
        return List.of(surroundingRegions);
    }

    /** The internal array, for the hot loops of {@link World}: never handed out further and never written. */
    WorldRegion[] surroundingRegionsArray() {
        return surroundingRegions;
    }

    public int getRegionX() {
        WorldPartition.assertOwner();
        return regionX;
    }

    public int getRegionY() {
        WorldPartition.assertOwner();
        return regionY;
    }

    public int getRegionZ() {
        WorldPartition.assertOwner();
        return regionZ;
    }

    public boolean isActive() {
        WorldPartition.assertOwner();
        return active;
    }

    @Override
    public String toString() {
        return "(" + regionX + ", " + regionY + ", " + regionZ + ")";
    }
}
