/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.clan.ClanPrivileges;
import java.util.List;

/**
 * What a player is in their clan. The values live in the {@link ClanMember}, which stays in the clan while the player is
 * offline.
 */
public final class ClanMemberships {
    private ClanMemberships() {}

    /** @return {@code null} for a player who is in no clan */
    public static ClanMember memberOf(Player player) {
        final Clan clan = player.getClan();
        return clan == null ? null : clan.getClanMember(player.getObjectId());
    }

    /** @return everybody of the player's clan who is in the game, the player too; without a clan the player alone */
    public static List<Player> inTheGameWith(Player player) {
        final Clan clan = player.getClan();
        return clan == null ? List.of(player) : clan.getOnlineMembers(0);
    }

    /** @return the subunit of the clan, 0 for its main unit and without a clan */
    public static int subunitOf(Player player) {
        final ClanMember member = memberOf(player);
        return member == null ? 0 : member.getPledgeType();
    }

    /** @return the rank, from 1 for the leader to 9 for the academy, 0 without a clan */
    public static int rankOf(Player player) {
        final ClanMember member = memberOf(player);
        return member == null ? 0 : member.getPowerGrade();
    }

    /** @return their rank without what leading the clan makes of it, as it is stored; 0 without a clan */
    public static int ownRankOf(Player player) {
        final ClanMember member = memberOf(player);
        return member == null ? 0 : member.getOwnPowerGrade();
    }

    /** The rights the player's rank has; the leader has all, a player without a clan none. */
    public static ClanPrivileges privilegesOf(Player player) {
        final ClanMember member = memberOf(player);
        return member == null ? ClanPrivileges.NONE : member.getPrivileges();
    }

    /** @return the object id of the member of the academy this player looks after, 0 for none */
    public static int apprenticeIdOf(Player player) {
        final ClanMember member = memberOf(player);
        return member == null ? 0 : member.getApprentice();
    }

    /** @return the object id of the member who looks after this player in the academy, 0 for none */
    public static int sponsorIdOf(Player player) {
        final ClanMember member = memberOf(player);
        return member == null ? 0 : member.getSponsor();
    }
}
