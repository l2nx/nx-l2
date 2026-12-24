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
package app.l2nx.highfive.html;

import app.l2nx.highfive.config.custom.MultilingualSupportConfig;
import app.l2nx.highfive.entity.actor.Player;
import java.util.Locale;
import java.util.stream.Collectors;

/** Asks a player for the language to read the server in. */
public final class LanguageWindow {
    private static final String BUTTON =
            "<button value=\"%s\" action=\"bypass -h voice .lang %s\" width=120 height=21 back=\"L2UI_ct1.button_df\""
                    + " fore=\"L2UI_ct1.button_df\"><br>";

    private LanguageWindow() {}

    /** Once, at the first entry: who closes the window without an answer keeps the default. */
    public static boolean offer(Player player) {
        if (!MultilingualSupportConfig.MULTILANG_VOICED_ALLOW
                || (player.getClient().languages().size() < 2)
                || (player.getLang() != null)) {
            return false;
        }
        player.setLang(MultilingualSupportConfig.MULTILANG_DEFAULT);
        show(player);
        return true;
    }

    public static void show(Player player) {
        final HtmlDialog window = new HtmlDialog();
        window.setFile(player, "data/html/mods/Lang/LanguageSelect.htm");
        window.replace(
                "%list%",
                player.getClient().languages().stream()
                        .map(language -> BUTTON.formatted(name(language), language))
                        .collect(Collectors.joining()));
        player.showHtml(window);
    }

    /** With the code before the name, for a client without the letters of the name. */
    private static String name(String language) {
        return language.toUpperCase(Locale.ROOT) + " " + MultilingualSupportConfig.MULTILANG_NAMES.get(language);
    }
}
