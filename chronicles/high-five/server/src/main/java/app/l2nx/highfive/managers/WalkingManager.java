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
package app.l2nx.highfive.managers;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.data.holders.NpcRoutesHolder;
import app.l2nx.highfive.data.xml.IXmlReader;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.holders.npc.WalkInfo;
import app.l2nx.highfive.entity.actor.holders.npc.WalkNode;
import app.l2nx.highfive.entity.actor.holders.npc.WalkRoute;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.entity.actor.tasks.npc.walker.ArrivedTask;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcMoveNodeArrived;
import app.l2nx.highfive.network.NpcStringId;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import it.unimi.dsi.fastutil.ints.IntSets;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * @author GKR
 */
@Slf4j
@SingleWriter
public class WalkingManager implements IXmlReader {

    public static final byte NO_REPEAT = -1;
    public static final byte REPEAT_GO_BACK = 0;
    public static final byte REPEAT_GO_FIRST = 1;
    public static final byte REPEAT_TELE_FIRST = 2;
    public static final byte REPEAT_RANDOM = 3;

    private IntSet targetedNpcIds;
    private Map<String, WalkRoute> routes;
    private Int2ObjectMap<NpcRoutesHolder> routesToAttach;
    private IntOpenHashSet loadingTargetedNpcIds;
    private Map<String, WalkRoute> loadingRoutes;
    private Int2ObjectOpenHashMap<NpcRoutesHolder> loadingRoutesToAttach;

    private final Int2ObjectLinkedOpenHashMap<WalkInfo> activeRoutes = new Int2ObjectLinkedOpenHashMap<>();
    private final Int2ObjectOpenHashMap<ScheduledFuture<?>> startMoveTasks = new Int2ObjectOpenHashMap<>();
    private final Int2ObjectOpenHashMap<ScheduledFuture<?>> arriveTasks = new Int2ObjectOpenHashMap<>();

    protected WalkingManager() {
        load();
    }

    @Override
    public void load() {
        WorldPartition.assertOwner();
        loadingTargetedNpcIds = new IntOpenHashSet();
        loadingRoutes = new HashMap<>();
        loadingRoutesToAttach = new Int2ObjectOpenHashMap<>();
        parseDatapackFile("data/Routes.xml");
        targetedNpcIds = IntSets.unmodifiable(loadingTargetedNpcIds);
        routes = Map.copyOf(loadingRoutes);
        routesToAttach = Int2ObjectMaps.unmodifiable(loadingRoutesToAttach);
        loadingTargetedNpcIds = null;
        loadingRoutes = null;
        loadingRoutesToAttach = null;
        endWalksOfRemovedRoutes();
        log.info("Loaded {} walking routes.", routes.size());
    }

    // A walk resolves its route by name on every step, so a walk whose route a reload removed would fail on its next.
    private void endWalksOfRemovedRoutes() {
        for (ObjectIterator<Int2ObjectMap.Entry<WalkInfo>> walks =
                        activeRoutes.int2ObjectEntrySet().fastIterator();
                walks.hasNext(); ) {
            final Int2ObjectMap.Entry<WalkInfo> entry = walks.next();
            final int objectId = entry.getIntKey();
            final WalkInfo walk = entry.getValue();
            final WalkRoute route = walk.getRoute();
            // A route that kept its name but lost the walk's node would hold the walker at its last node for good.
            if ((route == null) || (walk.getCurrentNodeId() >= route.getNodesCount())) {
                walks.remove();
                cancelTasks(objectId, walk);
            }
        }
    }

