/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.ClanHallManager;
import app.l2nx.highfive.entity.clan.ClanAccess;

/** Who may buy in a shop. The pages of its NPC ask the same question, so that a page and its shop agree. */
public enum ShopTerms {
    MERCHANT,
    /** The chamberlain of a castle. */
    CASTLE,
    /** The mercenary manager of a castle. The prices of his lists include all taxes. */
    MERCENARIES,
    /** The manager of a clan hall whose clan has bought the creation of items. */
    CLAN_HALL,
    /** The shop of the community board, which no NPC opens. */
    BOARD,
    /** Any list, opened by a command. */
    GAME_MASTER;

    /** The player as they are now: a castle, a clan and a rank may be lost while a window is open. */
    public boolean admit(Player player, Npc npc) {
        return switch (this) {
            case MERCHANT, BOARD -> true;
            case CASTLE -> admitsOfCastle(player, npc, ClanAccess.CASTLE_FUNCTIONS);
            case MERCENARIES -> admitsOfCastle(player, npc, ClanAccess.CASTLE_MERCENARIES);
            case CLAN_HALL -> (npc instanceof ClanHallManager manager) && manager.isOwner(player);
            case GAME_MASTER -> player.isGM();
        };
    }

    private static boolean admitsOfCastle(Player player, Npc npc, ClanAccess access) {
        return player.isGM()
                || ((player.getClan() != null)
                        && (player.getClanId() == npc.getCastle().getOwnerId())
                        && player.hasAccess(access));
    }

    boolean hasNpc() {
        return (this != BOARD) && (this != GAME_MASTER);
    }
}
