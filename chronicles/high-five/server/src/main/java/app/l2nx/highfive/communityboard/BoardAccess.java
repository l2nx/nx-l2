/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
/*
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
package app.l2nx.highfive.communityboard;

import app.l2nx.highfive.config.custom.CommunityBoardConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;

/** When a player may use the community board, by the settings of the server. */
public final class BoardAccess {
    private BoardAccess() {}

    /**
     * @param service whether the board sells or does something, not only shows a page
     * @return what to tell the player who may not; {@code null} for one who may
     */
    public static String refusal(Player player, boolean service) {
        if (service && CommunityBoardConfig.COMMUNITYBOARD_COMBAT_DISABLED && isBusy(player)) {
            return "You can't use the Community Board right now.";
        }

        if (CommunityBoardConfig.COMMUNITYBOARD_KARMA_DISABLED && (player.getKarma() > 0)) {
            return "Players with Karma cannot use the Community Board.";
        }

        return CommunityBoardConfig.COMMUNITYBOARD_PEACE_ONLY && !player.isInsideZone(ZoneId.PEACE)
                ? "Community Board cannot be used out of peace zone."
                : null;
    }

    private static boolean isBusy(Player player) {
        return player.isCastingNow()
                || player.isCastingSimultaneouslyNow()
                || player.isInCombat()
                || player.isInDuel()
                || player.isInOlympiadMode()
                || player.isInsideZone(ZoneId.SIEGE)
                || player.isInsideZone(ZoneId.PVP)
                || (player.getPvpFlag() > 0)
                || player.isAlikeDead()
                || player.isOnEvent()
                || player.isInStoreMode();
    }
}