    @Override
    public void parseDocument(Document document, File file) {
        WorldPartition.assertOwner();
        for (Node d = document.getFirstChild().getFirstChild(); d != null; d = d.getNextSibling()) {
            if (d.getNodeName().equals("route")) {
                final String routeName = parseString(d.getAttributes(), "name");
                final boolean repeat = parseBoolean(d.getAttributes(), "repeat");
                final String repeatStyle = d.getAttributes()
                        .getNamedItem("repeatStyle")
                        .getNodeValue()
                        .toLowerCase();
                final byte repeatType;
                switch (repeatStyle) {
                    case "back": {
                        repeatType = REPEAT_GO_BACK;
                        break;
                    }
                    case "cycle": {
                        repeatType = REPEAT_GO_FIRST;
                        break;
                    }
                    case "conveyor": {
                        repeatType = REPEAT_TELE_FIRST;
                        break;
                    }
                    case "random": {
                        repeatType = REPEAT_RANDOM;
                        break;
                    }
                    default: {
                        repeatType = NO_REPEAT;
                        break;
                    }
                }

                final List<WalkNode> list = new ArrayList<>();
                for (Node r = d.getFirstChild(); r != null; r = r.getNextSibling()) {
                    if (r.getNodeName().equals("point")) {
                        final NamedNodeMap attrs = r.getAttributes();
                        final int x = parseInteger(attrs, "X");
                        final int y = parseInteger(attrs, "Y");
                        final int z = parseInteger(attrs, "Z");
                        final int delay = parseInteger(attrs, "delay");
                        final boolean run = parseBoolean(attrs, "run");
                        NpcStringId npcString = null;
                        String chatString = null;
                        Node node = attrs.getNamedItem("string");
                        if (node != null) {
                            chatString = node.getNodeValue();
                        } else {
                            node = attrs.getNamedItem("npcString");
                            if (node != null) {
                                npcString = NpcStringId.getNpcStringId(node.getNodeValue());
                                if (npcString == null) {
                                    log.warn("Unknown npcString '{}' for route '{}'", node.getNodeValue(), routeName);
                                    continue;
                                }
                            } else {
                                node = attrs.getNamedItem("npcStringId");
                                if (node != null) {
                                    npcString = NpcStringId.getNpcStringId(Integer.parseInt(node.getNodeValue()));
                                    if (npcString == null) {
                                        log.warn(
                                                "Unknown npcString '{}' for route '{}'",
                                                node.getNodeValue(),
                                                routeName);
                                        continue;
                                    }
                                }
                            }
                        }

                        list.add(new WalkNode(x, y, z, delay, run, npcString, chatString));
                    } else if (r.getNodeName().equals("target")) {
                        final NamedNodeMap attrs = r.getAttributes();
                        try {
                            final int npcId =
                                    Integer.parseInt(attrs.getNamedItem("id").getNodeValue());
                            final int x = Integer.parseInt(
                                    attrs.getNamedItem("spawnX").getNodeValue());
                            final int y = Integer.parseInt(
                                    attrs.getNamedItem("spawnY").getNodeValue());
                            final int z = Integer.parseInt(
                                    attrs.getNamedItem("spawnZ").getNodeValue());
                            if (NpcData.getInstance().getTemplate(npcId) != null) {
                                loadingRoutesToAttach
                                        .computeIfAbsent(npcId, _ -> new NpcRoutesHolder())
                                        .addRoute(routeName, new Location(x, y, z));
                                loadingTargetedNpcIds.add(npcId);
                            }
                        } catch (Exception e) {
                            log.warn("Error in target definition for route '{}'", routeName);
                        }
                    }
                }

                loadingRoutes.put(routeName, new WalkRoute(routeName, list, repeat, repeatType));
            }
        }
    }

    public boolean isOnWalk(Npc npc) {
        WorldPartition.assertOwner();
        final Monster monster = npc.isMonster()
                ? npc.asMonster().getLeader() == null
                        ? npc.asMonster()
                        : npc.asMonster().getLeader()
                : null;
        if (((monster != null) && !isRegistered(monster)) || !isRegistered(npc)) {
            return false;
        }

        final WalkInfo walk =
                monster != null ? activeRoutes.get(monster.getObjectId()) : activeRoutes.get(npc.getObjectId());
        return !walk.isStoppedByAttack() && !walk.isSuspended();
    }

    public WalkRoute getRoute(String route) {
        WorldPartition.assertOwner();
        return routes.get(route);
    }

    public boolean isTargeted(Npc npc) {
        WorldPartition.assertOwner();
        return targetedNpcIds.contains(npc.getId());
    }

