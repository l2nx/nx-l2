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
import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.custom.FactionSystemConfig;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Summon;
import app.l2nx.highfive.entity.actor.instance.Pet;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.protocol.p267.serverpackets.LeaveWorld;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.replication.CrowdEvent;
import app.l2nx.highfive.replication.Replication;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Collections handed out are read-only snapshots, since legacy callers mutate the world while iterating them.
 * A loop that calls into game objects or caller predicates walks a snapshot, since a call can move an object between
 * regions, and skips objects taken out meanwhile; only pure filters walk a live region view.
 */
@Slf4j
@SingleWriter
public class World {

    /** Gracia border Flying objects not allowed to the east of it. */
    public static final int GRACIA_MAX_X = -166168;

    public static final int GRACIA_MAX_Z = 6105;
    public static final int GRACIA_MIN_Z = -895;

    /** Regions are {@code 1 << SHIFT_BY} wide; 11 divides a 32768 tile into 16x16 regions. */
    public static final int SHIFT_BY = 11;

    public static final int TILE_SIZE = 32768;

    public static final int TILE_X_MIN = 11;

    public static final int TILE_Y_MIN = 10;
    public static final int TILE_X_MAX = 26;
    public static final int TILE_Y_MAX = 26;
    public static final int TILE_ZERO_COORD_X = 20;
    public static final int TILE_ZERO_COORD_Y = 18;
    public static final int WORLD_X_MIN = (TILE_X_MIN - TILE_ZERO_COORD_X) * TILE_SIZE;
    public static final int WORLD_Y_MIN = (TILE_Y_MIN - TILE_ZERO_COORD_Y) * TILE_SIZE;

    public static final int WORLD_X_MAX = ((TILE_X_MAX - TILE_ZERO_COORD_X) + 1) * TILE_SIZE;
    public static final int WORLD_Y_MAX = ((TILE_Y_MAX - TILE_ZERO_COORD_Y) + 1) * TILE_SIZE;

    public static final int WORLD_Z_MIN = -16000;

    public static final int WORLD_Z_MAX = 16000;
    public static final int Z_REGION_SIZE = 2000;

    public static final int OFFSET_X = Math.abs(WORLD_X_MIN >> SHIFT_BY);

    public static final int OFFSET_Y = Math.abs(WORLD_Y_MIN >> SHIFT_BY);

    private static final int REGIONS_X = (WORLD_X_MAX >> SHIFT_BY) + OFFSET_X;

    private static final int REGIONS_Y = (WORLD_Y_MAX >> SHIFT_BY) + OFFSET_Y;
    private static final int REGIONS_Z = (Math.abs(WORLD_Z_MIN) + Math.abs(WORLD_Z_MAX)) / Z_REGION_SIZE;

    private static final Int2ObjectOpenHashMap<Player> allPlayers = new Int2ObjectOpenHashMap<>();
    private static final Int2ObjectOpenHashMap<Player> allGoodPlayers = new Int2ObjectOpenHashMap<>();
    private static final Int2ObjectOpenHashMap<Player> allEvilPlayers = new Int2ObjectOpenHashMap<>();
    private static final Int2ObjectOpenHashMap<WorldObject> allObjects = new Int2ObjectOpenHashMap<>();
    /** Keyed by owner id. */
    private static final Int2ObjectOpenHashMap<Pet> petsInstance = new Int2ObjectOpenHashMap<>();

    // A region exists from the first object that enters it: most of the 1.1 million cells never see one. The last index
    // in x and y is the far edge of the world, which belongs to nobody's surroundings, its own included.
    private static final WorldRegion[][][] worldRegions = new WorldRegion[REGIONS_X + 1][REGIONS_Y + 1][REGIONS_Z];
    private static final WorldRegion[] NO_REGIONS = {};

    /** Range of a walk without a distance bound; no two points of the world are that far apart. */
    private static final int UNBOUNDED = Integer.MAX_VALUE;

    private World() {}

    public static void init() {
        WorldPartition.checkOwner();
        for (WorldRegion[][] column : worldRegions) {
            for (WorldRegion[] cell : column) {
                Arrays.fill(cell, null);
            }
        }

        log.info("({} by {}) World Region Grid set up.", REGIONS_X, REGIONS_Y);
    }

    public static void addObject(WorldObject object) {
        WorldPartition.checkOwner();
        allObjects.putIfAbsent(object.getObjectId(), object);

        if (object instanceof Player newPlayer) {
            if (newPlayer.isTeleporting()) // TODO: Drop when we stop removing player from the world while teleporting.
            {
                return;
            }

            final Player existingPlayer = allPlayers.putIfAbsent(object.getObjectId(), newPlayer);
            if (existingPlayer != null) {
                Disconnection.of(existingPlayer).storeAndDeleteWith(LeaveWorld.STATIC_PACKET);
                Disconnection.of(newPlayer).storeAndDeleteWith(LeaveWorld.STATIC_PACKET);
                log.warn("Duplicate character!? Disconnected both characters ({})", newPlayer.getName());
            } else if (FactionSystemConfig.FACTION_SYSTEM_ENABLED) {
                addFactionPlayerToWorld(newPlayer);
            }
        }
    }

    /** Only this very object: another one that has taken its handle meanwhile stays. */
    public static void removeObject(WorldObject object) {
        WorldPartition.checkOwner();
        // Objects of one handle are equal.
        if (allObjects.get(object.getObjectId()) == object) {
            allObjects.remove(object.getObjectId());
        }
        if (object instanceof Player player) {
            if (player.isTeleporting()) // TODO: Drop when we stop removing player from the world while teleporting.
            {
                return;
            }

            if (allPlayers.get(object.getObjectId()) != player) {
                return;
            }
            allPlayers.remove(object.getObjectId());

            if (FactionSystemConfig.FACTION_SYSTEM_ENABLED) {
                if (player.isGood()) {
                    allGoodPlayers.remove(player.getObjectId());
                } else if (player.isEvil()) {
                    allEvilPlayers.remove(player.getObjectId());
                }
            }
        }
    }

