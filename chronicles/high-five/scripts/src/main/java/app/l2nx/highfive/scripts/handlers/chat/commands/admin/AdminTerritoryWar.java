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

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.TerritoryWard;
import java.util.Calendar;
import java.util.Collection;
import java.util.Date;
import java.util.NoSuchElementException;
import java.util.StringTokenizer;

/**
 * Admin comand handler for Territory War System This class handles following admin commands:
 * @author Gigiikun
 */
public class AdminTerritoryWar implements IAdminCommandHandler {
    private static final String[] commandList = {
        "admin_territory_war",
        "admin_territory_war_time",
        "admin_territory_war_start",
        "admin_territory_war_end",
        "admin_territory_wards_list"
    };
    private static final int MAX_MONTHS = 11;

    @Override
    public boolean onCommand(String commandValue, Player activeChar) {
        String command = commandValue;
        final StringTokenizer st = new StringTokenizer(command);
        command = st.nextToken();
        if (command.equals("admin_territory_war")) {
            showMainPage(activeChar);
        } else if (command.equalsIgnoreCase("admin_territory_war_time")) {
            if (st.hasMoreTokens()) {
                final Calendar cal = ClockBridge.calendar();
                final long planned =
                        TerritoryWarManager.getInstance().getPlannedStart().toEpochMilli();
                cal.setTimeInMillis(planned);

                final String val = st.nextToken();
                final int number;
                try {
                    number = Integer.parseInt(st.nextToken());
                } catch (NoSuchElementException | NumberFormatException e) {
                    activeChar.sendSysMessage("Usage: //territory_war_time [month|day|hour|min <number>]");
                    return false;
                }

                if ("month".equals(val)) {
                    if ((number < -MAX_MONTHS) || (number > MAX_MONTHS)) {
                        activeChar.sendSysMessage("Unable to change Siege Date - Incorrect month value only -"
                                + MAX_MONTHS + " to " + MAX_MONTHS + " is accepted!");
                        return false;
                    }

                    cal.add(Calendar.MONTH, number);
                } else if ("day".equals(val)) {
                    if ((cal.getActualMinimum(Calendar.DAY_OF_MONTH) > number)
                            || (cal.getActualMaximum(Calendar.DAY_OF_MONTH) < number)) {
                        activeChar.sendSysMessage("Unable to change Siege Date - Incorrect day value only "
                                + cal.getActualMinimum(Calendar.DAY_OF_MONTH) + "-"
                                + cal.getActualMaximum(Calendar.DAY_OF_MONTH) + " is accepted!");
                        return false;
                    }

                    cal.set(Calendar.DAY_OF_MONTH, number);
                } else if ("hour".equals(val)) {
                    if ((cal.getActualMinimum(Calendar.HOUR_OF_DAY) > number)
                            || (cal.getActualMaximum(Calendar.HOUR_OF_DAY) < number)) {
                        activeChar.sendSysMessage("Unable to change Siege Date - Incorrect hour value only "
                                + cal.getActualMinimum(Calendar.HOUR_OF_DAY) + "-"
                                + cal.getActualMaximum(Calendar.HOUR_OF_DAY) + " is accepted!");
                        return false;
                    }

                    cal.set(Calendar.HOUR_OF_DAY, number);
                } else if ("min".equals(val)) {
                    if ((cal.getActualMinimum(Calendar.MINUTE) > number)
                            || (cal.getActualMaximum(Calendar.MINUTE) < number)) {
                        activeChar.sendSysMessage("Unable to change Siege Date - Incorrect minute value only "
                                + cal.getActualMinimum(Calendar.MINUTE) + "-" + cal.getActualMaximum(Calendar.MINUTE)
                                + " is accepted!");
                        return false;
                    }

                    cal.set(Calendar.MINUTE, number);
                }

                changeDate(activeChar, planned, cal.getTimeInMillis());
            }

            showSiegeTimePage(activeChar);
        } else if (command.equalsIgnoreCase("admin_territory_war_start")) {
            startWar(activeChar);
        } else if (command.equalsIgnoreCase("admin_territory_war_end")) {
            endWar(activeChar);
        } else if (command.equalsIgnoreCase("admin_territory_wards_list")) {
            final HtmlDialog npcHtmlMessage = HtmlDialog.ofItem(1);
            final StringBuilder sb = new StringBuilder();
            sb.append(
                    "<html><title>Territory War</title><body><br><center><font color=\"LEVEL\">Active Wards List:</font></center>");

            if (TerritoryWarManager.getInstance().isTWInProgress()) {
                final Collection<TerritoryWard> territoryWardList =
                        TerritoryWarManager.getInstance().getAllTerritoryWards();
                for (TerritoryWard ward : territoryWardList) {
                    if (ward.getNpc() != null) {
                        sb.append("<table width=270><tr>");
                        sb.append(
                                "<td width=135 ALIGN=\"LEFT\">" + ward.getNpc().getName() + "</td>");
                        sb.append(
                                "<td width=135 ALIGN=\"RIGHT\"><button value=\"TeleTo\" action=\"bypass -h admin_move_to "
                                        + ward.getNpc().getX() + " "
                                        + ward.getNpc().getY() + " "
                                        + ward.getNpc().getZ()
                                        + "\" width=50 height=20 back=\"L2UI_CT1.Button_DF_Down\" fore=\"L2UI_ct1.button_df\"></td>");
                        sb.append("</tr></table>");
                    } else if (ward.getPlayer() != null) {
                        sb.append("<table width=270><tr>");
                        sb.append("<td width=135 ALIGN=\"LEFT\">"
                                + ward.getPlayer().getActiveWeaponInstance().getName() + " - "
                                + ward.getPlayer().getName() + "</td>");
                        sb.append(
                                "<td width=135 ALIGN=\"RIGHT\"><button value=\"TeleTo\" action=\"bypass -h admin_move_to "
                                        + ward.getPlayer().getX() + " "
                                        + ward.getPlayer().getY() + " "
                                        + ward.getPlayer().getZ()
                                        + "\" width=50 height=20 back=\"L2UI_CT1.Button_DF_Down\" fore=\"L2UI_ct1.button_df\"></td>");
                        sb.append("</tr></table>");
                    }
                }

                sb.append(
                        "<br><center><button value=\"Back\" action=\"bypass -h admin_territory_war\" width=50 height=21 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></center></body></html>");
                npcHtmlMessage.setHtml(sb.toString());
                activeChar.showHtml(npcHtmlMessage);
            } else {
                sb.append("<br><br><center>The Ward List is empty!<br>TW has probably NOT started!");
                sb.append(
                        "<br><button value=\"Back\" action=\"bypass -h admin_territory_war\" width=50 height=21 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></center></body></html>");
                npcHtmlMessage.setHtml(sb.toString());
                activeChar.showHtml(npcHtmlMessage);
            }
        }

        return true;
    }

