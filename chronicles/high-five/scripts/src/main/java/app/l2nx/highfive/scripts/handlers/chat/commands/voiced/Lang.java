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
package app.l2nx.highfive.scripts.handlers.chat.commands.voiced;

import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IVoicedCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.html.LanguageWindow;
import java.util.StringTokenizer;

public class Lang implements IVoicedCommandHandler {
    private static final String[] VOICED_COMMANDS = {"lang"};

    @Override
    public boolean onCommand(String command, Player activeChar, String params) {
        if (!GameSettings.LANGUAGES.get().command()) {
            return false;
        }

        if (params == null) {
            LanguageWindow.show(activeChar);
            return true;
        }

        final HtmlDialog msg = new HtmlDialog();
        final StringTokenizer st = new StringTokenizer(params);
        if (st.hasMoreTokens()) {
            final String lang = st.nextToken().trim();
            if (activeChar.getClient().languages().stream()
                    .anyMatch(offered -> offered.code().equals(lang))) {
                activeChar.setLang(lang);
                msg.setFile(activeChar, "data/html/mods/Lang/Ok.htm");
                activeChar.showHtml(msg);
                return true;
            }

            msg.setFile(activeChar, "data/html/mods/Lang/Error.htm");
            activeChar.showHtml(msg);
            return true;
        }

        return false;
    }

    @Override
    public String[] getCommandList() {
        return VOICED_COMMANDS;
    }
}