    public static WorldObject findObject(int objectId) {
        WorldPartition.checkOwner();
        return allObjects.get(objectId);
    }

    public static Collection<WorldObject> getVisibleObjects() {
        WorldPartition.checkOwner();
        return snapshotOf(allObjects);
    }

    public static int getVisibleObjectsCount() {
        WorldPartition.checkOwner();
        return allObjects.size();
    }

    public static int getPlayersCount() {
        WorldPartition.checkOwner();
        return allPlayers.size();
    }

    public static Collection<Player> getPlayers() {
        WorldPartition.checkOwner();
        return snapshotOf(allPlayers);
    }

    /** The players whose map region is that of the player, himself included. */
    public static void forEachPlayerInMapRegion(Player player, Consumer<Player> action) {
        WorldPartition.checkOwner();
        final MapRegionData regions = MapRegionData.getInstance();
        final int region = regions.getMapRegionLocId(player);
        for (Player other : getPlayers()) {
            if (regions.getMapRegionLocId(other) == region) {
                action.accept(other);
            }
        }
    }

    public static Collection<Player> getAllGoodPlayers() {
        WorldPartition.checkOwner();
        return snapshotOf(allGoodPlayers);
    }

    public static Collection<Player> getAllEvilPlayers() {
        WorldPartition.checkOwner();
        return snapshotOf(allEvilPlayers);
    }

    public static int getGoodPlayersCount() {
        WorldPartition.checkOwner();
        return allGoodPlayers.size();
    }

    public static int getEvilPlayersCount() {
        WorldPartition.checkOwner();
        return allEvilPlayers.size();
    }

    // One pass over the table into an exact-size array; List.copyOf goes through the iterator and copies twice.
    private static <V> List<V> snapshotOf(Int2ObjectOpenHashMap<V> map) {
        final ObjectArrayList<V> snapshot = new ObjectArrayList<>(map.size());
        map.values().forEach(snapshot::add);
        return ObjectLists.unmodifiable(snapshot);
    }

    public static Player getPlayer(String name) {
        WorldPartition.checkOwner();
        return getPlayer(CharInfoTable.getInstance().getIdByName(name));
    }

    public static Player getPlayer(int objectId) {
        WorldPartition.checkOwner();
        return allPlayers.get(objectId);
    }

    public static Pet getPet(int ownerId) {
        WorldPartition.checkOwner();
        return petsInstance.get(ownerId);
    }

    public static Pet addPet(int ownerId, Pet pet) {
        WorldPartition.checkOwner();
        return petsInstance.put(ownerId, pet);
    }

    public static void removePet(int ownerId) {
        WorldPartition.checkOwner();
        petsInstance.remove(ownerId);
    }

    /** Scans every visible object. */
    public static Npc getNpc(int npcId) {
        WorldPartition.checkOwner();
        for (WorldObject wo : allObjects.values()) {
            if (wo.isNpc() && (wo.getId() == npcId)) {
                return wo.asNpc();
            }
        }

        return null;
    }

    /** Everybody who has at least one of them in view. */
    public static List<Player> viewersOf(Collection<? extends WorldObject> shown) {
        WorldPartition.checkOwner();
        final BitSet numbers = new BitSet();
        shown.forEach(object -> object.collectViewers(numbers));
        final List<Player> viewers = new ArrayList<>();
        for (Player player : getPlayers()) {
            final int number = player.clientView().number();
            if (number >= 0 && numbers.get(number)) {
                viewers.add(player);
            }
        }
        return viewers;
    }

    public static void addVisibleObject(WorldObject object, WorldRegion newRegion) {
        WorldPartition.checkOwner();
        // An object spawned again is shown again: the client gets its new state.
        leaveViews(object);
        if (newRegion.areNeighborsEmpty()) {
            return;
        }

        revealAround(object);
    }

    private static void revealAround(WorldObject object) {
        final Newcomer newcomer = new Newcomer(object);
        try {
            forEachVisibleObject(object, WorldObject.class, newcomer::meet);
        } finally {
            newcomer.show();
        }
    }

    /** Call after anything but a move changed who may see the object, or what a player may see. */
    public static void updateVisibility(WorldObject object) {
        WorldPartition.checkOwner();
        hideUnseen(object);
        if (object.isSpawned()) {
            revealAround(object);
        }
    }

    static void hideUnseen(WorldObject object) {
        hideFrom(object, viewer -> !viewer.clientView().mayShow(object));
        if (object instanceof Player player) {
            player.clientView().hideUnseen();
        }
    }

    private static void hideFrom(WorldObject object, Predicate<Player> viewers) {
        final List<ClientPort> ports = new ArrayList<>();
        object.forEachViewer(viewer -> {
            if (viewers.test(viewer) && viewer.clientView().forget(object)) {
                ports.add(viewer.getPort());
            }
        });
        if (!ports.isEmpty()) {
            object.sendDespawn(ports::forEach);
        }
    }

    private static void leaveViews(WorldObject object) {
        // All at once: one despawn per event loop, and nobody searched for among the viewers of a crowd.
        final Viewers viewers = object.dropViewers();
        if (viewers != null) {
            object.sendDespawn(viewers::forEachPort);
            viewers.forEach(viewer -> viewer.clientView().forget(object));
        }
        if (object instanceof Player player) {
            player.clientView().clear();
        }
    }

    public static void addFactionPlayerToWorld(Player player) {
        WorldPartition.checkOwner();
        if (player.isGood()) {
            allGoodPlayers.put(player.getObjectId(), player);
        } else if (player.isEvil()) {
            allEvilPlayers.put(player.getObjectId(), player);
        }
    }

