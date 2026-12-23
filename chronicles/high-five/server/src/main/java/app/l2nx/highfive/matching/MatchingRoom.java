/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;

/** Players who look for a party. Never empty, and only {@link MatchingRooms} changes it. */
@SingleWriter
public final class MatchingRoom {
    private final int id;
    private RoomSettings settings;
    // The owner first, then in the order they came, as the window lists them.
    private final ObjectArrayList<Player> members = new ObjectArrayList<>();

    MatchingRoom(int id, RoomSettings settings, Player owner) {
        this.id = id;
        this.settings = settings;
        members.add(owner);
    }

    public int id() {
        WorldPartition.assertOwner();
        return id;
    }

    public RoomSettings settings() {
        WorldPartition.assertOwner();
        return settings;
    }

    public Player owner() {
        WorldPartition.assertOwner();
        return members.getFirst();
    }

    /** @return a copy: a member may leave while the caller walks over them */
    public List<Player> members() {
        WorldPartition.assertOwner();
        return List.copyOf(members);
    }

    public boolean isFull() {
        WorldPartition.assertOwner();
        return members.size() >= settings.maxMembers();
    }

    /** Where its owner is. */
    public int region() {
        WorldPartition.assertOwner();
        return MapRegionData.getInstance().getBBs(owner());
    }

    void change(RoomSettings next) {
        WorldPartition.assertOwner();
        settings = next;
    }

    void add(Player player) {
        WorldPartition.assertOwner();
        members.add(player);
    }

    void remove(Player player) {
        WorldPartition.assertOwner();
        members.remove(player);
    }

    /** The former owner becomes the last member. */
    void handOver(Player next) {
        WorldPartition.assertOwner();
        final Player former = members.getFirst();
        members.remove(next);
        members.set(0, next);
        members.add(former);
    }
}
