/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.matching.view.ChannelRoomStanding;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.Reference2ObjectLinkedOpenHashMap;
import java.util.List;

/** Only {@link ChannelRooms} changes it. */
@SingleWriter
public final class ChannelRoom {
    private final int id;
    private final CommandChannel channel;
    private RoomSettings settings;
    // In the order they came, as the window lists them.
    private final Reference2ObjectLinkedOpenHashMap<Player, ChannelRoomStanding> members =
            new Reference2ObjectLinkedOpenHashMap<>();

    ChannelRoom(int id, RoomSettings settings, CommandChannel channel) {
        this.id = id;
        this.settings = settings;
        this.channel = channel;
    }

    public int id() {
        WorldPartition.assertOwner();
        return id;
    }

    public CommandChannel channel() {
        WorldPartition.assertOwner();
        return channel;
    }

    public RoomSettings settings() {
        WorldPartition.assertOwner();
        return settings;
    }

    /** @return a copy: a member may leave while the caller walks over them */
    public List<Player> members() {
        WorldPartition.assertOwner();
        return List.copyOf(members.keySet());
    }

    /** What the member was when the others were last told; {@code null} for one who is not in the room. */
    public ChannelRoomStanding standingOf(Player player) {
        WorldPartition.assertOwner();
        return members.get(player);
    }

    public boolean isFull() {
        WorldPartition.assertOwner();
        return members.size() >= settings.maxMembers();
    }

    /** Where the leader of the channel is. */
    public int region() {
        WorldPartition.assertOwner();
        return MapRegionData.getInstance().getBBs(channel.getLeader());
    }

    void change(RoomSettings next) {
        WorldPartition.assertOwner();
        settings = next;
    }

    void put(Player player, ChannelRoomStanding standing) {
        WorldPartition.assertOwner();
        members.put(player, standing);
    }

    void remove(Player player) {
        WorldPartition.assertOwner();
        members.remove(player);
    }
}
