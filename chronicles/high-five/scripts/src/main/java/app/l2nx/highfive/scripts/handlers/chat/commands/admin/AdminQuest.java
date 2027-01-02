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

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.quest.Quests;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class AdminQuest implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {"admin_show_quests", "admin_quest_info"};
    private static final String PAGE = "data/html/admin/npc-quests.htm";
    private static final int MOST_NPCS = 50;
    private static final int MOST_ITEMS = 20;

    @Override
    public boolean onCommand(String command, Player activeChar) {
        if (command.startsWith("admin_show_quests")) {
            showQuestsOf(activeChar.getTarget(), activeChar);
        } else if (command.startsWith("admin_quest_info ")) {
            return showQuest(command.substring("admin_quest_info ".length()), activeChar);
        }

        return true;
    }

    private static void showQuestsOf(WorldObject target, Player activeChar) {
        if (target == null) {
            activeChar.sendSysMessage("Get a target first.");
            return;
        }
        if (!target.isCreature()) {
            activeChar.sendSysMessage("Invalid Target.");
            return;
        }

        final Creature creature = target.asCreature();
        final Collection<Quest> quests = creature.isNpc() ? Quests.current().at(creature.getId()) : List.of();
        final HtmlDialog msg = HtmlDialog.ofItem(1);
        msg.setFile(activeChar, PAGE);
        msg.replace(
                "%quests%",
                quests.stream()
                        .map(quest ->
                                "<tr><td colspan=\"4\"><font color=\"LEVEL\">" + linkTo(quest) + "</font></td></tr>")
                        .collect(Collectors.joining()));
        msg.replace("%questName%", "");
        activeChar.showHtml(msg);
    }

    private static boolean showQuest(String name, Player activeChar) {
        final Quest quest = ScriptManager.getInstance().getScript(name);
        if (quest == null) {
            activeChar.sendSysMessage("Couldn't find quest or script with name " + name + " !");
            return false;
        }

        final StringBuilder rows = new StringBuilder();
        rows.append(row("ID", String.valueOf(quest.getId())));
        rows.append(row("Name", quest.getName()));
        final Collection<Integer> npcs = Quests.current().npcsOf(quest);
        if (!npcs.isEmpty()) {
            rows.append(row("NPCs", firstOf(npcs, MOST_NPCS)));
        }
        final List<Integer> items = Stream.ofNullable(quest.getRegisteredItemIds())
                .flatMapToInt(Arrays::stream)
                .boxed()
                .toList();
        if (!items.isEmpty()) {
            rows.append(row("Items", firstOf(items, MOST_ITEMS)));
        }

        final HtmlDialog msg = HtmlDialog.ofItem(1);
        msg.setFile(activeChar, PAGE);
        msg.replace("%quests%", rows.toString());
        msg.replace(
                "%questName%", "<table><tr><td width=\"250\" align=\"center\">" + linkTo(quest) + "</td></tr></table>");
        activeChar.showHtml(msg);
        return true;
    }

    private static String linkTo(Quest quest) {
        return "<a action=\"bypass -h admin_quest_info " + quest.getName() + "\">" + quest.getName() + "</a>";
    }

    private static String row(String label, String value) {
        return "<tr><td colspan=\"4\"><table width=270 border=0 bgcolor=131210><tr><td width=270><font color=\"LEVEL\">"
                + label + ":</font> <font color=00FF00>" + value + "</font></td></tr></table></td></tr>";
    }

    /** How many there are, and the first of them. */
    private static String firstOf(Collection<Integer> ids, int most) {
        return ids.size() + ": " + ids.stream().limit(most).map(String::valueOf).collect(Collectors.joining(", "));
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
