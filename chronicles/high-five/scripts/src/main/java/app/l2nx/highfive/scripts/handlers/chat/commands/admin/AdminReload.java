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
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import app.l2nx.highfive.admin.ValueDeed;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.ConfigLoader;
import app.l2nx.highfive.config.ConfigReload;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.data.sql.CharacterAccessTable;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.login.LoginService;
import app.l2nx.highfive.network.protocol.text.TextFiles;
import app.l2nx.highfive.reload.Reload;
import app.l2nx.highfive.reload.Reloads;
import app.l2nx.highfive.shop.BuyListData;
import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.StringTokenizer;

/**
 * @author NosBit, Mobius
 */
public class AdminReload implements IAdminCommandHandler {

    private static final String[] ADMIN_COMMANDS = {"admin_reload", "admin_reload_menu"};

    private static final String RELOAD_USAGE = "Usage: //reload <type> [parameters]";

    @Override
    public boolean onCommand(String command, Player activeChar) {
        final StringTokenizer st = new StringTokenizer(command, " ");
        final String actualCommand = st.nextToken();
        if (actualCommand.equalsIgnoreCase("admin_reload_menu")) {
            showReloadMenu(activeChar);
            return true;
        }

        // confirmDlg="true" is set for admin_reload in admincommands.xml.
        if (actualCommand.equalsIgnoreCase("admin_reload")) {
            if (!st.hasMoreTokens()) {
                showReloadMenu(activeChar);
                return true;
            }

            final String type = st.nextToken().toLowerCase(Locale.ROOT);
            ValueDeed.add("asked to read again: " + type);
            switch (type) {
                case "access" -> {
                    // The rights of those online follow in the same pass.
                    final Runnable refresh = CharacterAccessTable.getInstance()::refreshOnline;
                    reload(activeChar, "Access", AdminData.getInstance(), refresh);
                }
                case "buylist" -> reload(activeChar, "Buylists", BuyListData.getInstance());
                case "config" -> {
                    final ConfigReload config = ConfigLoader.reload();
                    reload(activeChar, "Configs", config, () -> {
                        HtmCache.getInstance().settingsChanged();
                        LoginService.getInstance().settingsChanged();
                        tellWhatNeedsAStart(activeChar, config);
                    });
                }
                case "htm", "html" -> {
                    if (st.hasMoreTokens()) {
                        final String path = st.nextToken();
                        final File file = new File(ServerConfig.DATAPACK_ROOT, "data/html/" + path);
                        reload(activeChar, "Htm " + path, HtmCache.getInstance().only(file));
                    } else {
                        reload(activeChar, "Htms", HtmCache.getInstance().all());
                    }
                }
                case "localisations" -> reload(activeChar, "Localisation data", TextFiles.getInstance());
                case "multisell" -> reload(activeChar, "Multisells", MultisellData.getInstance());
                default -> activeChar.sendMessage(RELOAD_USAGE);
            }
        }

        return true;
    }

    private static void tellWhatNeedsAStart(Player gm, ConfigReload config) {
        if (!config.getNeedsAStart().isEmpty()) {
            gm.sendSysMessage("Changed, but only a start reads it: " + String.join(", ", config.getNeedsAStart()));
        }
    }

    private static void reload(Player gm, String what, Reload<?> reload) {
        reload(gm, what, reload, () -> {});
    }

    private static void reload(Player gm, String what, Reload<?> reload, Runnable then) {
        final String name = gm.getName();
        gm.sendSysMessage(what + ": reading the files.");
        Reloads.getInstance()
                .request(
                        what,
                        reload,
                        () -> {
                            then.run();
                            GmListTable.getInstance().broadcastMessageToGMs(name + ": Reloaded " + what + ".");
                        },
                        reason -> gm.sendSysMessage(what + " not reloaded, nothing has changed. " + reason));
    }

    // @formatter:off
    private static final List<String[]> RELOAD_COMMANDS = Arrays.asList(
            new String[] {"Access", "admin_reload access"},
            new String[] {"BuyList", "admin_reload buylist"},
            new String[] {"Config", "admin_reload config"},
            new String[] {"HTM (path/x.htm)", "admin_reload htm $value"},
            new String[] {"HTML (path/x.htm)", "admin_reload html $value"},
            new String[] {"Localisations", "admin_reload localisations"},
            new String[] {"Multisell", "admin_reload multisell"});
    // @formatter:on

    private void showReloadMenu(Player activeChar) {
        final String content = HtmCache.getInstance().getHtm(activeChar, "data/html/admin/reload.htm");
        activeChar.showHtml(HtmlDialog.ofItem(1, content.replace("%buttons%", generateReloadButtons())));
    }

    private String generateReloadButtons() {
        final StringBuilder html = new StringBuilder();

        html.append("<table width=260 cellspacing=0 cellpadding=0><tr>");
        html.append("<td fixwidth=50>Value:</td>");
        html.append("<td fixwidth=150 height=25><edit var=\"value\" width=148></td>");
        html.append("</tr></table><br>");

        html.append("<table width=260>");
        for (int i = 0; i < RELOAD_COMMANDS.size(); i += 2) {
            html.append("<tr>");
            for (int j = i; j < Math.min(i + 2, RELOAD_COMMANDS.size()); j++) {
                final String[] cmd = RELOAD_COMMANDS.get(j);
                html.append("<td><button value=\"").append(cmd[0]).append("\" ");
                html.append("action=\"bypass ").append(cmd[1]).append("\" ");
                html.append("width=125 height=22 back=\"L2UI_CT1.Button_DF_Down\" fore=\"L2UI_CT1.Button_DF\"></td>");
            }
            if ((i + 1) == RELOAD_COMMANDS.size()) {
                html.append("<td></td>");
            }
            html.append("</tr>");
        }
        html.append("</table>");

        return html.toString();
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    @Override
    public Set<String> valueCommands() {
        return Set.of("admin_reload");
    }
}
