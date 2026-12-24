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
package app.l2nx.highfive.manor;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.managers.CastleManorManager;

public final class ManorPlans {
    private ManorPlans() {}

    /** Whether the player may change now what the manor of the castle does in the next period. */
    public static boolean mayChange(Player player, int castleId) {
        final Npc chamberlain = Talks.npcOf(player);
        return CastleManorManager.getInstance().isModifiablePeriod()
                && (player.getClan() != null)
                && (player.getClan().getCastleId() == castleId)
                && player.hasAccess(ClanAccess.CASTLE_MANOR)
                && (chamberlain != null)
                && chamberlain.canInteract(player);
    }
}
