/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.ServerConfig;

/** Hides the words the owner of the server does not want to be read, when it is on. */
public final class WordFilter {
    private WordFilter() {}

    public static String filtered(String text) {
        if (!GeneralConfig.USE_SAY_FILTER) {
            return text;
        }
        String filtered = text;
        for (String pattern : ServerConfig.FILTER_LIST) {
            filtered = filtered.replaceAll("(?i)" + pattern, GeneralConfig.CHAT_FILTER_CHARS);
        }
        return filtered;
    }
}