    public static void removeVisibleObject(WorldObject object, WorldRegion oldRegion) {
        WorldPartition.checkOwner();
        if ((object == null) || (oldRegion == null)) {
            return;
        }

        oldRegion.removeVisibleObject(object);

        // An NPC also keeps whom it has seen, and forgets them one by one.
        final Playable character = object instanceof Playable playable ? playable : null;
        if (character != null) {
            forgetThoseAround(character, oldRegion);
        }
        final WorldRegion[] surroundingRegions = oldRegion.surroundingRegionsArray();
        try (ScratchBuffers.Snapshot<WorldObject> snapshot = ScratchBuffers.empty()) {
            for (int i = 0; i < surroundingRegions.length; i++) {
                final WorldRegion worldRegion = surroundingRegions[i];
                if (worldRegion.visibleObjectsView().isEmpty()) {
                    continue;
                }

                snapshot.refill(worldRegion.visibleObjectsView());
                for (int j = 0; j < snapshot.size(); j++) {
                    final WorldObject wo = snapshot.get(j);
                    if ((wo == object) || !wo.isSpawned()) {
                        continue;
                    }
                    if (character == null) {
                        forget(object, wo);
                    } else if (wo.isCreature()) {
                        forget(wo.asCreature(), object);
                    }
                }
            }
        } finally {
            leaveViews(object);
        }
    }

    /** At once, instead of being asked about each of a crowd. */
    private static void forgetThoseAround(Playable character, WorldRegion region) {
        final Predicate<WorldObject> isAround = object -> object != null
                && object != character
                && object.isSpawned()
                && object.getWorldRegion() != null
                && region.isSurroundingRegion(object.getWorldRegion());
        final CreatureAI ai = character.getAI();
        if (ai != null) {
            ai.forgetTargets(isAround);
        }
        if (isAround.test(character.getTarget())) {
            character.setTarget(null);
        }
    }

    static void switchRegion(WorldObject object, WorldRegion oldRegion, WorldRegion newRegion) {
        WorldPartition.checkOwner();
        if (oldRegion == null) {
            return;
        }

        final WorldRegion[] oldSurroundingRegions = oldRegion.surroundingRegionsArray();
        try (ScratchBuffers.Snapshot<WorldObject> snapshot = ScratchBuffers.empty()) {
            for (int i = 0; i < oldSurroundingRegions.length; i++) {
                final WorldRegion worldRegion = oldSurroundingRegions[i];
                if (newRegion.isSurroundingRegion(worldRegion)
                        || worldRegion.visibleObjectsView().isEmpty()) {
                    continue;
                }

                snapshot.refill(worldRegion.visibleObjectsView());
                for (int j = 0; j < snapshot.size(); j++) {
                    final WorldObject wo = snapshot.get(j);
                    if ((wo != object) && wo.isSpawned()) {
                        forget(object, wo);
                        hide(object, wo);
                    }
                }
            }
        }

        final Newcomer newcomer = new Newcomer(object);
        final WorldRegion[] newSurroundingRegions = newRegion.surroundingRegionsArray();
        try (ScratchBuffers.Snapshot<WorldObject> snapshot = ScratchBuffers.empty()) {
            for (int i = 0; i < newSurroundingRegions.length; i++) {
                final WorldRegion worldRegion = newSurroundingRegions[i];
                if (oldRegion.isSurroundingRegion(worldRegion)
                        || worldRegion.visibleObjectsView().isEmpty()) {
                    continue;
                }

                snapshot.refill(worldRegion.visibleObjectsView());
                for (int j = 0; j < snapshot.size(); j++) {
                    final WorldObject wo = snapshot.get(j);
                    if ((wo != object) && wo.isSpawned() && (wo.getInstanceId() == object.getInstanceId())) {
                        newcomer.meet(wo);
                    }
                }
            }
        } finally {
            newcomer.show();
        }
    }

    /** One that comes into views and is shown to all of them at once, after the walk around it. */
    @RequiredArgsConstructor
    private static final class Newcomer {
        private final WorldObject object;
        private final List<Player> viewers = new ArrayList<>();
        // Whom the newcomer begins to see.
        private final List<Playable> characters = new ArrayList<>();
        // Among thousands who arrive together each would be shown to all before the next one arrives.
        private final boolean waitsForTurns = MassWork.isLong();
        private boolean wakes;

        void meet(WorldObject wo) {
            if (object instanceof Player player) {
                if (wo instanceof Playable character) {
                    if (!player.isInOfflineMode()
                            && !player.clientView().contains(character)
                            && player.clientView().mayShow(character)) {
                        characters.add(character);
                    }
                } else if (player.clientView().show(wo) || seesWithoutClient(player, wo)) {
                    wake(wo);
                }
            }
            if (wo instanceof Player viewer) {
                if (hasItsTurn(viewer) && viewer.clientView().take(object)) {
                    viewers.add(viewer);
                }
                wakes |= seesWithoutClient(viewer, object);
            }
        }

        private boolean hasItsTurn(Player viewer) {
            final ClientView view = viewer.clientView();
            if (!(object instanceof Playable character)
                    || viewer.isInOfflineMode()
                    || view.contains(object)
                    || (!waitsForTurns && view.hasRoomFor(1))
                    || view.isClose(character)) {
                return true;
            }
            view.waitForTurn();
            return false;
        }

        /** Whoever has it in view already has to be shown it, however the walk ends. */
        void show() {
            // An earlier send of the same walk may have taken one of them out of the world.
            viewers.removeIf(viewer -> !viewer.clientView().contains(object));
            if (!viewers.isEmpty()) {
                ClientView.send(object, viewers);
            }
            if (wakes || !viewers.isEmpty()) {
                wake(object);
            }
            if (object instanceof Player player && !characters.isEmpty()) {
                showCharacters(player.clientView());
            }
        }

        private void showCharacters(ClientView view) {
            final boolean all = view.hasRoomFor(characters.size());
            for (Playable character : characters) {
                if (all || view.isClose(character)) {
                    view.show(character);
                }
            }
            if (!all) {
                view.waitForTurn();
            }
        }

        /** A character playing without a client wakes those around it all the same. */
        private static boolean seesWithoutClient(Player player, WorldObject seen) {
            return player.isInOfflineMode() && seen.isVisibleFor(player);
        }

