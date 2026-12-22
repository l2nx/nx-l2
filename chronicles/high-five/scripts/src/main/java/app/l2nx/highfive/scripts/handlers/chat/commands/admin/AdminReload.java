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

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.config.ConfigLoader;
import app.l2nx.highfive.config.ServerConfig;
import app.l2nx.highfive.data.GmListTable;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.MultisellData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.NpcNameLocalisationData;
import app.l2nx.highfive.data.xml.SendMessageLocalisationData;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.scripting.ScriptEngine;
import java.io.File;
import java.util.Arrays;
import java.util.List;
import java.util.StringTokenizer;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

/**
 * @author NosBit, Mobius
 */
@Slf4j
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

            final String type = st.nextToken();
            switch (type.toLowerCase()) {
                case "access": {
                    AdminData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Access.");
                    break;
                }
                case "buylist": {
                    BuyListData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Buylists.");
                    break;
                }
                case "config": {
                    ConfigLoader.reload();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Configs.");
                    break;
                }
                case "effect": {
                    try {
                        ScriptEngine.getInstance().executeScript(ScriptEngine.EFFECT_MASTER_HANDLER);
                        GmListTable.getInstance()
                                .broadcastMessageToGMs(activeChar.getName() + ": Reloaded effect master handler.");
                    } catch (Exception e) {
                        log.warn("Failed executing effect master handler!", e);
                        activeChar.sendSysMessage("Error reloading effect master handler!");
                    }
                    break;
                }
                case "handler": {
                    try {
                        ScriptEngine.getInstance().executeScript(ScriptEngine.MASTER_HANDLER);
                        GmListTable.getInstance()
                                .broadcastMessageToGMs(activeChar.getName() + ": Reloaded master handler.");
                    } catch (Exception e) {
                        log.warn("Failed executing master handler!", e);
                        activeChar.sendSysMessage("Error reloading master handler!");
                    }
                    break;
                }
                case "htm":
                case "html": {
                    if (st.hasMoreElements()) {
                        final String path = st.nextToken();
                        final File file = new File(ServerConfig.DATAPACK_ROOT, "data/html/" + path);
                        if (file.exists()) {
                            HtmCache.getInstance().reload(file);
                            GmListTable.getInstance()
                                    .broadcastMessageToGMs(
                                            activeChar.getName() + ": Reloaded Htm File:" + file.getName() + ".");
                        } else {
                            activeChar.sendSysMessage("File or Directory does not exist.");
                        }
                    } else {
                        HtmCache.getInstance().reload();
                        activeChar.sendSysMessage(
                                "Cache[HTML]: " + HtmCache.getInstance().getMemoryUsage() + " megabytes on "
                                        + HtmCache.getInstance().getLoadedFiles() + " files loaded");
                        GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Htms.");
                    }
                    break;
                }
                case "item": {
                    ItemData.getInstance().reload();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Items.");
                    break;
                }
                case "localisations": {
                    SystemMessageId.loadLocalisations();
                    NpcStringId.loadLocalisations();
                    SendMessageLocalisationData.getInstance().load();
                    NpcNameLocalisationData.getInstance().load();
                    GmListTable.getInstance()
                            .broadcastMessageToGMs(activeChar.getName() + ": Reloaded Localisation data.");
                    break;
                }
                case "multisell": {
                    MultisellData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Multisells.");
                    break;
                }
                case "npc": {
                    NpcData.getInstance().load();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Npcs.");
                    break;
                }
                case "quest": {
                    if (st.hasMoreElements()) {
                        final String value = st.nextToken();
                        if (!StringUtils.isNumeric(value)) {
                            ScriptManager.getInstance().reload(value);
                            GmListTable.getInstance()
                                    .broadcastMessageToGMs(
                                            activeChar.getName() + ": Reloaded Quest Name:" + value + ".");
                        } else {
                            final int questId = Integer.parseInt(value);
                            ScriptManager.getInstance().reload(questId);
                            GmListTable.getInstance()
                                    .broadcastMessageToGMs(
                                            activeChar.getName() + ": Reloaded Quest ID:" + questId + ".");
                        }
                    } else {
                        ScriptManager.getInstance().reloadAllScripts();
                        activeChar.sendSysMessage("All scripts have been reloaded.");
                        GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Quests.");
                    }
                    break;
                }
                case "skill": {
                    SkillData.getInstance().reload();
                    GmListTable.getInstance().broadcastMessageToGMs(activeChar.getName() + ": Reloaded Skills.");
                    break;
                }
                default: {
                    activeChar.sendMessage(RELOAD_USAGE);
                    return true;
                }
            }

            activeChar.sendSysMessage(
                    "WARNING: There are several known issues regarding this feature. Reloading server data during"
                            + " runtime is STRONGLY NOT RECOMMENDED for live servers, just for developing environments.");
        }

        return true;
    }

    // @formatter:off
    private static final List<String[]> RELOAD_COMMANDS = Arrays.asList(
            new String[] {"Access", "admin_reload access"},
            new String[] {"BuyList", "admin_reload buylist"},
            new String[] {"Config", "admin_reload config"},
            new String[] {"Effects", "admin_reload effect"},
            new String[] {"Handler", "admin_reload handler"},
            new String[] {"HTM (path/x.htm)", "admin_reload htm $value"},
            new String[] {"HTML (path/x.htm)", "admin_reload html $value"},
            new String[] {"Item", "admin_reload item"},
            new String[] {"Localisations", "admin_reload localisations"},
            new String[] {"Multisell", "admin_reload multisell"},
            new String[] {"NPC", "admin_reload npc $value"},
            new String[] {"Quest", "admin_reload quest $value"},
            new String[] {"Skill", "admin_reload skill"});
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
}
