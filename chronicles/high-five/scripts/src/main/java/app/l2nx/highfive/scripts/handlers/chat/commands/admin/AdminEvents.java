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

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.event.EventStarts;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import java.util.stream.Collectors;
import org.apache.commons.lang3.ArrayUtils;

/** Begins and ends the events of {@link EventStarts}, by their names or the buttons of a menu. */
public class AdminEvents implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {
        "admin_event_menu",
        "admin_event_start",
        "admin_event_stop",
        "admin_event_start_menu",
        "admin_event_stop_menu",
        "admin_event_bypass"
    };
    private static final String ROW = """
            <tr><td><font color="LEVEL">%1$s:</font></td><br>\
            <td><button value="Start" action="bypass -h admin_event_start_menu %1$s" width=80 height=21 back="L2UI_ct1.button_df" fore="L2UI_ct1.button_df"></td>\
            <td><button value="Stop" action="bypass -h admin_event_stop_menu %1$s" width=80 height=21 back="L2UI_ct1.button_df" fore="L2UI_ct1.button_df"></td></tr>""";

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    @Override
    public boolean onCommand(String command, Player activeChar) {
        final String[] words = command.split(" +");
        if (words[0].endsWith("_menu")) {
            showMenu(activeChar);
        }

        final String event = ArrayUtils.get(words, 1);
        return switch (words[0]) {
            case "admin_event_start", "admin_event_start_menu" -> start(event, activeChar);
            case "admin_event_stop", "admin_event_stop_menu" -> stop(event, activeChar);
            case "admin_event_bypass" -> {
                EventStarts.current().obey(event, activeChar, ArrayUtils.get(words, 2));
                yield false;
            }
            default -> false;
        };
    }

    private static boolean start(String event, Player gameMaster) {
        if (event == null) {
            gameMaster.sendSysMessage("Usage: //event_start <eventname>");
            return false;
        }

        final String refusal = EventStarts.current().begin(event);
        if (refusal == null) {
            gameMaster.sendSysMessage("Event " + event + " started.");
        } else {
            gameMaster.sendSysMessage(refusal);
            gameMaster.sendSysMessage("There is problem starting " + event + " event.");
        }
        return true;
    }

    private static boolean stop(String event, Player gameMaster) {
        if (event == null) {
            gameMaster.sendSysMessage("Usage: //event_stop <eventname>");
            return false;
        }

        gameMaster.sendSysMessage(
                EventStarts.current().cancel(event)
                        ? "Event " + event + " stopped."
                        : "There is problem with stoping " + event + " event.");
        return true;
    }

    private void showMenu(Player activeChar) {
        final HtmlDialog html = new HtmlDialog();
        html.setFile(activeChar, "data/html/admin/gm_events.htm");
        html.replace(
                "%LIST%",
                EventStarts.current().names().stream().map(ROW::formatted).collect(Collectors.joining()));
        activeChar.showHtml(html);
    }
}
