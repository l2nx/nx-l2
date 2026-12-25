/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.party;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.AbstractPlayerGroup;
import app.l2nx.highfive.entity.groups.Party;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class Parties {
    /** The party of the player, else the player alone. */
    public List<Player> partyOf(Player player) {
        final Party party = player.getParty();
        return party == null ? List.of(player) : party.getMembers();
    }

    /** A player alone leads themselves. */
    public boolean leadsParty(Player player) {
        final Party party = player.getParty();
        return (party == null) || party.isLeader(player);
    }

    /** The largest group of the player: the command channel, else the party, else the player alone. */
    public List<Player> raidOf(Player player) {
        final AbstractPlayerGroup raid = largestGroupOf(player);
        if (raid == null) {
            return List.of(player);
        }

        final List<Player> members = new ArrayList<>();
        raid.collectMembers(members);
        return List.copyOf(members);
    }

    /** A player alone leads themselves. */
    public boolean leadsRaid(Player player) {
        final AbstractPlayerGroup raid = largestGroupOf(player);
        return (raid == null) || raid.isLeader(player);
    }

    /** Who leads the largest group of the player; a player alone leads themselves. */
    public Player leaderOfTheRaid(Player player) {
        final AbstractPlayerGroup raid = largestGroupOf(player);
        return raid == null ? player : raid.getLeader();
    }

    /** @return {@code null} for a player alone */
    private static AbstractPlayerGroup largestGroupOf(Player player) {
        final Party party = player.getParty();
        return (party != null) && party.isInCommandChannel() ? party.getCommandChannel() : party;
    }
}
