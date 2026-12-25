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
package app.l2nx.highfive.chat;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.ServerConfig;
import java.util.regex.Matcher;

/** Hides the words the owner of the server does not want to be read, when it is on. */
public final class WordFilter {
    private WordFilter() {}

    public static String filtered(String text) {
        final ChatSettings.WordFilter settings = GameSettings.CHAT.get().wordFilter();
        if (!settings.enabled()) {
            return text;
        }
        final String replacement = Matcher.quoteReplacement(settings.replacement());
        String filtered = text;
        for (String pattern : ServerConfig.FILTER_LIST) {
            filtered = filtered.replaceAll("(?i)" + pattern, replacement);
        }
        return filtered;
    }
}
