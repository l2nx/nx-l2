/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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
        if (!MultilingualSupportConfig.MULTILANG_ENABLE
                || !MultilingualSupportConfig.MULTILANG_VOICED_ALLOW
                || (MultilingualSupportConfig.MULTILANG_ALLOWED.size() < 2)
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
                MultilingualSupportConfig.MULTILANG_ALLOWED.stream()
                        .map(language -> BUTTON.formatted(name(language), language))
                        .collect(Collectors.joining()));
        player.showHtml(window);
    }

    /** With the code before the name: a client may lack the letters of the name. */
    private static String name(String language) {
        final Locale locale = Locale.of(language);
        return language.toUpperCase(Locale.ROOT) + " " + locale.getDisplayLanguage(locale);
    }
}
