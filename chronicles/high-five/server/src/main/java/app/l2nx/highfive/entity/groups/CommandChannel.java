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
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.party.ChannelWindows;
import app.l2nx.highfive.party.PartyChanged;
import app.l2nx.highfive.party.view.ChannelClosed;
import app.l2nx.highfive.party.view.ChannelOpened;
import app.l2nx.highfive.party.view.ChannelPartyChanged;
import app.l2nx.highfive.replication.RelationUpdates;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectLists;
import java.util.List;

/**
 * @author chris_00
 */
@SingleWriter
public class CommandChannel extends AbstractPlayerGroup {
    // Joining order, which the channel info window lists; a party joins once.
    private final ObjectArrayList<Party> parties = new ObjectArrayList<>();

    private Player leader;

    private int level;

    public CommandChannel(Player leader) {
        this.leader = leader;
        final Party party = leader.getParty();
        parties.add(party);
        level = party.getLevel();
        party.setCommandChannel(this);
        party.tell(MessageShown.of(MessageKey.THE_COMMAND_CHANNEL_HAS_BEEN_FORMED));
        party.tell(ChannelOpened.INSTANCE);
        tellOf(party);
    }

    @Override
    public void collectMembers(List<? super Player> target) {
        WorldPartition.assertOwner();
        for (Party party : parties) {
            party.collectMembers(target);
        }
    }

    @Override
    public boolean containsPlayer(Player player) {
        WorldPartition.assertOwner();
        for (Party party : parties) {
            if (party.containsPlayer(player)) {
                return true;
            }
        }

        return false;
    }

    @Override
    public int getMemberCount() {
        WorldPartition.assertOwner();
        int count = 0;
        for (Party party : parties) {
            count += party.getMemberCount();
        }

        return count;
    }

    @Override
    public Player getLeader() {
        WorldPartition.assertOwner();
        return leader;
    }

    public List<Party> getParties() {
        WorldPartition.assertOwner();
        return ObjectLists.unmodifiable(new ObjectArrayList<>(parties));
    }

    /** Adds the parties to the target in joining order; a caller walking them passes a ScratchBuffers lease. */
    public void collectParties(List<? super Party> target) {
        WorldPartition.assertOwner();
        target.addAll(parties);
    }

    public int getPartyCount() {
        WorldPartition.assertOwner();
        return parties.size();
    }

    @Override
    public int getLevel() {
        WorldPartition.assertOwner();
        return level;
    }

    public void addParty(Party party) {
        WorldPartition.assertOwner();
        if ((party == null) || parties.contains(party)) {
            return;
        }

        tell(new ChannelPartyChanged(ChannelWindows.party(party), true));
        parties.add(party);

        if (party.getLevel() > level) {
            level = party.getLevel();
        }

        party.setCommandChannel(this);
        party.getMembers().forEach(RelationUpdates::changedBothWays);
        party.tell(MessageShown.of(MessageKey.YOU_HAVE_JOINED_THE_COMMAND_CHANNEL));
        party.tell(ChannelOpened.INSTANCE);
        tellOf(party);
    }

    public void removeParty(Party party) {
        WorldPartition.assertOwner();
        if (party == null) {
            return;
        }
        // Nobody of those who stay has the right to lead it.
        if (party.containsPlayer(leader)) {
            disbandChannel();
            return;
        }

        party.getMembers().forEach(RelationUpdates::changedBothWays);
        parties.remove(party);
        level = 0;
        for (Party pty : parties) {
            if (pty.getLevel() > level) {
                level = pty.getLevel();
            }
        }

        party.setCommandChannel(null);
        party.tell(ChannelClosed.INSTANCE);
        if (parties.size() < 2) {
            disbandChannel();
        } else {
            tell(new ChannelPartyChanged(ChannelWindows.party(party), false));
            // The party that has gone names the channel no more.
            tellOf(parties.getFirst());
        }
        tellOf(party);
    }

    /** Every window closes at once: parties taken out one by one would be told of each other. */
    public void disbandChannel() {
        WorldPartition.assertOwner();
        tell(MessageShown.of(MessageKey.THE_COMMAND_CHANNEL_HAS_BEEN_DISBANDED));
        tell(ChannelClosed.INSTANCE);
        // Hundreds, and each may have been something else to all of them.
        RelationUpdates.changedFor(getMembers());
        final List<Party> former = List.copyOf(parties);
        parties.forEach(party -> party.setCommandChannel(null));
        parties.clear();
        former.forEach(CommandChannel::tellOf);
    }

    private static void tellOf(Party party) {
        DomainEvents.publish(new PartyChanged(party, party.getLeader()));
    }

    @Override
    public void setLeader(Player leader) {
        WorldPartition.assertOwner();
        this.leader = leader;
        if (leader.getLevel() > level) {
            level = leader.getLevel();
        }
    }

    public boolean meetRaidWarCondition(WorldObject obj) {
        WorldPartition.assertOwner();
        if (!(obj.isCreature() && obj.asCreature().isRaid())) {
            return false;
        }

        return (getMemberCount() >= GameSettings.LOOT.get().raidRights().channelSize());
    }
}
