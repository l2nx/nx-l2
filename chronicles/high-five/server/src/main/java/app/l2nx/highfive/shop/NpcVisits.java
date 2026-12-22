/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import app.l2nx.highfive.communityboard.BoardAccess;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;

/** What a shop and a multisell ask alike before each deal. */
final class NpcVisits {
    private NpcVisits() {}

    /** @param npc {@code null} when it left the world, or none opened the window */
    static boolean hasLeft(Player player, Npc npc, ShopTerms terms) {
        return terms.hasNpc()
                && ((npc == null)
                        || (npc.getInstanceId() != player.getInstanceId())
                        || !npc.isInsideRadius3D(player, Npc.INTERACTION_DISTANCE));
    }

    /** Whether a shop no NPC opened serves the player now; one who may not is told why. */
    static boolean admitWithoutNpc(Player player, ShopTerms terms) {
        return (terms != ShopTerms.BOARD) || BoardAccess.admitsDeal(player);
    }
}
