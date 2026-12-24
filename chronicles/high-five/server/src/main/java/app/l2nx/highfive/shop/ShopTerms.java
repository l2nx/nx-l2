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
package app.l2nx.highfive.shop;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.ClanHallManager;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;

/** Who may deal at a shop or a multisell. The pages of its NPC ask the same question, so that both agree. */
public enum ShopTerms {
    MERCHANT,
    /** The chamberlain of a castle. */
    CASTLE,
    CASTLE_BLACKSMITH,
    /** The court magician of a castle: for every member of the clan that owns it. */
    COURT_MAGICIAN,
    /** The support unit captain of a fortress: for every member of the clan that owns it. */
    SUPPORT_UNIT_CAPTAIN,
    /** The mercenary manager of a castle. The prices of his lists include all taxes. */
    MERCENARIES,
    /** The manager of a clan hall whose clan has bought the creation of items. */
    CLAN_HALL,
    /** The shop of the community board, which no NPC opens. */
    BOARD,
    /** Any list, without an NPC. */
    GAME_MASTER;

    /** The player as they are now: a castle, a clan and a rank may be lost while a window is open. */
    public boolean admit(Player player, Npc npc) {
        return switch (this) {
            case MERCHANT, BOARD -> true;
            case CASTLE -> admitsOfCastle(player, npc, ClanAccess.CASTLE_FUNCTIONS);
            case CASTLE_BLACKSMITH -> admitsOfCastle(player, npc, ClanAccess.CASTLE_MANOR);
            case COURT_MAGICIAN -> isOfTheOwners(player, npc);
            case SUPPORT_UNIT_CAPTAIN -> {
                final Clan owner = npc.getFort().getOwnerClan();
                yield (owner != null) && (player.getClan() != null) && (owner.getId() == player.getClanId());
            }
            case MERCENARIES -> admitsOfCastle(player, npc, ClanAccess.CASTLE_MERCENARIES);
            case CLAN_HALL -> (npc instanceof ClanHallManager manager) && manager.isOwner(player);
            case GAME_MASTER -> player.isGM();
        };
    }

    private static boolean admitsOfCastle(Player player, Npc npc, ClanAccess access) {
        return player.isGM() || (isOfTheOwners(player, npc) && player.hasAccess(access));
    }

    /** A player without a clan has the clan id 0, as the owner of a castle nobody holds. */
    private static boolean isOfTheOwners(Player player, Npc npc) {
        return (player.getClan() != null)
                && (player.getClanId() == npc.getCastle().getOwnerId());
    }

    boolean hasNpc() {
        return (this != BOARD) && (this != GAME_MASTER);
    }
}