        private static void wake(WorldObject seen) {
            if (seen instanceof Attackable) {
                final CreatureAI ai = seen.asCreature().getAI();
                if (ai != null && ai.getIntention() == Intention.IDLE) {
                    ai.setIntentionActive();
                }
            }
        }
    }

    static boolean areNeighbours(WorldObject one, WorldObject other) {
        return one.getWorldRegion() != null
                && other.getWorldRegion() != null
                && one.getWorldRegion().isSurroundingRegion(other.getWorldRegion());
    }

    /**
     * The characters around the viewer that it should have in view and has not.
     *
     * @param into takes the nearest of them, the nearest last
     */
    static void findUnseen(Player viewer, int most, List<Playable> into) {
        if (!viewer.isSpawned()) {
            return;
        }
        final List<Unseen> unseen = new ArrayList<>();
        forEachVisibleObject(viewer, Playable.class, character -> {
            if (!viewer.clientView().contains(character) && viewer.clientView().mayShow(character)) {
                unseen.add(new Unseen(
                        character, viewer.clientView().isClose(character) ? 0 : viewer.calculateDistance3D(character)));
            }
        });
        unseen.sort(Comparator.comparingDouble(Unseen::distance));
        for (int i = Math.min(most, unseen.size()) - 1; i >= 0; i--) {
            into.add(unseen.get(i).character());
        }
    }

    private record Unseen(Playable character, double distance) {}

    private static void hide(WorldObject object, WorldObject wo) {
        if (object instanceof Player player) {
            player.clientView().hide(wo);
        }

        if (wo instanceof Player woPlayer) {
            woPlayer.clientView().hide(object);
        }
    }

    private static void forget(WorldObject object, WorldObject wo) {
        if (object.isCreature()) {
            forget(object.asCreature(), wo);
        }

        if (wo.isCreature()) {
            forget(wo.asCreature(), object);
        }
    }

    static void forget(Creature creature, WorldObject gone) {
        final CreatureAI ai = creature.getAI();
        if (ai != null) {
            ai.notifyActionForgetObject(gone);
        }

        if (creature.getTarget() == gone) {
            creature.setTarget(null);
        }
    }

    /**
     * Matches share {@code object}'s instance and exclude it. Returns a mutable list, empty when {@code object} is
     * null or outside the world.
     */
    public static <T extends WorldObject> List<T> getVisibleObjects(WorldObject object, Class<T> clazz) {
        WorldPartition.checkOwner();
        return collectVisible(object, clazz, false, UNBOUNDED);
    }

    /**
     * Matches share {@code object}'s instance and exclude it. Returns a mutable list, empty when {@code object} is
     * null or outside the world.
     */
    public static <T extends WorldObject> List<T> getVisibleObjectsInRange(
            WorldObject object, Class<T> clazz, int range) {
        WorldPartition.checkOwner();
        return collectVisible(object, clazz, false, range);
    }

    /**
     * Matches share {@code object}'s instance and exclude it. Returns a mutable list, empty when {@code object} is
     * null or outside the world.
     */
    public static <T extends WorldObject> List<T> getVisibleObjects(
            WorldObject object, Class<T> clazz, Predicate<T> predicate) {
        WorldPartition.checkOwner();
        final List<T> result = getVisibleObjects(object, clazz);
        result.removeIf(candidate -> !predicate.test(candidate));
        return result;
    }

    /**
     * Matches share {@code object}'s instance and exclude it. Returns a mutable list, empty when {@code object} is
     * null or outside the world.
     */
    public static <T extends WorldObject> List<T> getVisibleObjectsInRange(
            WorldObject object, Class<T> clazz, int range, Predicate<T> predicate) {
        WorldPartition.checkOwner();
        final List<T> result = getVisibleObjectsInRange(object, clazz, range);
        result.removeIf(candidate -> !predicate.test(candidate));
        return result;
    }

    private static <T extends WorldObject> List<T> collectVisible(
            WorldObject object, Class<T> clazz, boolean includeSelf, int range) {
        final List<T> matches = new ArrayList<>();
        walkVisible(object, clazz, includeSelf, range, matches, World::addMatch);
        return matches;
    }

    // Copies the regions whole and filters at each turn rather than filtering into the copy: every object is touched
    // once, as in a live walk.
    private static <T extends WorldObject> void forEachMatch(
            WorldObject object, Class<T> clazz, int range, Consumer<T> action) {
        final WorldRegion[] surroundingRegions = regionsAround(object);
        if (surroundingRegions.length == 0) {
            return;
        }

        try (ScratchBuffers.Snapshot<WorldObject> candidates = ScratchBuffers.empty()) {
            for (int i = 0; i < surroundingRegions.length; i++) {
                candidates.addAll(surroundingRegions[i].visibleObjectsView(clazz));
            }

            for (int i = 0; i < candidates.size(); i++) {
                final WorldObject wo = candidates.get(i);
                if (wo.isSpawned() && isMatch(wo, object, clazz, false, object.getInstanceId(), range)) {
                    action.accept(clazz.cast(wo));
                }
            }
        }
    }

    private static <T extends WorldObject> T nearestMatching(
            WorldObject object, Class<T> clazz, int range, Predicate<T> predicate) {
        final Scan scan = new Scan().start(object, UNBOUNDED);
        visitCandidates(
                object, clazz, range, scan, (s, candidate) -> predicate.test(candidate) && s.offerNearest(candidate));
        return scan.finish(clazz);
    }

    private static <T extends WorldObject> T randomMatching(
            WorldObject object, Class<T> clazz, int range, Predicate<T> predicate) {
        final Scan scan = new Scan().start(object, UNBOUNDED);
        visitCandidates(
                object, clazz, range, scan, (s, candidate) -> predicate.test(candidate) && s.offerRandom(candidate));
        return scan.finish(clazz);
    }

