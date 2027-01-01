/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.matching;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.ComponentKey;
import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.matching.view.RoomClosed;
import app.l2nx.highfive.matching.view.RoomMemberChanged.Change;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.party.PartyChanged;
import app.l2nx.highfive.party.PartyJoined;
import app.l2nx.highfive.party.PartyLeaderChanged;
import app.l2nx.highfive.party.PartyLeft;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.trade.OfflineTradeStarted;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import java.util.List;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/** Every party matching room. A player is in one at most, and a room goes with its last member. */
@Component
@SingleWriter
@RequiredArgsConstructor
public class MatchingRooms implements PlayerLifecycle {
    private static final ComponentKey<RoomMembership> MEMBERSHIP = ComponentKey.of(RoomMembership.class);
    private static final int PAGE = 16;

    private final PartySeekers seekers;
    // In the order they were opened, as the window lists them.
    private final Int2ObjectLinkedOpenHashMap<MatchingRoom> rooms = new Int2ObjectLinkedOpenHashMap<>();
    private int lastId;

    public static boolean isInRoom(Player player) {
        WorldPartition.assertOwner();
        return MEMBERSHIP.get(player) != null;
    }

    /** @return {@code null} for a player in none */
    public MatchingRoom roomOf(Player player) {
        WorldPartition.assertOwner();
        final RoomMembership membership = MEMBERSHIP.get(player);
        return membership == null ? null : rooms.get(membership.room());
    }

    /** @return {@code null} when the player owns none */
    public MatchingRoom ownedBy(Player player) {
        WorldPartition.assertOwner();
        final MatchingRoom room = roomOf(player);
        return (room != null) && (room.owner() == player) ? room : null;
    }

    /** @return {@code null} when it is gone */
    public MatchingRoom find(int id) {
        WorldPartition.assertOwner();
        return rooms.get(id);
    }

    public Page<MatchingRoom> page(int number, Predicate<MatchingRoom> wanted) {
        WorldPartition.assertOwner();
        return Page.of(rooms.values().stream().filter(wanted), number, PAGE);
    }

    /** @return the oldest that the player may enter, {@code null} for none */
    public MatchingRoom firstFor(Player player, Predicate<MatchingRoom> wanted) {
        WorldPartition.assertOwner();
        return rooms.values().stream()
                .filter(wanted)
                .filter(room -> refusal(player, room) == null)
                .findFirst()
                .orElse(null);
    }

    /** @return {@code null} when the player may enter */
    RoomRefusal refusal(Player player, MatchingRoom room) {
        if (roomOf(player) != null) {
            return RoomRefusal.IN_A_ROOM;
        }
        if (!room.settings().fits(player.getLevel())) {
            return RoomRefusal.LEVEL;
        }
        return room.isFull() ? RoomRefusal.FULL : null;
    }

    /** The party of the owner comes along, as far as there is place and whatever its levels are. */
    public void open(Player owner, RoomSettings settings) {
        WorldPartition.assertOwner();
        final MatchingRoom room = new MatchingRoom(++lastId, settings, owner);
        rooms.put(room.id(), room);
        join(owner, room);
        final Party party = owner.getParty();
        for (Player member : party == null ? List.<Player>of() : party.getMembers()) {
            if ((roomOf(member) == null) && !room.isFull()) {
                room.add(member);
                join(member, room);
            }
        }
        RoomWindows.show(room, owner);
        owner.tell(MessageKey.YOU_HAVE_CREATED_A_PARTY_ROOM);
    }

    public void change(MatchingRoom room, RoomSettings settings) {
        WorldPartition.assertOwner();
        room.change(settings);
        Replication.tell(room.members(), RoomWindows.room(room));
        Replication.tell(room.members(), MessageShown.of(MessageKey.THE_PARTY_ROOM_S_INFORMATION_HAS_BEEN_REVISED));
    }

    /**
     * The player enters by its own choice, from the list or by an invitation, or is told why not.
     *
     * @param room {@code null} when it is gone, or none suits
     */
    public void enter(Player player, @Nullable MatchingRoom room) {
        WorldPartition.assertOwner();
        final RoomRefusal refusal = room == null ? RoomRefusal.IN_A_ROOM : refusal(player, room);
        if (refusal != null) {
            player.tell(
                    switch (refusal) {
                        case IN_A_ROOM -> MessageKey.YOU_ARE_NOT_ALLOWED_TO_ENTER_THE_PARTY_ROOM;
                        case LEVEL -> MessageKey.YOU_DO_NOT_MEET_THE_REQUIREMENTS_TO_ENTER_THAT_PARTY_ROOM;
                        case FULL -> MessageKey.THE_PARTY_ROOM_IS_FULL_NO_MORE_CHARACTERS_CAN_BE_INVITED_IN;
                    });
            return;
        }
        final List<Player> others = room.members();
        room.add(player);
        join(player, room);
        RoomWindows.show(room, player);
        Replication.tell(others, RoomWindows.change(Change.JOINED, room, player));
        Replication.tell(
                others,
                MessageShown.builder(MessageKey.C1_HAS_ENTERED_THE_PARTY_ROOM)
                        .text(player.getName())
                        .build());
    }

