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
package app.l2nx.highfive.mechanics.sevensigns;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.DimensionalRiftManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.message.view.EarthquakeFelt;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.sevensigns.RiftSettings;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * @author kombat, BazookaRpm
 */
@SingleWriter
public class DimensionalRift {
    protected byte type;

    protected Party party;
    protected List<Byte> completedRooms = new ArrayList<>();
    private static final long FIVE_SECONDS = 5000;
    protected byte currentJump = 1; // Initialize to 1 to count the initial room.

    private ScheduledFuture<?> teleporterTask;
    private ScheduledFuture<?> spawnTask;
    private ScheduledFuture<?> earthQuakeTask;

    protected byte currentRoom = -1;

    private final Set<Player> deadMemberList = new LinkedHashSet<>();
    private final Set<Player> left = new LinkedHashSet<>();

    private boolean bossRoom = false;
    private boolean jumpChosen = false;

    public DimensionalRift(Party party, byte type, byte room) {
        DimensionalRiftManager.getInstance().getRoom(type, room).setPartyInside(true);

        this.type = type;
        this.party = party;
        currentRoom = room;

        final Location coords = getRoomCoord(room);
        party.setDimensionalRift(this);
        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            party.collectMembers(members);
            for (Player p : members) {
                final Quest riftQuest = ScriptManager.getInstance().getQuest(635);
                if (riftQuest != null) {
                    QuestState qs = p.getQuestState(riftQuest.getName());
                    if (qs == null) {
                        qs = riftQuest.newQuestState(p);
                    }

                    if (!qs.isStarted()) {
                        qs.startQuest();
                    }
                }

                p.teleToLocation(coords);
            }
        }