    private static <T extends WorldObject, S> T walkVisible(
            WorldObject object, Class<T> clazz, boolean includeSelf, int range, S state, MatchVisitor<T, S> visitor) {
        final WorldRegion[] surroundingRegions = regionsAround(object);
        for (int i = 0; i < surroundingRegions.length; i++) {
            final T stoppedAt = walkRegion(surroundingRegions[i], object, clazz, includeSelf, range, state, visitor);
            if (stoppedAt != null) {
                return stoppedAt;
            }
        }

        return null;
    }

    // The visitor may call out, so it runs over one region's candidates at a time, collected before its first call.
    private static <T extends WorldObject, S> T visitCandidates(
            WorldObject object, Class<T> clazz, int range, S state, MatchVisitor<T, S> visitor) {
        final WorldRegion[] surroundingRegions = regionsAround(object);
        if (surroundingRegions.length == 0) {
            return null;
        }

        try (ScratchBuffers.Snapshot<T> candidates = ScratchBuffers.empty()) {
            for (int i = 0; i < surroundingRegions.length; i++) {
                candidates.clear();
                walkRegion(surroundingRegions[i], object, clazz, false, range, candidates, World::addMatch);
                for (int j = 0; j < candidates.size(); j++) {
                    final T candidate = candidates.get(j);
                    if (visitor.visit(state, candidate)) {
                        return candidate;
                    }
                }
            }

            return null;
        }
    }

    // The one live walk over a region: a pure filter, so nothing called here can move an object between regions.
    private static <T extends WorldObject, S> T walkRegion(
            WorldRegion region,
            WorldObject object,
            Class<T> clazz,
            boolean includeSelf,
            int range,
            S state,
            MatchVisitor<T, S> visitor) {
        final Collection<? extends WorldObject> visibleObjects = region.visibleObjectsView(clazz);
        if (visibleObjects.isEmpty()) {
            return null;
        }

        final int instanceId = object.getInstanceId();
        for (WorldObject wo : visibleObjects) {
            if (!isMatch(wo, object, clazz, includeSelf, instanceId, range)) {
                continue;
            }

            final T match = clazz.cast(wo);
            if (visitor.visit(state, match)) {
                return match;
            }
        }

        return null;
    }

    private static boolean isMatch(
            WorldObject wo, WorldObject object, Class<?> clazz, boolean includeSelf, int instanceId, int range) {
        return (includeSelf || (wo != object))
                && clazz.isInstance(wo)
                && (wo.getInstanceId() == instanceId)
                && ((range == UNBOUNDED) || (wo.calculateDistance3D(object) <= range));
    }

    private static <T> boolean addMatch(List<T> matches, T match) {
        matches.add(match);
        return false;
    }

    private static boolean stopAtFirst(Object state, WorldObject match) {
        return true;
    }

    /**
     * Candidates are collected before the first call of {@code c}, so {@code c} may add, move or remove objects;
     * one taken out of the world or out of reach meanwhile is skipped.
     */
    public static <T extends WorldObject> void forEachVisibleObject(WorldObject object, Class<T> clazz, Consumer<T> c) {
        WorldPartition.checkOwner();
        forEachMatch(object, clazz, UNBOUNDED, c);
    }

    /**
     * Candidates are collected before the first call of {@code c}, so {@code c} may add, move or remove objects;
     * one taken out of the world or out of reach meanwhile is skipped.
     */
    public static <T extends WorldObject> void forEachVisibleObjectInRange(
            WorldObject object, Class<T> clazz, int range, Consumer<T> c) {
        WorldPartition.checkOwner();
        forEachMatch(object, clazz, range, c);
    }

    /**
     * First hit in region iteration order, not the closest; {@code null} when none, or when {@code object} is null or
     * is outside the world.
     */
    public static <T extends WorldObject> T getFirstVisibleObject(WorldObject object, Class<T> clazz) {
        WorldPartition.checkOwner();
        return walkVisible(object, clazz, false, UNBOUNDED, null, World::stopAtFirst);
    }

    /**
     * First hit in region iteration order, not the closest; {@code null} when none, or when {@code object} is null or
     * is outside the world.
     */
    public static <T extends WorldObject> T getFirstVisibleObjectInRange(
            WorldObject object, Class<T> clazz, int range) {
        WorldPartition.checkOwner();
        return walkVisible(object, clazz, false, range, null, World::stopAtFirst);
    }

    /**
     * First hit in region iteration order, not the closest; {@code null} when none, or when {@code object} is null or
     * is outside the world.
     */
    public static <T extends WorldObject> T getFirstVisibleObject(
            WorldObject object, Class<T> clazz, Predicate<T> predicate) {
        WorldPartition.checkOwner();
        return visitCandidates(object, clazz, UNBOUNDED, predicate, Predicate::test);
    }

    /**
     * First hit in region iteration order, not the closest; {@code null} when none, or when {@code object} is null or
     * is outside the world.
     */
    public static <T extends WorldObject> T getFirstVisibleObjectInRange(
            WorldObject object, Class<T> clazz, int range, Predicate<T> predicate) {
        WorldPartition.checkOwner();
        return visitCandidates(object, clazz, range, predicate, Predicate::test);
    }

    /**
     * Acts at most once, on the first hit in region iteration order, not the closest.
     */
    public static <T extends WorldObject> void forFirstVisibleObject(
            WorldObject object, Class<T> clazz, Consumer<T> action) {
        WorldPartition.checkOwner();
        final T match = getFirstVisibleObject(object, clazz);
        if (match != null) {
            action.accept(match);
        }
    }

    /**
     * Acts at most once, on the first hit in region iteration order, not the closest.
     */
    public static <T extends WorldObject> void forFirstVisibleObjectInRange(
            WorldObject object, Class<T> clazz, int range, Consumer<T> action) {
        WorldPartition.checkOwner();
        final T match = getFirstVisibleObjectInRange(object, clazz, range);
        if (match != null) {
            action.accept(match);
        }
    }

    /**
     * Acts at most once, on the first hit in region iteration order, not the closest.
     */
    public static <T extends WorldObject> void forFirstVisibleObject(
            WorldObject object, Class<T> clazz, Predicate<T> predicate, Consumer<T> action) {
        WorldPartition.checkOwner();
        final T match = getFirstVisibleObject(object, clazz, predicate);
        if (match != null) {
            action.accept(match);
        }
    }

