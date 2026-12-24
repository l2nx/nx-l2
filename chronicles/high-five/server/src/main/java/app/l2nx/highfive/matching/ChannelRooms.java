/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.matching;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.matching.view.ChannelRoomClosed;
import app.l2nx.highfive.matching.view.ChannelRoomStanding;
import app.l2nx.highfive.matching.view.RoomMemberChanged.Change;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.party.PartyChanged;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.trade.OfflineTradeStarted;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * The rooms in which the leaders of command channels look for more parties. The leaders of the parties in the channel are
 * in its room as long as there is one; guests come and go. A room of a party is another matter: a player may be in both.
 */
@Component
@SingleWriter
public class ChannelRooms implements PlayerLifecycle {
    /** The largest room the window of the client offers. */
    public static final int MAX_MEMBERS = 50;

    private static final ComponentKey<RoomMembership> MEMBERSHIP = ComponentKey.of(RoomMembership.class);
    private static final int PAGE = 16;

    // In the order they were opened, as the window lists them.
    private final Int2ObjectLinkedOpenHashMap<ChannelRoom> rooms = new Int2ObjectLinkedOpenHashMap<>();
    private int lastId;

    /** @return {@code null} for a player in none */
    public ChannelRoom roomOf(Player player) {
        WorldPartition.assertOwner();
        final RoomMembership membership = MEMBERSHIP.get(player);
        return membership == null ? null : rooms.get(membership.room());
    }

    /** @return the room of the channel the player leads, {@code null} for none */
    public ChannelRoom ledBy(Player player) {
        WorldPartition.assertOwner();
        final ChannelRoom room = roomOf(player);
        return (room != null) && (room.channel().getLeader() == player) ? room : null;
    }

    /** @return {@code null} when it is gone */
    public ChannelRoom find(int id) {
        WorldPartition.assertOwner();
        return rooms.get(id);
    }

    public Page<ChannelRoom> page(int number, Predicate<ChannelRoom> wanted) {
        WorldPartition.assertOwner();
        return Page.of(rooms.values().stream().filter(wanted), number, PAGE);
    }

    /** The player leads a command channel that has no room yet. */
    public boolean mayOpen(Player player) {
        WorldPartition.assertOwner();
        final Party party = player.getParty();
        final CommandChannel channel = party == null ? null : party.getCommandChannel();
        return (channel != null) && (channel.getLeader() == player) && (roomOf(channel) == null);
    }

    /** The caller has asked {@link #mayOpen}. The leaders of the parties come along, as far as there is place. */
    public void open(Player leader, RoomSettings settings) {
        WorldPartition.assertOwner();
        final ChannelRoom room =
                new ChannelRoom(++lastId, settings, leader.getParty().getCommandChannel());
        rooms.put(room.id(), room);
        join(leader, room, ChannelRoomStanding.CHANNEL_LEADER);
        leader.tell(MessageKey.THE_COMMAND_CHANNEL_MATCHING_ROOM_WAS_CREATED);
        refresh(room);
    }

    public void change(ChannelRoom room, RoomSettings settings) {
        WorldPartition.assertOwner();
        room.change(settings);
        final List<Player> members = room.members();
        Replication.tell(members, ChannelRoomWindows.room(room));
        Replication.tell(members, MessageShown.of(MessageKey.THE_COMMAND_CHANNEL_MATCHING_ROOM_INFORMATION_WAS_EDITED));
        refresh(room);
    }

    /**
     * Who is in the room already sees its window again: a leader of a party in the channel can only close it.
     *
     * @param room {@code null} when it is gone
     */
    public void enter(Player player, @Nullable ChannelRoom room) {
        WorldPartition.assertOwner();
        if (room == null) {
            player.tell(MessageKey.THIS_COMMAND_CHANNEL_MATCHING_ROOM_IS_ALREADY_CANCELLED);
            return;
        }
        final ChannelRoom current = roomOf(player);
        if (current == room) {
            ChannelRoomWindows.show(room, player);
            return;
        }
        final ChannelRoomStanding standing = standing(room.channel(), player);
        if ((current != null) || (standing == null) || !room.settings().fits(player.getLevel()) || room.isFull()) {
            player.tell(
                    MessageKey
                            .YOU_CANNOT_ENTER_THE_COMMAND_CHANNEL_MATCHING_ROOM_BECAUSE_YOU_DO_NOT_MEET_THE_REQUIREMENTS);
            return;
        }
        join(player, room, standing);
    }

