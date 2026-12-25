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

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.duel.Duels;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.playerevent.EventPlayers;
import app.l2nx.highfive.pvp.Karma;
import app.l2nx.highfive.pvp.PvpFlag;
import app.l2nx.highfive.trade.PrivateStores;

/** When a player may use the community board, by the settings of the server. */
public final class BoardAccess {
    /** The buy list of the board. No NPC offers it, so no distance protects it. */
    public static final int SHOP_LIST = 423;

    private BoardAccess() {}

    /** Asked at each deal with a shop of the board, since its window stays open; a player who may not is told why. */
    public static boolean admitsDeal(Player player) {
        if (player.isGM()) {
            return true;
        }

        if (!GameSettings.COMMUNITY_BOARD.get().custom().enabled()
                || !GameSettings.COMMUNITY_BOARD.get().custom().shops()) {
            return false;
        }

        final TextKey refusal = refusal(player, true);
        if (refusal != null) {
            player.tell(refusal);
        }
        return refusal == null;
    }

    /**
     * @param service whether the board sells or does something, not only shows a page
     * @return what to tell the player who may not; {@code null} for one who may
     */
    public static TextKey refusal(Player player, boolean service) {
        if (service && GameSettings.COMMUNITY_BOARD.get().neverInCombat() && isBusy(player)) {
            return ServerText.BOARD_NOT_NOW;
        }

        if (GameSettings.COMMUNITY_BOARD.get().neverWithKarma() && (Karma.of(player) > 0)) {
            return ServerText.BOARD_NOT_WITH_KARMA;
        }

        return GameSettings.COMMUNITY_BOARD.get().inPeaceZonesOnly() && !player.isInsideZone(ZoneId.PEACE)
                ? ServerText.BOARD_ONLY_IN_PEACE_ZONE
                : null;
    }

    private static boolean isBusy(Player player) {
        return player.isCastingNow()
                || player.isCastingSimultaneouslyNow()
                || player.isInCombat()
                || Duels.isInDuel(player)
                || OlympiadMatches.isInArena(player)
                || player.isInsideZone(ZoneId.SIEGE)
                || player.isInsideZone(ZoneId.PVP)
                || (PvpFlag.of(player) > 0)
                || player.isAlikeDead()
                || EventPlayers.isOn(player)
                || PrivateStores.isOpen(player);
    }
}
