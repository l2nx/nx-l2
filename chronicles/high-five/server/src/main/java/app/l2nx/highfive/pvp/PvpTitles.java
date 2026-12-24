/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