    /** The window of the player closes; what it is told besides is up to the caller. Nothing for a player in no room. */
    public void leave(Player player) {
        WorldPartition.assertOwner();
        final MatchingRoom room = roomOf(player);
        if (room == null) {
            return;
        }
        takeOut(player, room);
        player.tell(RoomClosed.INSTANCE);
        player.broadcastUserInfo();
    }

    public void dissolve(MatchingRoom room) {
        WorldPartition.assertOwner();
        final List<Player> members = room.members();
        rooms.remove(room.id());
        members.forEach(MEMBERSHIP::detach);
        Replication.tell(members, RoomClosed.INSTANCE);
        Replication.tell(members, MessageShown.of(MessageKey.THE_PARTY_ROOM_HAS_BEEN_DISBANDED));
        members.forEach(Player::broadcastUserInfo);
    }

    private void join(Player player, MatchingRoom room) {
        MEMBERSHIP.attach(player, new RoomMembership(room.id()));
        seekers.remove(player);
        player.broadcastUserInfo();
    }

    private void takeOut(Player player, MatchingRoom room) {
        if (room.members().size() == 1) {
            rooms.remove(room.id());
            MEMBERSHIP.detach(player);
            return;
        }
        if (room.owner() == player) {
            handOver(room, room.members().get(1));
        }
        final var left = RoomWindows.change(Change.LEFT, room, player);
        room.remove(player);
        MEMBERSHIP.detach(player);
        Replication.tell(room.members(), left);
        Replication.tell(
                room.members(),
                MessageShown.builder(MessageKey.C1_HAS_LEFT_THE_PARTY_ROOM)
                        .text(player.getName())
                        .build());
    }

    private static void handOver(MatchingRoom room, Player next) {
        room.handOver(next);
        room.members().forEach(member -> tellStanding(room, member));
        Replication.tell(room.members(), MessageShown.of(MessageKey.THE_LEADER_OF_THE_PARTY_ROOM_HAS_CHANGED));
    }

    private static void tellStanding(MatchingRoom room, Player member) {
        Replication.tell(room.members(), RoomWindows.change(Change.CHANGED, room, member));
        // The buttons of the window follow the list alone.
        member.tell(RoomWindows.members(room, member));
    }

    /**
     * Of whom the standing has changed, now that the player has come into the party or gone out of it. An owner stays the owner:
     * it is the others of the party who are seen in another way.
     */
    private static void tellStandings(MatchingRoom room, Player player, Party party) {
        if (room.owner() != player) {
            tellStanding(room, player);
            return;
        }
        room.members().stream()
                .filter(member -> (member != player) && (member.getParty() == party))
                .forEach(member -> tellStanding(room, member));
    }

    /** Who joins the party of somebody in a room comes into the room too, as long as it has a place. */
    @EventListener
    void on(PartyJoined joined) {
        final Player player = joined.player();
        final MatchingRoom own = roomOf(player);
        if (own != null) {
            tellStandings(own, player, player.getParty());
            return;
        }
        final MatchingRoom room = roomOf(joined.inviter());
        if ((room != null) && !room.isFull()) {
            room.add(player);
            join(player, room);
            Replication.tell(room.members(), RoomWindows.change(Change.CHANGED, room, player));
        }
    }

    @EventListener
    void on(PartyChanged changed) {
        final Player player = changed.player();
        final MatchingRoom room = roomOf(player);
        // Also published when somebody joins or another leads the party, which have events of their own.
        if ((room != null) && (player.getParty() != changed.party())) {
            tellStandings(room, player, changed.party());
        }
    }

    @EventListener
    void on(PartyLeft left) {
        leave(left.player());
    }

    /** Who leads the party does not become the owner of a room of somebody else. */
    @EventListener
    void on(PartyLeaderChanged changed) {
        final MatchingRoom room = ownedBy(changed.former());
        if ((room != null) && (roomOf(changed.leader()) == room)) {
            handOver(room, changed.leader());
        }
    }

    @EventListener
    void on(OfflineTradeStarted started) {
        leave(started.player());
    }

    @Override
    public void leaving(Player player) {
        WorldPartition.assertOwner();
        final MatchingRoom room = roomOf(player);
        if (room != null) {
            takeOut(player, room);
        }
    }

    private record RoomMembership(int room) {}
}
