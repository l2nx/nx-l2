/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.rank.Ranks;

/**
 * The social class of a player, from 0 for a vagabond to 11 for the leader of a clan of level 11. The client shows it as
 * a title, clan skills and items ask for it.
 */
public final class SocialClasses {
    private static final int OF_A_NOBLE = 5;
    private static final int OF_A_HERO = 8;
    /** Of everybody in a clan of a level the table does not have, the leader included. */
    private static final int OUTSIDE_THE_TABLE = 1;

    private static final int FIRST_LEVEL = 4;
    /**
     * A row for each clan level, a column for each {@link Role} in its order. Whether the zeros of level 4 are right for the
     * retail server is not known; there are no knight orders before level 7.
     */
    private static final int[][] BY_LEVEL = {
        {0, 0, 0, 0, 0, 0, 3}, // 4
        {2, 2, 2, 2, 2, 2, 4}, // 5
        {1, 0, 2, 3, 3, 4, 5}, // 6
        {1, 2, 3, 4, 5, 6, 7}, // 7
        {1, 3, 4, 5, 6, 7, 8}, // 8
        {1, 4, 5, 6, 7, 8, 9}, // 9
        {1, 5, 6, 7, 8, 9, 10}, // 10
        {1, 6, 7, 8, 9, 10, 11}, // 11
    };

    private enum Role {
        IN_THE_ACADEMY,
        IN_A_KNIGHT_ORDER,
        IN_A_ROYAL_GUARD,
        IN_THE_MAIN_UNIT,
        LEADS_A_KNIGHT_ORDER,
        LEADS_A_ROYAL_GUARD,
        LEADS_THE_CLAN
    }

    private SocialClasses() {}

    public static int of(Player player) {
        final ClanMember member = ClanMemberships.memberOf(player);
        final int inClan = member == null ? 0 : inClan(member);
        if (Ranks.isHero(player)) {
            return Math.max(inClan, OF_A_HERO);
        }
        return Ranks.isNoble(player) ? Math.max(inClan, OF_A_NOBLE) : inClan;
    }

    private static int inClan(ClanMember member) {
        final int row = member.getClan().getLevel() - FIRST_LEVEL;
        return (row < 0) || (row >= BY_LEVEL.length)
                ? OUTSIDE_THE_TABLE
                : BY_LEVEL[row][roleOf(member).ordinal()];
    }

    private static Role roleOf(ClanMember member) {
        // The leader may have been in a subunit before and stays in it.
        if (member.getClan().getLeaderId() == member.getObjectId()) {
            return Role.LEADS_THE_CLAN;
        }
        return switch (member.getPledgeType()) {
            case Clan.SUBUNIT_ACADEMY -> Role.IN_THE_ACADEMY;
            case Clan.SUBUNIT_ROYAL1, Clan.SUBUNIT_ROYAL2 -> Role.IN_A_ROYAL_GUARD;
            case Clan.SUBUNIT_KNIGHT1, Clan.SUBUNIT_KNIGHT2, Clan.SUBUNIT_KNIGHT3, Clan.SUBUNIT_KNIGHT4 ->
                Role.IN_A_KNIGHT_ORDER;
            default -> roleInTheMainUnit(member);
        };
    }

    private static Role roleInTheMainUnit(ClanMember member) {
        return switch (member.getClan().getSubunits().getLedBy(member.getObjectId())) {
            case Clan.SUBUNIT_ROYAL1, Clan.SUBUNIT_ROYAL2 -> Role.LEADS_A_ROYAL_GUARD;
            case Clan.SUBUNIT_KNIGHT1, Clan.SUBUNIT_KNIGHT2, Clan.SUBUNIT_KNIGHT3, Clan.SUBUNIT_KNIGHT4 ->
                Role.LEADS_A_KNIGHT_ORDER;
            default -> Role.IN_THE_MAIN_UNIT;
        };
    }
}