    /**
     * Acts at most once, on the first hit in region iteration order, not the closest.
     */
    public static <T extends WorldObject> void forFirstVisibleObjectInRange(
            WorldObject object, Class<T> clazz, int range, Predicate<T> predicate, Consumer<T> action) {
        WorldPartition.checkOwner();
        final T match = getFirstVisibleObjectInRange(object, clazz, range, predicate);
        if (match != null) {
            action.accept(match);
        }
    }

    /**
     * Inspects every candidate; prefer the {@code getFirst*} variant when any match will do. {@code null} when none.
     */
    public static <T extends WorldObject> T getNearestVisibleObject(WorldObject object, Class<T> clazz) {
        WorldPartition.checkOwner();
        final Scan scan = new Scan().start(object, UNBOUNDED);
        walkVisible(object, clazz, false, UNBOUNDED, scan, Scan::offerNearest);
        return scan.finish(clazz);
    }

    /**
     * Inspects every candidate; prefer the {@code getFirst*} variant when any match will do. {@code null} when none.
     */
    public static <T extends WorldObject> T getNearestVisibleObjectInRange(
            WorldObject object, Class<T> clazz, int range) {
        WorldPartition.checkOwner();
        // The scan checks the range itself, so each distance is computed once.
        final Scan scan = new Scan().start(object, range);
        walkVisible(object, clazz, false, UNBOUNDED, scan, Scan::offerNearest);
        return scan.finish(clazz);
    }

    /**
     * Inspects every candidate; prefer the {@code getFirst*} variant when any match will do. {@code null} when none.
     */
    public static <T extends WorldObject> T getNearestVisibleObject(
            WorldObject object, Class<T> clazz, Predicate<T> predicate) {
        WorldPartition.checkOwner();
        return nearestMatching(object, clazz, UNBOUNDED, predicate);
    }

    /**
     * Inspects every candidate; prefer the {@code getFirst*} variant when any match will do. {@code null} when none.
     */
    public static <T extends WorldObject> T getNearestVisibleObjectInRange(
            WorldObject object, Class<T> clazz, int range, Predicate<T> predicate) {
        WorldPartition.checkOwner();
        return nearestMatching(object, clazz, range, predicate);
    }

    /**
     * Acts at most once. Inspects every candidate; prefer the {@code forFirst*} variant when any match will do.
     */
    public static <T extends WorldObject> void forNearestVisibleObject(
            WorldObject object, Class<T> clazz, Consumer<T> action) {
        WorldPartition.checkOwner();
        final T match = getNearestVisibleObject(object, clazz);
        if (match != null) {
            action.accept(match);
        }
    }

    /**
     * Acts at most once. Inspects every candidate; prefer the {@code forFirst*} variant when any match will do.
     */
    public static <T extends WorldObject> void forNearestVisibleObjectInRange(
            WorldObject object, Class<T> clazz, int range, Consumer<T> action) {
        WorldPartition.checkOwner();
        final T match = getNearestVisibleObjectInRange(object, clazz, range);
        if (match != null) {
            action.accept(match);
        }
    }

    /**
     * Acts at most once. Inspects every candidate; prefer the {@code forFirst*} variant when any match will do.
     */
    public static <T extends WorldObject> void forNearestVisibleObject(
            WorldObject object, Class<T> clazz, Predicate<T> predicate, Consumer<T> action) {
        WorldPartition.checkOwner();
        final T match = getNearestVisibleObject(object, clazz, predicate);
        if (match != null) {
            action.accept(match);
        }
    }

    /**
     * Acts at most once. Inspects every candidate; prefer the {@code forFirst*} variant when any match will do.
     */
    public static <T extends WorldObject> void forNearestVisibleObjectInRange(
            WorldObject object, Class<T> clazz, int range, Predicate<T> predicate, Consumer<T> action) {
        WorldPartition.checkOwner();
        final T match = getNearestVisibleObjectInRange(object, clazz, range, predicate);
        if (match != null) {
            action.accept(match);
        }
    }

    /**
     * Uniform over all matches via a full scan; prefer the {@code getFirst*} variant when order is irrelevant.
     * {@code null} when none.
     */
    public static <T extends WorldObject> T getRandomVisibleObject(WorldObject object, Class<T> clazz) {
        WorldPartition.checkOwner();
        final Scan scan = new Scan().start(object, UNBOUNDED);
        walkVisible(object, clazz, false, UNBOUNDED, scan, Scan::offerRandom);
        return scan.finish(clazz);
    }

    /**
     * Uniform over all matches via a full scan; prefer the {@code getFirst*} variant when order is irrelevant.
     * {@code null} when none.
     */
    public static <T extends WorldObject> T getRandomVisibleObjectInRange(
            WorldObject object, Class<T> clazz, int range) {
        WorldPartition.checkOwner();
        final Scan scan = new Scan().start(object, range);
        walkVisible(object, clazz, false, range, scan, Scan::offerRandom);
        return scan.finish(clazz);
    }

    /**
     * Uniform over all matches via a full scan; prefer the {@code getFirst*} variant when order is irrelevant.
     * {@code null} when none.
     */
    public static <T extends WorldObject> T getRandomVisibleObject(
            WorldObject object, Class<T> clazz, Predicate<T> predicate) {
        WorldPartition.checkOwner();
        return randomMatching(object, clazz, UNBOUNDED, predicate);
    }

    /**
     * Uniform over all matches via a full scan; prefer the {@code getFirst*} variant when order is irrelevant.
     * {@code null} when none.
     */
    public static <T extends WorldObject> T getRandomVisibleObjectInRange(
            WorldObject object, Class<T> clazz, int range, Predicate<T> predicate) {
        WorldPartition.checkOwner();
        return randomMatching(object, clazz, range, predicate);
    }