    private boolean isRegistered(Npc npc) {
        return activeRoutes.containsKey(npc.getObjectId());
    }

    public String getRouteName(Npc npc) {
        WorldPartition.assertOwner();
        final WalkInfo walk = activeRoutes.get(npc.getObjectId());
        return walk == null ? null : walk.getRouteName();
    }

    public void startMoving(Npc npc, String routeName) {
        WorldPartition.assertOwner();
        if (routes.containsKey(routeName) && (npc != null) && !npc.isDead()) {
            if (!activeRoutes.containsKey(npc.getObjectId())) {
                if ((npc.getAI().getIntention() == Intention.ACTIVE)
                        || (npc.getAI().getIntention() == Intention.IDLE)) {
                    final WalkInfo walk = new WalkInfo(routeName);
                    WalkNode node = walk.getCurrentNode();

                    if ((npc.getX() == node.getX()) && (npc.getY() == node.getY())) {
                        walk.calculateNextNode(npc);
                        node = walk.getCurrentNode();
                    }

                    if (!npc.isInsideRadius3D(node, 3000)) {
                        log.warn(
                                "Route '{}': NPC (id={}, x={}, y={}, z={}) is too far from starting point (node x={},"
                                        + " y={}, z={}, range={}). Teleporting to proper location.",
                                routeName,
                                npc.getId(),
                                npc.getX(),
                                npc.getY(),
                                npc.getZ(),
                                node.getX(),
                                node.getY(),
                                node.getZ(),
                                npc.calculateDistance3D(node));
                        npc.teleToLocation(node);
                    }

                    if (node.runToLocation()) {
                        npc.setRunning();
                    } else {
                        npc.setWalking();
                    }

                    npc.getAI().setIntentionMoveTo(node);

                    walk.setWalkCheckTask(WorldPartition.loop()
                            .scheduleAtFixedRate(
                                    () -> startMoving(npc, routeName), 10000, 10000, TimeUnit.MILLISECONDS));

                    npc.setWalker();
                    activeRoutes.put(npc.getObjectId(), walk);
                } else if (!startMoveTasks.containsKey(npc.getObjectId())) {
                    final int objectId = npc.getObjectId();
                    startMoveTasks.put(
                            objectId,
                            WorldPartition.loop()
                                    .schedule(
                                            () -> {
                                                startMoveTasks.remove(objectId);
                                                startMoving(npc, routeName);
                                            },
                                            10000,
                                            TimeUnit.MILLISECONDS));
                }
            } else {
                if (activeRoutes.containsKey(npc.getObjectId())
                        && ((npc.getAI().getIntention() == Intention.ACTIVE)
                                || (npc.getAI().getIntention() == Intention.IDLE))) {
                    final WalkInfo walk = activeRoutes.get(npc.getObjectId());
                    if (walk == null) {
                        return;
                    }

                    if (walk.isBlocked() || walk.isSuspended()) {
                        return;
                    }

                    walk.setBlocked(true);
                    final WalkNode node = walk.getCurrentNode();
                    if (node.runToLocation()) {
                        npc.setRunning();
                    } else {
                        npc.setWalking();
                    }

                    npc.getAI().setIntentionMoveTo(node);
                    walk.setBlocked(false);
                    walk.setStoppedByAttack(false);
                }
            }
        }
    }

    public void cancelMoving(Npc npc) {
        WorldPartition.assertOwner();
        cancelTasks(npc.getObjectId(), activeRoutes.remove(npc.getObjectId()));
    }

    boolean hasScheduledTasks(Npc npc) {
        WorldPartition.assertOwner();
        return startMoveTasks.containsKey(npc.getObjectId()) || arriveTasks.containsKey(npc.getObjectId());
    }

    private void cancelTasks(int objectId, WalkInfo walk) {
        cancel(startMoveTasks.remove(objectId));
        cancel(arriveTasks.remove(objectId));
        if (walk != null) {
            cancel(walk.getWalkCheckTask());
        }
    }

