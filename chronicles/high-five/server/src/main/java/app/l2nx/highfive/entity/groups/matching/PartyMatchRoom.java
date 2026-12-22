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
package app.l2nx.highfive.entity.groups.matching;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.data.xml.MapRegionData;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExManagePartyRoomMember;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.party.PartyMatchingRooms;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.util.List;

/**
 * @author Gnacik
 */
@SingleWriter
public class PartyMatchRoom {
    private final int id;

    private String title;

    private int lootType;

    private int minLevel;

    private int maxLevel;

    private int maxMembers;

    // The owner first, then the members in joining order, as the room window lists them.
    private final ObjectArrayList<Player> partyMembers = new ObjectArrayList<>();

    public PartyMatchRoom(int id, String title, int loot, int minLevel, int maxLevel, int maxmem, Player owner) {
        this.id = id;
        this.title = title;
        lootType = loot;
        this.minLevel = minLevel;
        this.maxLevel = maxLevel;
        maxMembers = maxmem;
        partyMembers.add(owner);
    }

    public int getId() {
        WorldPartition.assertOwner();
        return id;
    }

    public String getTitle() {
        WorldPartition.assertOwner();
        return title;
    }

    public int getLootType() {
        WorldPartition.assertOwner();
        return lootType;
    }

    public int getMinLevel() {
        WorldPartition.assertOwner();
        return minLevel;
    }

    public int getMaxLevel() {
        WorldPartition.assertOwner();
        return maxLevel;
    }

    public int getMaxMembers() {
        WorldPartition.assertOwner();
        return maxMembers;
    }

    /** @return a read-only snapshot of the members, the owner first */
    public List<Player> getPartyMembers() {
        WorldPartition.assertOwner();
        return ObjectLists.unmodifiable(new ObjectArrayList<>(partyMembers));
    }

    /**
     * Applies the settings the owner sent.
     * @return {@code false}, changing nothing, when the editor is not the owner of the room
     */
    public boolean changeSettings(
            Player editor, int maxMembers, int minLevel, int maxLevel, int lootType, String title) {
        WorldPartition.assertOwner();
        if (editor != getOwner()) {
            return false;
        }

        this.maxMembers = maxMembers;
        this.minLevel = minLevel;
        this.maxLevel = maxLevel;
        this.lootType = lootType;
        this.title = title;
        return true;
    }

    /** Adds the members to the target, the owner first; a caller walking them passes a ScratchBuffers lease. */
    public void collectMembers(List<? super Player> target) {
        WorldPartition.assertOwner();
        target.addAll(partyMembers);
    }

    public boolean containsMember(Player player) {
        WorldPartition.assertOwner();
        return partyMembers.contains(player);
    }

    public void addMember(Player player) {
        WorldPartition.assertOwner();
        partyMembers.add(player);
    }

    /** As they are now, in the window of every member. */
    public void showMember(Player player) {
        WorldPartition.assertOwner();
        final ExManagePartyRoomMember packet = new ExManagePartyRoomMember(player, this, 1);
        try (ScratchBuffers.Snapshot<Player> walk = ScratchBuffers.snapshot(partyMembers)) {
            walk.forEach(member -> member.sendPacket(packet));
        }
    }

    public void deleteMember(Player player) {
        WorldPartition.assertOwner();
        if (player != partyMembers.get(0)) {
            partyMembers.remove(player);
            notifyMembersAboutExit(player);
        } else if (partyMembers.size() == 1) {
            PartyMatchRoomList.getInstance().deleteRoom(id);
        } else {
            changeLeader(partyMembers.get(1));
            deleteMember(player);
        }
    }

    public void notifyMembersAboutExit(Player player) {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<Player> walk = ScratchBuffers.snapshot(partyMembers)) {
            for (Player member : walk) {
                final MessageShownBuilder sm = MessageShown.builder(MessageKey.C1_HAS_LEFT_THE_PARTY_ROOM);
                sm.text(player.getName());
                member.tell(sm.build());
                member.sendPacket(new ExManagePartyRoomMember(player, this, 2));
            }
        }
    }

    public void changeLeader(Player newLeader) {
        WorldPartition.assertOwner();
        final Player oldLeader = partyMembers.get(0);
        if ((newLeader == oldLeader) || !partyMembers.contains(newLeader)) {
            return;
        }

        partyMembers.remove(newLeader);

        partyMembers.set(0, newLeader);

        partyMembers.add(oldLeader);

        try (ScratchBuffers.Snapshot<Player> walk = ScratchBuffers.snapshot(partyMembers)) {
            for (Player member : walk) {
                member.sendPacket(new ExManagePartyRoomMember(newLeader, this, 1));
                member.sendPacket(new ExManagePartyRoomMember(oldLeader, this, 1));
                member.tell(MessageKey.THE_LEADER_OF_THE_PARTY_ROOM_HAS_CHANGED);
            }
        }
    }

    /**
     * <ul>
     * <li>1 : Talking Island</li>
     * <li>2 : Gludio</li>
     * <li>3 : Dark Elven Ter.</li>
     * <li>4 : Elven Territory</li>
     * <li>5 : Dion</li>
     * <li>6 : Giran</li>
     * <li>7 : Neutral Zone</li>
     * <li>8 : Lyonn</li>
     * <li>9 : Schuttgart</li>
     * <li>10 : Oren</li>
     * <li>11 : Hunters Village</li>
     * <li>12 : Innadril</li>
     * <li>13 : Aden</li>
     * <li>14 : Rune</li>
     * <li>15 : Goddard</li>
     * </ul>
     */
    public int getLocation() {
        WorldPartition.assertOwner();
        return MapRegionData.getInstance().getBBs(partyMembers.get(0));
    }

    /** @return {@code true} for a room whose owner left, logged off or moved to another room */
    public boolean isAbandoned() {
        WorldPartition.assertOwner();
        if (partyMembers.isEmpty()) {
            return true;
        }

        final Player owner = partyMembers.get(0);
        return (owner == null) || !owner.isOnline() || (PartyMatchingRooms.roomOf(owner) != id);
    }

    public int getMembers() {
        WorldPartition.assertOwner();
        return partyMembers.size();
    }

    public boolean isFull() {
        WorldPartition.assertOwner();
        return partyMembers.size() >= maxMembers;
    }

    public Player getOwner() {
        WorldPartition.assertOwner();
        return partyMembers.get(0);
    }
}