    /**
     * Acts at most once. Uniform over all matches via a full scan; prefer the {@code forFirst*} variant when order
     * is irrelevant.
     */
    public static <T extends WorldObject> void forRandomVisibleObject(
            WorldObject object, Class<T> clazz, Consumer<T> action) {
        WorldPartition.checkOwner();
        final T match = getRandomVisibleObject(object, clazz);
        if (match != null) {
            action.accept(match);
        }
    }

    /**
     * Acts at most once. Uniform over all matches via a full scan; prefer the {@code forFirst*} variant when order
     * is irrelevant.
     */
    public static <T extends WorldObject> void forRandomVisibleObjectInRange(
            WorldObject object, Class<T> clazz, int range, Consumer<T> action) {
        WorldPartition.checkOwner();
        final T match = getRandomVisibleObjectInRange(object, clazz, range);
        if (match != null) {
            action.accept(match);
        }
    }

    /**
     * Acts at most once. Uniform over all matches via a full scan; prefer the {@code forFirst*} variant when order
     * is irrelevant.
     */
    public static <T extends WorldObject> void forRandomVisibleObject(
            WorldObject object, Class<T> clazz, Predicate<T> predicate, Consumer<T> action) {
        WorldPartition.checkOwner();
        final T match = getRandomVisibleObject(object, clazz, predicate);
        if (match != null) {
            action.accept(match);
        }
    }

    /**
     * Acts at most once. Uniform over all matches via a full scan; prefer the {@code forFirst*} variant when order
     * is irrelevant.
     */
    public static <T extends WorldObject> void forRandomVisibleObjectInRange(
            WorldObject object, Class<T> clazz, int range, Predicate<T> predicate, Consumer<T> action) {
        WorldPartition.checkOwner();
        final T match = getRandomVisibleObjectInRange(object, clazz, range, predicate);
        if (match != null) {
            action.accept(match);
        }
    }

    public static void broadcastToSelfAndVisiblePlayers(WorldObject object, ServerPacket packet) {
        WorldPartition.checkOwner();
        // A send can close the session and take the player out of its region, so the recipients are collected first.
        try (ScratchBuffers.Snapshot<Player> players = ScratchBuffers.empty()) {
            walkVisible(object, Player.class, true, UNBOUNDED, players, World::addMatch);
            packet.sendToAll(players);
        }
    }

    /** To the player and those around it, and no farther: a flash too small to see from a distance. */
    public static <E extends ViewEvent & CrowdEvent> void emitInRange(Player player, E event, int range) {
        WorldPartition.checkOwner();
        try (ScratchBuffers.Snapshot<Player> players = ScratchBuffers.empty()) {
            walkVisible(player, Player.class, true, range, players, World::addMatch);
            players.removeIf(viewer -> !Replication.reaches(player, event.crowdKind(), viewer));
            Replication.tell(players, event);
        }
    }

    public static void broadcastToAllOnlinePlayers(ServerPacket packet) {
        WorldPartition.checkOwner();
        // A failed send can close the session, which takes the player out of the world.
        try (ScratchBuffers.Snapshot<Player> players = ScratchBuffers.snapshot(allPlayers.values())) {
            packet.<Player>sendTo(send -> {
                for (int i = 0; i < players.size(); i++) {
                    final Player player = players.get(i);
                    if (player.isOnline()) {
                        send.accept(player);
                    }
                }
            });
        }
    }

    public static void broadcastToAllOnlinePlayers(ViewEvent event) {
        WorldPartition.checkOwner();
        try (ScratchBuffers.Snapshot<Player> players = ScratchBuffers.snapshot(allPlayers.values())) {
            Audience.emit(event, send -> {
                for (int i = 0; i < players.size(); i++) {
                    final Player player = players.get(i);
                    if (player.isOnline()) {
                        send.accept(player.getPort());
                    }
                }
            });
        }
    }

    public static void broadcastToAllOnlinePlayers(String text) {
        WorldPartition.checkOwner();
        broadcastToAllOnlinePlayers(text, false);
    }

    public static void broadcastToAllOnlinePlayers(String text, boolean isCritical) {
        WorldPartition.checkOwner();
        broadcastToAllOnlinePlayers(
                ChatMessage.ofServer(isCritical ? ChatType.CRITICAL_ANNOUNCE : ChatType.ANNOUNCEMENT, null, text));
    }

    public static void broadcastToAllOnlinePlayersOnScreen(String text) {
        WorldPartition.checkOwner();
        broadcastToAllOnlinePlayers(ScreenLineShown.of(text, Duration.ofSeconds(10)));
    }

    /**
     * The region the object enters, created when it is the first there; {@code null} and disposed of outside the world.
     */
    public static WorldRegion regionAt(WorldObject object) {
        WorldPartition.checkOwner();
        final int x = regionX(object.getX());
        final int y = regionY(object.getY());
        if (!isInGrid(x, y)) {
            disposeOutOfBoundsObject(object);
            return null;
        }

        final int z = regionZ(object.getZ());
        if (object.isDoor() || object.isFence()) {
            // Every region around a door or a fence knows it, so a move or a sight line starting there finds it.
            createAround(x, y, z);
        }
        return regionAt(x, y, z);
    }

    /** {@code null} where nothing has entered yet: there is no object, door or fence around. */
    public static WorldRegion findRegion(int x, int y, int z) {
        WorldPartition.checkOwner();
        final int regionX = regionX(x);
        final int regionY = regionY(y);
        if (!isInGrid(regionX, regionY)) {
            log.warn("Incorrect world region X: {} Y: {} Z: {}", regionX, regionY, regionZ(z));
            return null;
        }
        return worldRegions[regionX][regionY][regionZ(z)];
    }

