/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
