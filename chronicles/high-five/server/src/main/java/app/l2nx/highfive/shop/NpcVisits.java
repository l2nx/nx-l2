/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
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