    private static WorldRegion regionAt(int x, int y, int z) {
        final WorldRegion existing = worldRegions[x][y][z];
        if (existing != null) {
            return existing;
        }

        final WorldRegion created = new WorldRegion(x, y, z);
        worldRegions[x][y][z] = created;
        created.setSurroundingRegions(existingAround(x, y, z));
        // The far edge is in nobody's surroundings, yet has its own.
        for (int sx = Math.max(x - 1, 0); sx <= Math.min(x + 1, REGIONS_X); sx++) {
            for (int sy = Math.max(y - 1, 0); sy <= Math.min(y + 1, REGIONS_Y); sy++) {
                for (int sz = Math.max(z - 1, 0); sz <= Math.min(z + 1, REGIONS_Z - 1); sz++) {
                    final WorldRegion near = worldRegions[sx][sy][sz];
                    if ((near != null) && (near != created)) {
                        near.setSurroundingRegions(existingAround(sx, sy, sz));
                    }
                }
            }
        }
        created.joinActivity();
        return created;
    }

    static void createAround(int x, int y, int z) {
        for (int sx = Math.max(x - 1, 0); sx <= Math.min(x + 1, REGIONS_X - 1); sx++) {
            for (int sy = Math.max(y - 1, 0); sy <= Math.min(y + 1, REGIONS_Y - 1); sy++) {
                for (int sz = Math.max(z - 1, 0); sz <= Math.min(z + 1, REGIONS_Z - 1); sz++) {
                    regionAt(sx, sy, sz);
                }
            }
        }
    }

    private static WorldRegion[] existingAround(int x, int y, int z) {
        final List<WorldRegion> existing = new ArrayList<>();
        for (int sx = Math.max(x - 1, 0); sx <= Math.min(x + 1, REGIONS_X - 1); sx++) {
            for (int sy = Math.max(y - 1, 0); sy <= Math.min(y + 1, REGIONS_Y - 1); sy++) {
                for (int sz = Math.max(z - 1, 0); sz <= Math.min(z + 1, REGIONS_Z - 1); sz++) {
                    final WorldRegion region = worldRegions[sx][sy][sz];
                    if (region != null) {
                        existing.add(region);
                    }
                }
            }
        }
        return existing.isEmpty() ? NO_REGIONS : existing.toArray(NO_REGIONS);
    }

    /** The existing regions around the object, its own first when it exists. Creates none. */
    static WorldRegion[] regionsAround(WorldObject object) {
        if (object == null) {
            return NO_REGIONS;
        }

        final int x = regionX(object.getX());
        final int y = regionY(object.getY());
        if (!isInGrid(x, y)) {
            disposeOutOfBoundsObject(object);
            return NO_REGIONS;
        }

        final int z = regionZ(object.getZ());
        final WorldRegion region = worldRegions[x][y][z];
        return region == null ? existingAround(x, y, z) : region.surroundingRegionsArray();
    }

    private static boolean isInGrid(int regionX, int regionY) {
        return (regionX >= 0) && (regionX <= REGIONS_X) && (regionY >= 0) && (regionY <= REGIONS_Y);
    }

    private static int regionX(int x) {
        return (x >> SHIFT_BY) + OFFSET_X;
    }

    private static int regionY(int y) {
        return (y >> SHIFT_BY) + OFFSET_Y;
    }

    private static int regionZ(int z) {
        if (z < WORLD_Z_MIN) {
            return 0;
        }
        if (z >= WORLD_Z_MAX) {
            return REGIONS_Z - 1;
        }

        return (z - WORLD_Z_MIN) / Z_REGION_SIZE;
    }

    public static void disposeOutOfBoundsObject(WorldObject object) {
        WorldPartition.checkOwner();
        if (object instanceof Player player) {
            object.asCreature().stopMove(player.getLastServerPosition());
        } else if (object.isSummon()) {
            final Summon summon = object.asSummon();
            summon.unSummon(summon.getOwner());
        } else if (allObjects.remove(object.getObjectId()) != null) {
            if (object.isNpc()) {
                final Npc npc = object.asNpc();
                log.warn(
                        "Deleting npc {} NPCID[{}] from invalid location X:{} Y:{} Z:{}",
                        object.getName(),
                        npc.getId(),
                        object.getX(),
                        object.getY(),
                        object.getZ());
                npc.deleteMe();

                final Spawn spawn = npc.getSpawn();
                if (spawn != null) {
                    log.warn(
                            "Spawn location X:{} Y:{} Z:{} Heading:{}",
                            spawn.getX(),
                            spawn.getY(),
                            spawn.getZ(),
                            spawn.getHeading());
                }
            } else if (object.isCreature()) {
                log.warn(
                        "Deleting object {} OID[{}] from invalid location X:{} Y:{} Z:{}",
                        object.getName(),
                        object.getObjectId(),
                        object.getX(),
                        object.getY(),
                        object.getZ());
                object.asCreature().deleteMe();
            }

            if (object.getWorldRegion() != null) {
                removeVisibleObject(object, object.getWorldRegion());
            }
        }
    }

    /**
     * Returns true to stop the walk at that match. A {@link #walkVisible} visitor runs during the live walk and only
     * updates state; a {@link #visitCandidates} visitor runs over collected candidates and may call out.
     */
    @FunctionalInterface
    private interface MatchVisitor<T, S> {
        boolean visit(S state, T match);
    }

    private static final class Scan {
        private WorldObject reference;
        private int range;
        private WorldObject best;
        private double bestDistance;
        private int count;

        private Scan start(WorldObject reference, int range) {
            this.reference = reference;
            this.range = range;
            best = null;
            bestDistance = Double.MAX_VALUE;
            count = 0;
            return this;
        }

        private boolean offerNearest(WorldObject candidate) {
            final double distance = candidate.calculateDistance3D(reference);
            if ((distance <= range) && (distance < bestDistance)) {
                bestDistance = distance;
                best = candidate;
            }

            return false;
        }

        // Reservoir sampling (Algorithm R, k = 1): uniform over every candidate offered, without collecting them.
        private boolean offerRandom(WorldObject candidate) {
            count++;
            if (ClockBridge.random().nextInt(count) == 0) {
                best = candidate;
            }

            return false;
        }

        private <T> T finish(Class<T> clazz) {
            return clazz.cast(best);
        }
    }
}
