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
package app.l2nx.highfive.pvp;

import app.l2nx.highfive.config.custom.FactionSystemConfig;
import app.l2nx.highfive.config.custom.PvpTitleColorConfig;
import app.l2nx.highfive.entity.actor.Player;

/** A title and its colour for many fights won, when the server is set so. */
public final class PvpTitles {
    private PvpTitles() {}

    public static void follow(Player player, boolean broadcastInfo) {
        final int won = Kills.won(player);
        if (PvpTitleColorConfig.PVP_COLOR_SYSTEM_ENABLED
                && !FactionSystemConfig.FACTION_SYSTEM_ENABLED) // Faction system uses title colors.
        {
            if ((won >= PvpTitleColorConfig.PVP_AMOUNT1) && (won < PvpTitleColorConfig.PVP_AMOUNT2)) {
                player.setTitle("\u00AE " + PvpTitleColorConfig.TITLE_FOR_PVP_AMOUNT1 + " \u00AE");
                player.getAppearance().setTitleColor(PvpTitleColorConfig.NAME_COLOR_FOR_PVP_AMOUNT1);
            } else if ((won >= PvpTitleColorConfig.PVP_AMOUNT2) && (won < PvpTitleColorConfig.PVP_AMOUNT3)) {
                player.setTitle("\u00AE " + PvpTitleColorConfig.TITLE_FOR_PVP_AMOUNT2 + " \u00AE");
                player.getAppearance().setTitleColor(PvpTitleColorConfig.NAME_COLOR_FOR_PVP_AMOUNT2);
            } else if ((won >= PvpTitleColorConfig.PVP_AMOUNT3) && (won < PvpTitleColorConfig.PVP_AMOUNT4)) {
                player.setTitle("\u00AE " + PvpTitleColorConfig.TITLE_FOR_PVP_AMOUNT3 + " \u00AE");
                player.getAppearance().setTitleColor(PvpTitleColorConfig.NAME_COLOR_FOR_PVP_AMOUNT3);
            } else if ((won >= PvpTitleColorConfig.PVP_AMOUNT4) && (won < PvpTitleColorConfig.PVP_AMOUNT5)) {
                player.setTitle("\u00AE " + PvpTitleColorConfig.TITLE_FOR_PVP_AMOUNT4 + " \u00AE");
                player.getAppearance().setTitleColor(PvpTitleColorConfig.NAME_COLOR_FOR_PVP_AMOUNT4);
            } else if (won >= PvpTitleColorConfig.PVP_AMOUNT5) {
                player.setTitle("\u00AE " + PvpTitleColorConfig.TITLE_FOR_PVP_AMOUNT5 + " \u00AE");
                player.getAppearance().setTitleColor(PvpTitleColorConfig.NAME_COLOR_FOR_PVP_AMOUNT5);
            }

            if (broadcastInfo) {
                player.broadcastTitleInfo();
            }
        }
    }
}