    @Override
    public String[] getCommandList() {
        return commandList;
    }

    private void changeDate(Player activeChar, long planned, long date) {
        final TerritoryWarManager war = TerritoryWarManager.getInstance();
        final long end = war.getTWStartTimeInMillis() + war.getWarLength().toMillis();
        // The end of a war plans the regular date over one that is not in the future by then.
        if (war.isTWInProgress() && (date <= end)) {
            activeChar.sendSysMessage("Unable to change TW Date! The war that is on ends at " + new Date(end) + ".");
        } else if (date < ClockBridge.wallMillis()) {
            activeChar.sendSysMessage("Unable to change TW Date!");
        } else if (date != planned) {
            war.planWar(date);
        }
    }

    private void startWar(Player activeChar) {
        final TerritoryWarManager war = TerritoryWarManager.getInstance();
        if (war.isTWInProgress()) {
            activeChar.sendSysMessage("A territory war is in progress already.");
        } else if (war.getAllTerritories().size() < 2) {
            activeChar.sendSysMessage("A territory war needs two castles that have an owner.");
        } else {
            war.setTWStartTimeInMillis(ClockBridge.wallMillis());
        }
    }

    private void endWar(Player activeChar) {
        final TerritoryWarManager war = TerritoryWarManager.getInstance();
        if (war.isTWInProgress()) {
            war.setTWStartTimeInMillis(
                    ClockBridge.wallMillis() - war.getWarLength().toMillis());
        } else {
            activeChar.sendSysMessage("No territory war is in progress.");
        }
    }

    private void showSiegeTimePage(Player activeChar) {
        final HtmlDialog adminReply = new HtmlDialog();
        adminReply.setFile(activeChar, "data/html/admin/territorywartime.htm");
        adminReply.replace(
                "%time%",
                Date.from(TerritoryWarManager.getInstance().getPlannedStart()).toString());
        activeChar.showHtml(adminReply);
    }

    private void showMainPage(Player activeChar) {
        AdminHtml.showAdminHtml(activeChar, "territorywar.htm");
    }
}