        checkBossRoom(room);
        createSpawnTimer(currentRoom);
        createTeleporterTimer(true);
    }

    public byte getType() {
        WorldPartition.assertOwner();
        return type;
    }

    public byte getCurrentRoom() {
        WorldPartition.assertOwner();
        return currentRoom;
    }

    public boolean hasLeft(Player player) {
        WorldPartition.assertOwner();
        return left.contains(player);
    }

    protected void createTeleporterTimer(boolean reasonTP) {
        if (party == null) {
            return;
        }

        cancel(teleporterTask);
        cancel(earthQuakeTask);

        final Runnable teleport = () -> {
            if (currentRoom > -1) {
                DimensionalRiftManager.getInstance()
                        .getRoom(type, currentRoom)
                        .unspawn()
                        .setPartyInside(false);
            }

            // Check if there are still available jumps.
            if (reasonTP && (currentJump < getMaxJumps()) && (party.getMemberCount() > deadMemberList.size())) {
                currentJump++;

                completedRooms.add(currentRoom);
                currentRoom = -1;

                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                    party.collectMembers(members);
                    for (Player p : members) {
                        if (!left.contains(p)) {
                            teleportToNextRoom(p);
                        }
                    }
                }

                createTeleporterTimer(true);
                createSpawnTimer(currentRoom);
            } else {
                end();
            }
        };

        if (reasonTP) {
            final long jumpTime = calcTimeToNextJump();
            teleporterTask = WorldPartition.loop()
                    .schedule(teleport, jumpTime, TimeUnit.MILLISECONDS); // Teleporter task, 8-10 minutes

            earthQuakeTask = WorldPartition.loop()
                    .schedule(
                            () -> {
                                try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
                                    party.collectMembers(members);
                                    for (Player p : members) {
                                        if (!left.contains(p)) {
                                            p.tell(EarthquakeFelt.at(p, 65, Duration.ofSeconds(9)));
                                        }
                                    }
                                }
                            },
                            jumpTime - 7000,
                            TimeUnit.MILLISECONDS);
        } else {
            teleporterTask = WorldPartition.loop()
                    .schedule(teleport, FIVE_SECONDS, TimeUnit.MILLISECONDS); // incorrect party member invited.
        }
    }

    public void createSpawnTimer(byte room) {
        WorldPartition.assertOwner();
        cancel(spawnTask);
        spawnTask = WorldPartition.loop()
                .schedule(
                        () -> {
                            // A jump that teleported nobody leaves the rift between rooms.
                            final DimensionalRiftRoom target =
                                    DimensionalRiftManager.getInstance().getRoom(type, room);
                            if (target != null) {
                                target.spawn();
                            }
                        },
                        GameSettings.RIFT.get().monstersAfter().toMillis(),
                        TimeUnit.MILLISECONDS);
    }

    /** A task already running is left to finish. */
    private void cancelScheduledWork() {
        cancel(teleporterTask);
        cancel(spawnTask);
        cancel(earthQuakeTask);
    }

    private static void cancel(ScheduledFuture<?> task) {
        if (task != null) {
            task.cancel(false);
        }
    }

    public void partyMemberInvited() {
        WorldPartition.assertOwner();
        createTeleporterTimer(false);
    }

    private boolean areTooFewInside() {
        return (party.getMemberCount() - left.size()) < GameSettings.RIFT.get().minParty();
    }

    public void partyMemberExited(Player player) {
        WorldPartition.assertOwner();
        deadMemberList.remove(player);

        final boolean stoodInside = !left.remove(player);

        if (areTooFewInside() || (party.getMemberCount() == 1)) {
            final List<Player> inside = membersInside();
            // The party has let him go already. Of two it lets the leader go first, also when it is the other who
            // leaves the game.
            if (stoodInside) {
                inside.add(player);
            }
            end(inside);
        }
    }

    public void manualTeleport(Player player, Npc npc) {
        WorldPartition.assertOwner();
        final Party party = player.getParty();
        if ((party == null) || !party.isInDimensionalRift()) {
            return;
        }

        if (player.getObjectId() != party.getLeaderObjectId()) {
            DimensionalRiftManager.getInstance()
                    .showHtmlFile(player, "data/html/seven_signs/rift/NotPartyLeader.htm", npc);
            return;
        }

        // The party chooses one of its jumps itself.
        if (jumpChosen || (currentJump >= getMaxJumps())) {
            DimensionalRiftManager.getInstance()
                    .showHtmlFile(player, "data/html/seven_signs/rift/AlreadyTeleported.htm", npc);
            return;
        }

        jumpChosen = true;
        currentJump++;

        DimensionalRiftManager.getInstance()
                .getRoom(type, currentRoom)
                .unspawn()
                .setPartyInside(false);
        completedRooms.add(currentRoom);
        currentRoom = -1;

        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            this.party.collectMembers(members);
            for (Player p : members) {
                if (!left.contains(p)) {
                    teleportToNextRoom(p);
                }
            }
        }

        DimensionalRiftManager.getInstance().getRoom(type, currentRoom).setPartyInside(true);

        createSpawnTimer(currentRoom);
        createTeleporterTimer(true);
    }

    public void manualExitRift(Player player, Npc npc) {
        WorldPartition.assertOwner();
        final Party party = player.getParty();
        if ((party == null) || !party.isInDimensionalRift()) {
            return;
        }

        if (player.getObjectId() != party.getLeaderObjectId()) {
            DimensionalRiftManager.getInstance()
                    .showHtmlFile(player, "data/html/seven_signs/rift/NotPartyLeader.htm", npc);
            return;
        }

        end();
    }

    protected void teleportToNextRoom(Player player) {
        if (currentRoom == -1) {
            List<Byte> emptyRooms;
            do {
                emptyRooms = DimensionalRiftManager.getInstance().getFreeRooms(type);

                // Do not tp in the same room a second time
                emptyRooms.removeAll(completedRooms);

                // If no room left, find any empty
                if (emptyRooms.isEmpty()) {
                    emptyRooms = DimensionalRiftManager.getInstance().getFreeRooms(type);
                }

                currentRoom = emptyRooms.get(ClockBridge.random().nextInt(emptyRooms.size()));
            } while (DimensionalRiftManager.getInstance()
                    .getRoom(type, currentRoom)
                    .isPartyInside());
        }

        DimensionalRiftManager.getInstance().getRoom(type, currentRoom).setPartyInside(true);
        checkBossRoom(currentRoom);
        player.teleToLocation(getRoomCoord(currentRoom));
    }

    protected void teleportToWaitingRoom(Player player) {
        DimensionalRiftManager.getInstance().teleportToWaitingRoom(player);
        final Quest riftQuest = ScriptManager.getInstance().getQuest(635);
        if (riftQuest != null) {
            final QuestState qs = player.getQuestState(riftQuest.getName());
            if ((qs != null) && qs.isCond(1)) {
                qs.exitQuest(true, true);
            }
        }
    }

    public void killRift() {
        WorldPartition.assertOwner();
        completedRooms.clear();

        if (party != null) {
            party.setDimensionalRift(null);
        }

        party = null;
        left.clear();
        deadMemberList.clear();

        cancelScheduledWork();

        // Between a jump and the next room assignment the rift holds no room (currentRoom is -1).
        final DimensionalRiftRoom room = DimensionalRiftManager.getInstance().getRoom(type, currentRoom);
        if (room != null) {
            room.unspawn().setPartyInside(false);
        }
    }

    private long calcTimeToNextJump() {
        final RiftSettings settings = GameSettings.RIFT.get();
        final int shortest = Math.toIntExact(settings.shortestStay().toSeconds());
        final int longest = Math.toIntExact(settings.longestStay().toSeconds());
        final int time = (shortest < longest ? ClockBridge.random().nextInt(shortest, longest + 1) : shortest) * 1000;
        return bossRoom ? (long) (time * settings.stayWithBoss()) : time;
    }

    public void memberDead(Player player) {
        WorldPartition.assertOwner();
        if (!deadMemberList.contains(player)) {
            deadMemberList.add(player);
        }
    }

    public void memberRessurected(Player player) {
        WorldPartition.assertOwner();
        if (!left.contains(player)) {
            deadMemberList.remove(player);
        }
    }

    /** Anywhere but into the room of its party is out of the rift for good: a village after a death, a scroll of escape. */
    public void memberTeleported(Player player) {
        WorldPartition.assertOwner();
        final DimensionalRiftRoom room = DimensionalRiftManager.getInstance().getRoom(type, currentRoom);
        if (room.checkIfInZone(player.getX(), player.getY(), player.getZ()) || !left.add(player)) {
            return;
        }

        deadMemberList.add(player);
        if (areTooFewInside()) {
            end();
        }
    }

    /** Whoever is still inside goes back to the waiting room. */
    private void end() {
        end(membersInside());
    }

    private List<Player> membersInside() {
        final List<Player> inside = new ArrayList<>(party.getMembers());
        inside.removeAll(left);
        return inside;
    }

    private void end(List<Player> inside) {
        // First, or each of them would be one more who leaves it.
        killRift();
        inside.forEach(this::teleportToWaitingRoom);
    }

    public void checkBossRoom(byte room) {
        WorldPartition.assertOwner();
        bossRoom = DimensionalRiftManager.getInstance().getRoom(type, room).isBossRoom();
    }

    public Location getRoomCoord(byte room) {
        WorldPartition.assertOwner();
        return DimensionalRiftManager.getInstance().getRoom(type, room).getTeleportCoorinates();
    }

    public byte getMaxJumps() {
        WorldPartition.assertOwner();
        return (byte) GameSettings.RIFT.get().jumps();
    }
}
