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
package app.l2nx.highfive.entity.groups;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.chat.ChatService;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.ScratchBuffers;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import app.l2nx.highfive.partition.WorldPartition;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.util.List;
import java.util.function.Function;

/**
 * @author Battlecruiser
 */
@SingleWriter
public abstract class AbstractPlayerGroup {
    /** @return a read-only snapshot of the members, the leader first */
    public final List<Player> getMembers() {
        WorldPartition.assertOwner();
        final ObjectArrayList<Player> members = new ObjectArrayList<>(getMemberCount());
        collectMembers(members);
        return ObjectLists.unmodifiable(members);
    }

    /**
     * Adds the members to the target in the order the client shows them, the leader first. A caller that walks the
     * members passes a {@link ScratchBuffers} lease, which spares the copy {@link #getMembers()} allocates.
     */
    public abstract void collectMembers(List<? super Player> target);

    /** @return the leader, {@code null} for a group with no members */
    public abstract Player getLeader();

    public abstract void setLeader(Player leader);

    public final int getLeaderObjectId() {
        WorldPartition.assertOwner();
        final Player leader = getLeader();
        if (leader == null) {
            return 0;
        }

        return leader.getObjectId();
    }

    public final boolean isLeader(Player player) {
        WorldPartition.assertOwner();
        if (player == null) {
            return false;
        }

        final Player leader = getLeader();
        if (leader == null) {
            return false;
        }

        return leader.getObjectId() == player.getObjectId();
    }

    public abstract int getMemberCount();

    public abstract int getLevel();

    public final void broadcastPacket(ServerPacket packet) {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            collectMembers(members);
            for (Player member : members) {
                if (member != null) {
                    member.sendPacket(packet);
                }
            }
        }
    }

    public final void broadcastMessage(SystemMessageId message) {
        WorldPartition.assertOwner();
        broadcastPacket(new SystemMessage(message));
    }

    public final void broadcastString(String text) {
        WorldPartition.assertOwner();
        broadcastPacket(new SystemMessage(text));
    }

    public final void broadcastChat(ChatMessage message, Player sender) {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty();
                ScratchBuffers.Snapshot<Player> receivers = ScratchBuffers.empty()) {
            collectMembers(members);
            for (Player member : members) {
                if ((member != null) && !BlockList.isBlocked(member, sender)) {
                    receivers.add(member);
                }
            }

            ChatService.getInstance().deliverAll(receivers, message);
        }
    }

    public abstract boolean containsPlayer(Player player);

    public final Player getRandomPlayer() {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            collectMembers(members);
            return members.get(ClockBridge.random().nextInt(members.size()));
        }
    }

    /** The procedure returns {@code false} to stop the walk; the result is {@code false} when it did. */
    public final boolean forEachMember(Function<Player, Boolean> procedure) {
        WorldPartition.assertOwner();
        try (ScratchBuffers.Snapshot<Player> members = ScratchBuffers.empty()) {
            collectMembers(members);
            for (Player member : members) {
                if (!procedure.apply(member)) {
                    return false;
                }
            }
        }

        return true;
    }
}
