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
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.CursedWeapon;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import java.util.StringTokenizer;
import org.apache.commons.lang3.StringUtils;

/**
 * This class handles following admin commands: - cw_info = displays cursed weapon status - cw_remove = removes a cursed weapon from the world, item id or name must be provided - cw_add = adds a cursed weapon into the world, item id or name must be provided. Target will be the weilder - cw_goto =
 * teleports GM to the specified cursed weapon
 * @version $Revision: 1.1.6.3 $ $Date: 2007/07/31 10:06:06 $
 */
public class AdminCursedWeapons implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {
        "admin_cw_info", "admin_cw_remove", "admin_cw_goto", "admin_cw_add", "admin_cw_info_menu"
    };

    @Override
    public boolean onCommand(String command, Player activeChar) {
        final CursedWeaponsManager cwm = CursedWeaponsManager.getInstance();
        int id = 0;

        final StringTokenizer st = new StringTokenizer(command);
        st.nextToken();

        if (command.startsWith("admin_cw_info")) {
            if (!command.contains("menu")) {
                activeChar.sendSysMessage("====== Cursed Weapons: ======");
                for (CursedWeapon cw : cwm.getCursedWeapons()) {
                    activeChar.sendSysMessage("> " + cw.getName() + " (" + cw.getItemId() + ")");
                    if (cw.isActivated()) {
                        final Player pl = cw.getPlayer();
                        activeChar.sendSysMessage("  Player holding: " + (pl == null ? "null" : pl.getName()));
                        activeChar.sendSysMessage("    Player karma: " + cw.getPlayerKarma());
                        activeChar.sendSysMessage("    Time Remaining: " + (cw.getTimeLeft() / 60000) + " min.");
                        activeChar.sendSysMessage("    Kills : " + cw.getNbKills());
                    } else if (cw.isDropped()) {
                        activeChar.sendSysMessage("  Lying on the ground.");
                        activeChar.sendSysMessage("    Time Remaining: " + (cw.getTimeLeft() / 60000) + " min.");
                        activeChar.sendSysMessage("    Kills : " + cw.getNbKills());
                    } else {
                        activeChar.sendSysMessage("  Don't exist in the world.");
                    }

                    activeChar.tell(MessageKey.EMPTY_3);
                }
            } else {
                final Collection<CursedWeapon> cws = cwm.getCursedWeapons();
                final StringBuilder replyMSG = new StringBuilder(cws.size() * 300);
                final HtmlDialog adminReply = new HtmlDialog();
                adminReply.setFile(activeChar, "data/html/admin/cwinfo.htm");
                for (CursedWeapon cw : cwm.getCursedWeapons()) {
                    final int itemId = cw.getItemId();
                    replyMSG.append("<table width=270><tr><td>Name:</td><td>");
                    replyMSG.append(cw.getName());
                    replyMSG.append("</td></tr>");

                    if (cw.isActivated()) {
                        final Player pl = cw.getPlayer();
                        replyMSG.append("<tr><td>Weilder:</td><td>");
                        replyMSG.append(pl == null ? "null" : pl.getName());
                        replyMSG.append("</td></tr>");
                        replyMSG.append("<tr><td>Karma:</td><td>");
                        replyMSG.append(cw.getPlayerKarma());
                        replyMSG.append("</td></tr>");
                        replyMSG.append("<tr><td>Kills:</td><td>");
                        replyMSG.append(cw.getPlayerPkKills());
                        replyMSG.append('/');
                        replyMSG.append(cw.getNbKills());
                        replyMSG.append("</td></tr><tr><td>Time remaining:</td><td>");
                        replyMSG.append(cw.getTimeLeft() / 60000);
                        replyMSG.append(" min.</td></tr>");
                        replyMSG.append("<tr><td><button value=\"Remove\" action=\"bypass -h admin_cw_remove ");
                        replyMSG.append(itemId);
                        replyMSG.append(
                                "\" width=73 height=21 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td>");
                        replyMSG.append("<td><button value=\"Go\" action=\"bypass -h admin_cw_goto ");
                        replyMSG.append(itemId);
                        replyMSG.append(
                                "\" width=73 height=21 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr>");
                    } else if (cw.isDropped()) {
                        replyMSG.append(
                                "<tr><td>Position:</td><td>Lying on the ground</td></tr><tr><td>Time remaining:</td><td>");
                        replyMSG.append(cw.getTimeLeft() / 60000);
                        replyMSG.append(" min.</td></tr><tr><td>Kills:</td><td>");
                        replyMSG.append(cw.getNbKills());
                        replyMSG.append(
                                "</td></tr><tr><td><button value=\"Remove\" action=\"bypass -h admin_cw_remove ");
                        replyMSG.append(itemId);
                        replyMSG.append(
                                "\" width=73 height=21 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td>");
                        replyMSG.append("<td><button value=\"Go\" action=\"bypass -h admin_cw_goto ");
                        replyMSG.append(itemId);
                        replyMSG.append(
                                "\" width=73 height=21 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr>");
                    } else {
                        replyMSG.append(
                                "<tr><td>Position:</td><td>Doesn't exist.</td></tr><tr><td><button value=\"Give to Target\" action=\"bypass -h admin_cw_add ");
                        replyMSG.append(itemId);
                        replyMSG.append(
                                "\" width=130 height=21 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td><td></td></tr>");
                    }

                    replyMSG.append("</table><br>");
                }

                adminReply.replace("%cwinfo%", replyMSG.toString());
                activeChar.showHtml(adminReply);
            }
        } else {
            CursedWeapon cw = null;
            try {
                String parameter = st.nextToken();
                if (StringUtils.isNumeric(parameter)) {
                    id = Integer.parseInt(parameter);
                } else {
                    parameter = parameter.replace('_', ' ');
                    for (CursedWeapon cwp : cwm.getCursedWeapons()) {
                        if (cwp.getName().toLowerCase(Locale.ROOT).contains(parameter.toLowerCase(Locale.ROOT))) {
                            id = cwp.getItemId();
                            break;
                        }
                    }
                }

                cw = cwm.getCursedWeapon(id);
            } catch (Exception e) {
                activeChar.sendSysMessage("Usage: //cw_remove|//cw_goto|//cw_add <itemid|name>");
            }

            if (cw == null) {
                activeChar.sendSysMessage("Unknown cursed weapon ID.");
                return false;
            }

            if (command.startsWith("admin_cw_remove ")) {
                final Player holder = World.getPlayer(cw.getPlayerId());
                if (holder != null) {
                    ValueDeed.changes(holder);
                }
                ValueDeed.add("%s leaves the game, its holder was [%d]".formatted(cw.getName(), cw.getPlayerId()));
                cw.endOfLife();
            } else if (command.startsWith("admin_cw_goto ")) {
                cw.goTo(activeChar);
            } else if (command.startsWith("admin_cw_add")) {
                if (cw.isActive()) {
                    activeChar.sendSysMessage("This cursed weapon is already active.");
                } else {
                    final WorldObject target = activeChar.getTarget();
                    final Player holder = (target != null) && target.isPlayer() ? target.asPlayer() : activeChar;
                    if (holder.isMounted() && !Mounts.dismount(holder)) {
                        activeChar.sendSysMessage("The player cannot get off the mount here.");
                        return false;
                    }
                    ValueDeed.changes(holder);
                    give(cw, holder);
                }
            } else {
                activeChar.sendSysMessage("Unknown command.");
            }
        }

        return true;
    }

    /** One move: the weapon commits with its row, without which the next start takes it from the holder. */
    private static void give(CursedWeapon weapon, Player holder) {
        WorldPartition.writeBehind().move(() -> {
            final int itemId = weapon.getItemId();
            CursedWeaponsManager.getInstance()
                    .activate(holder, Items.grant(ItemProcessType.QUEST, holder, itemId, 1, holder));
            weapon.setEndTime(ClockBridge.wallMillis() + (weapon.getDuration() * 60000));
            weapon.reActivate();
        });
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    @Override
    public Set<String> valueCommands() {
        return Set.of("admin_cw_add", "admin_cw_remove");
    }
}
