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
package app.l2nx.highfive.config.custom;

import app.l2nx.highfive.config.ConfigReader;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;

/**
 * This class loads all the custom multilingual support related configurations.
 * @author Mobius
 */
@Slf4j
public class MultilingualSupportConfig {

    // File
    private static final String MULTILANGUAL_SUPPORT_CONFIG_FILE = "./config/Custom/MultilingualSupport.ini";

    // Constants
    public static String MULTILANG_DEFAULT = "en";
    public static boolean MULTILANG_ENABLE;
    public static List<String> MULTILANG_ALLOWED = new ArrayList<>();
    public static boolean MULTILANG_VOICED_ALLOW;

    public static void load() {
        final ConfigReader config = new ConfigReader(MULTILANGUAL_SUPPORT_CONFIG_FILE);
        MULTILANG_DEFAULT = config.getString("MultiLangDefault", "en").toLowerCase();

        MULTILANG_ENABLE = config.getBoolean("MultiLangEnable", false);
        final String[] allowed =
                config.getString("MultiLangAllowed", "ru;en;uk;es").split(";");
        MULTILANG_ALLOWED = new ArrayList<>(allowed.length);
        for (String lang : allowed) {
            MULTILANG_ALLOWED.add(lang.toLowerCase());
        }

        if (!MULTILANG_ALLOWED.contains(MULTILANG_DEFAULT)) {
            log.warn(
                    "MultiLang[MultilingualSupportConfig.load()]: default language: {} is not in allowed list!",
                    MULTILANG_DEFAULT);
        }

        MULTILANG_VOICED_ALLOW = config.getBoolean("MultiLangVoiceCommand", true);
    }

    /** @return the chosen language, the default when there is no choice or the server does not have it */
    public static String languageOf(String chosen) {
        return has(chosen) ? chosen : MULTILANG_DEFAULT;
    }

    public static boolean has(String language) {
        return MULTILANG_ENABLE && (language != null) && MULTILANG_ALLOWED.contains(language);
    }
}