    private static void cancel(ScheduledFuture<?> task) {
        if (task != null) {
            task.cancel(true);
        }
    }

    public void resumeMoving(Npc npc) {
        WorldPartition.assertOwner();
        final WalkInfo walk = activeRoutes.get(npc.getObjectId());
        if (walk != null) {
            walk.setSuspended(false);
            walk.setStoppedByAttack(false);
            startMoving(npc, walk.getRoute().getName());
        }
    }

    /** A suspended walk restarts only through {@link #resumeMoving}. */
    public void stopMoving(Npc npc, boolean suspend, boolean stoppedByAttack) {
        WorldPartition.assertOwner();
        final Monster monster = npc.isMonster()
                ? npc.asMonster().getLeader() == null
                        ? npc.asMonster()
                        : npc.asMonster().getLeader()
                : null;
        if (((monster != null) && !isRegistered(monster)) || !isRegistered(npc)) {
            return;
        }

        final WalkInfo walk =
                monster != null ? activeRoutes.get(monster.getObjectId()) : activeRoutes.get(npc.getObjectId());
        walk.setSuspended(suspend);
        walk.setStoppedByAttack(stoppedByAttack);

        if (monster != null) {
            monster.stopMove(null);
            monster.getAI().setIntentionActive();
        } else {
            npc.stopMove(null);
            npc.getAI().setIntentionActive();
        }
    }

    public void onArrived(Npc npc) {
        WorldPartition.assertOwner();
        if (!activeRoutes.containsKey(npc.getObjectId())) {
            return;
        }

        if (EventDispatcher.getInstance().hasListener(EventType.ON_NPC_MOVE_NODE_ARRIVED, npc)) {
            EventDispatcher.getInstance().notifyEventAsync(new OnNpcMoveNodeArrived(npc), npc);
        }

        final WalkInfo walk = activeRoutes.get(npc.getObjectId());

        if ((walk.getCurrentNodeId() < 0)
                || (walk.getCurrentNodeId() >= walk.getRoute().getNodesCount())) {
            return;
        }

        final List<WalkNode> nodelist = walk.getRoute().getNodeList();
        final WalkNode node = nodelist.get(Math.min(walk.getCurrentNodeId(), nodelist.size() - 1));
        if (!npc.isInsideRadius2D(node, 10)) {
            return;
        }

        walk.calculateNextNode(npc);
        walk.setBlocked(true); // Cleared by ArrivedTask; keeps the walk check task off during the node delay.
        if (node.getNpcString() != null) {
            npc.broadcastSay(ChatType.NPC_GENERAL, node.getNpcString());
        } else if (!node.getChatText().isEmpty()) {
            npc.broadcastSay(ChatType.NPC_GENERAL, node.getChatText());
        }

        final int objectId = npc.getObjectId();
        // The last node of a route that does not repeat ended the walk: an arrival would start the route again.
        if (activeRoutes.get(objectId) != walk) {
            return;
        }

        if (!arriveTasks.containsKey(objectId)) {
            final ArrivedTask arrival = new ArrivedTask(npc, walk);
            arriveTasks.put(
                    objectId,
                    WorldPartition.loop()
                            .schedule(
                                    () -> {
                                        arriveTasks.remove(objectId);
                                        arrival.run();
                                    },
                                    100 + (node.getDelay() * 1000),
                                    TimeUnit.MILLISECONDS));
        }
    }

    public void onDeath(Npc npc) {
        WorldPartition.assertOwner();
        cancelMoving(npc);
    }

    public void onSpawn(Npc npc) {
        WorldPartition.assertOwner();
        if (routesToAttach.containsKey(npc.getId())) {
            final String routeName = routesToAttach.get(npc.getId()).getRouteName(npc);
            if (!routeName.isEmpty()) {
                startMoving(npc, routeName);
            }
        }
    }

    public static WalkingManager getInstance() {
        WorldPartition.assertOwner();
        return SingletonHolder.INSTANCE;
    }

    private static class SingletonHolder {
        protected static final WalkingManager INSTANCE = new WalkingManager();
    }
}
