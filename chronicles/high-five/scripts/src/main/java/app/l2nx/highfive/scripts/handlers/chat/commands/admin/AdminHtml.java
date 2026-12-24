/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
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
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.reload.Reloads;
import java.io.File;
import java.util.Locale;
import java.util.StringTokenizer;

/**
 * @author NosBit
 */
public class AdminHtml implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {"admin_html", "admin_loadhtml"};

    @Override
    public boolean onCommand(String command, Player activeChar) {
        final StringTokenizer st = new StringTokenizer(command, " ");
        final String actualCommand = st.nextToken();
        switch (actualCommand.toLowerCase(Locale.ROOT)) {
            case "admin_html": {
                if (!st.hasMoreTokens()) {
                    activeChar.sendSysMessage("Usage: //html path");
                    return false;
                }

                final String path = st.nextToken();
                showAdminHtml(activeChar, path);
                break;
            }
            case "admin_loadhtml": {
                if (!st.hasMoreTokens()) {
                    activeChar.sendSysMessage("Usage: //loadhtml path");
                    return false;
                }

                final String path = st.nextToken();
                final File file = new File(ServerConfig.DATAPACK_ROOT, path);
                Reloads.getInstance()
                        .request(
                                path,
                                HtmCache.getInstance().only(file),
                                () -> showHtml(activeChar, path),
                                activeChar::sendSysMessage);
                break;
            }
        }

        return true;
    }

    /**
     * Shows a html message to activeChar
     * @param activeChar activeChar where html is shown
     * @param path relative path from directory data/html/admin/ to html
     */
    public static void showAdminHtml(Player activeChar, String path) {
        showHtml(activeChar, "data/html/admin/" + path);
    }

    /** @param path under the datapack */
    private static void showHtml(Player activeChar, String path) {
        final String content = HtmCache.getInstance().getHtm(activeChar, path);
        final HtmlDialog html = new HtmlDialog();
        if (content != null) {
            html.setHtml(content);
        } else {
            html.setHtml("<html><body>My text is missing:<br>" + path + "</body></html>");
        }

        activeChar.showHtml(html);
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
