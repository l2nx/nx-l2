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
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;

/**
 * This class loads all the custom multilingual support related configurations.
 * @author Mobius
 */
@Slf4j
public class MultilingualSupportConfig {

    // File
    private static final String MULTILANGUAL_SUPPORT_CONFIG_FILE = "./config/Custom/MultilingualSupport.ini";

    public static String MULTILANG_DEFAULT = "en";
    /** By the id of a client protocol, in the order a player sees them. */
    public static Map<String, List<String>> MULTILANG_ALLOWED = Map.of();
    /** What each allowed language calls itself. Kept, for the JDK reads whole tables of names for the first one asked. */
    public static Map<String, String> MULTILANG_NAMES = Map.of();

    public static boolean MULTILANG_VOICED_ALLOW;

    public static void load() {
        final ConfigReader config = new ConfigReader(MULTILANGUAL_SUPPORT_CONFIG_FILE);
        MULTILANG_DEFAULT = config.getString("MultiLangDefault", "en").trim().toLowerCase(Locale.ROOT);
        MULTILANG_ALLOWED = Map.of(
                "p267", languages(config.getString("MultiLangAllowedP267", "ru;en;uk;es")),
                "p557", languages(config.getString("MultiLangAllowedP557", "ru;en;uk;es")));
        MULTILANG_ALLOWED.forEach((protocol, languages) -> {
            if (!languages.contains(MULTILANG_DEFAULT)) {
                log.warn(
                        "Multilingual support: {} does not allow the default language {}", protocol, MULTILANG_DEFAULT);
            }
        });
        MULTILANG_NAMES = MULTILANG_ALLOWED.values().stream()
                .flatMap(List::stream)
                .distinct()
                .collect(Collectors.toUnmodifiableMap(Function.identity(), MultilingualSupportConfig::ownName));
        MULTILANG_VOICED_ALLOW = config.getBoolean("MultiLangVoiceCommand", true);
    }

    private static String ownName(String language) {
        final Locale locale = Locale.of(language);
        return locale.getDisplayLanguage(locale);
    }

    private static List<String> languages(String list) {
        return Arrays.stream(list.split(";"))
                .map(language -> language.trim().toLowerCase(Locale.ROOT))
                .filter(language -> !language.isEmpty())
                .toList();
    }
}