    /** The window of the guest closes; what it is told besides is up to the caller. */
    public void leave(Player guest, ChannelRoom room) {
        WorldPartition.assertOwner();
        takeOut(guest, room);
        guest.tell(ChannelRoomClosed.INSTANCE);
        refresh(room);
    }

    public void dissolve(ChannelRoom room) {
        WorldPartition.assertOwner();
        final List<Player> members = room.members();
        rooms.remove(room.id());
        members.forEach(MEMBERSHIP::detach);
        Replication.tell(members, ChannelRoomClosed.INSTANCE);
        Replication.tell(members, MessageShown.of(MessageKey.THE_COMMAND_CHANNEL_MATCHING_ROOM_WAS_CANCELLED));
    }

    @EventListener
    void on(PartyChanged changed) {
        // By the channel, not by its members: none of its leaders may be in the room.
        List.copyOf(rooms.values()).stream()
                .filter(room -> room.channel().getPartyCount() == 0)
                .forEach(this::dissolve);
        final CommandChannel channel = changed.party().getCommandChannel();
        Stream.of(
                        roomOf(changed.player()),
                        changed.party().getLeader() == null
                                ? null
                                : roomOf(changed.party().getLeader()),
                        channel == null ? null : roomOf(channel))
                .filter(Objects::nonNull)
                .distinct()
                .forEach(this::refresh);
    }

    @EventListener
    void on(OfflineTradeStarted started) {
        leaving(started.player());
    }

    @Override
    public void leaving(Player player) {
        WorldPartition.assertOwner();
        final ChannelRoom room = roomOf(player);
        if (room == null) {
            return;
        }
        final boolean guest = room.standingOf(player).isGuest();
        takeOut(player, room);
        // A leader has not left its party yet and would come in again; the party tells of the next one.
        if (guest) {
            refresh(room);
        }
    }

    /** Brings the room in line with the parties and the channel of its members. */
    private void refresh(ChannelRoom room) {
        final CommandChannel channel = room.channel();
        for (Player member : room.members()) {
            final ChannelRoomStanding standing = standing(channel, member);
            if (standing == null) {
                takeOut(member, room);
                member.tell(ChannelRoomClosed.INSTANCE);
                member.tell(MessageKey.YOU_EXITED_FROM_THE_COMMAND_CHANNEL_MATCHING_ROOM);
            } else if (standing != room.standingOf(member)) {
                room.put(member, standing);
                Replication.tell(room.members(), ChannelRoomWindows.change(Change.CHANGED, room, member));
                // The buttons of the window follow the list alone.
                member.tell(ChannelRoomWindows.members(room, member));
            }
        }
        for (Party party : channel.getParties()) {
            final Player leader = party.getLeader();
            // Without the leader of the channel nobody could change the room or dissolve it.
            if ((roomOf(leader) == null) && (!room.isFull() || (leader == channel.getLeader()))) {
                join(leader, room, standing(channel, leader));
            }
        }
    }

    private static void join(Player player, ChannelRoom room, ChannelRoomStanding standing) {
        final List<Player> others = room.members();
        room.put(player, standing);
        MEMBERSHIP.attach(player, new RoomMembership(room.id()));
        ChannelRoomWindows.show(room, player);
        Replication.tell(others, ChannelRoomWindows.change(Change.JOINED, room, player));
        Replication.tell(
                others,
                MessageShown.builder(MessageKey.C1_ENTERED_THE_COMMAND_CHANNEL_MATCHING_ROOM)
                        .text(player.getName())
                        .build());
    }

    private static void takeOut(Player player, ChannelRoom room) {
        final var left = ChannelRoomWindows.change(Change.LEFT, room, player);
        room.remove(player);
        MEMBERSHIP.detach(player);
        Replication.tell(room.members(), left);
    }

    /** @return {@code null} for one who does not belong there: led by somebody else, or of another channel */
    private static ChannelRoomStanding standing(CommandChannel channel, Player player) {
        if (channel.getLeader() == player) {
            return ChannelRoomStanding.CHANNEL_LEADER;
        }
        final Party party = player.getParty();
        if (party == null) {
            return ChannelRoomStanding.GUEST;
        }
        if (!party.isLeader(player)) {
            return null;
        }
        if (party.getCommandChannel() == null) {
            return ChannelRoomStanding.GUEST_WITH_PARTY;
        }
        return party.getCommandChannel() == channel ? ChannelRoomStanding.PARTY_LEADER : null;
    }

    private ChannelRoom roomOf(CommandChannel channel) {
        for (ChannelRoom room : rooms.values()) {
            if (room.channel() == channel) {
                return room;
            }
        }
        return null;
    }

    private record RoomMembership(int room) {}
}
