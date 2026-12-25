/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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
package app.l2nx.highfive.world.combat;

import app.l2nx.highfive.clan.ClanMemberships;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.mechanics.siege.Siegable;
import app.l2nx.highfive.minigame.BlockChecker;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.siege.SiegeSides;

/**
 * What a player is to one viewer, packed: it is asked for every viewer, and mostly to find that nothing has changed.
 *
 * @param bits the flags of {@link Relation} by their ordinal, above them the place in the common party plus one
 */
public record Relations(int bits) {
    private static final int PARTY_PLACE_SHIFT = 16;

    public static Relations of(Player player, Player viewer) {
        WorldPartition.assertOwner();
        return new Relations(clan(player, viewer)
                | party(player, viewer)
                | siege(player, viewer)
                | war(player, viewer)
                | arena(player));
    }

    public boolean has(Relation relation) {
        return (bits & bit(relation)) != 0;
    }

    /** From 0, the leader; {@code null} when the two have no party in common. */
    public Integer partyPlace() {
        final int place = bits >>> PARTY_PLACE_SHIFT;
        return place == 0 ? null : place - 1;
    }

    private static int bit(Relation relation) {
        return 1 << relation.ordinal();
    }

    private static int clan(Player player, Player viewer) {
        final Clan clan = player.getClan();
        if (clan == null) {
            return 0;
        }
        return bit(Relation.CLAN_MEMBER)
                | (clan == viewer.getClan() ? bit(Relation.SAME_CLAN) : 0)
                | (player.getAllyId() != 0 ? bit(Relation.ALLIANCE_MEMBER) : 0)
                | (player.isClanLeader() ? bit(Relation.CLAN_LEADER) : 0);
    }

    private static int party(Player player, Player viewer) {
        final Party party = player.getParty();
        if (party == null || party != viewer.getParty()) {
            return 0;
        }
        for (int i = 0; i < party.getMemberCount(); i++) {
            if (party.getMember(i) == player) {
                return (i + 1) << PARTY_PLACE_SHIFT;
            }
        }
        return 0;
    }

    private static int siege(Player player, Player viewer) {
        final Siegable siege = SiegeSides.shownSiege(player);
        if (siege == null) {
            return SiegeSides.shown(player) == null ? 0 : bit(Relation.TERRITORY_WAR);
        }
        return bit(Relation.IN_SIEGE)
                | bit(SiegeSides.areAllies(siege, player, viewer) ? Relation.SIEGE_ALLY : Relation.SIEGE_ENEMY)
                | (siege.checkIsAttacker(player.getClan()) ? bit(Relation.SIEGE_ATTACKER) : 0);
    }

    private static int war(Player player, Player viewer) {
        final Clan clan = player.getClan();
        final Clan other = viewer.getClan();
        if (clan == null
                || other == null
                || !other.isAtWarWith(clan.getId())
                || ClanMemberships.subunitOf(viewer) == Clan.SUBUNIT_ACADEMY
                || ClanMemberships.subunitOf(player) == Clan.SUBUNIT_ACADEMY) {
            return 0;
        }
        return bit(clan.isAtWarWith(other.getId()) ? Relation.MUTUAL_WAR : Relation.ONE_SIDED_WAR);
    }

    /** The teams of the Block Checker are drawn as the sides of a siege. */
    private static int arena(Player player) {
        if (!BlockChecker.isPlaying(player)) {
            return 0;
        }
        final int team = HandysBlockCheckerManager.getInstance()
                .getHolder(BlockChecker.arenaOf(player))
                .getPlayerTeam(player);
        return bit(Relation.IN_SIEGE)
                | bit(Relation.SIEGE_ATTACKER)
                | bit(team == 0 ? Relation.SIEGE_ENEMY : Relation.SIEGE_ALLY);
    }

    /** The PvP flag as the client is told, 0 for none. */
    public static int flagOf(Playable shown) {
        return PvpFlag.of(shown);
    }

    public static int karmaOf(Playable shown) {
        return Karma.of(shown);
    }
}
