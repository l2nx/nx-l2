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

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenerRegisterType;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestTimer;
import java.util.Set;
import java.util.TreeSet;

public class AdminQuest implements IAdminCommandHandler {

    private static final String[] ADMIN_COMMANDS = {"admin_show_quests", "admin_quest_info"};

    @Override
    public boolean onCommand(String command, Player activeChar) {
        if (command.startsWith("admin_show_quests")) {
            if (activeChar.getTarget() == null) {
                activeChar.sendSysMessage("Get a target first.");
            } else if (!activeChar.getTarget().isCreature()) {
                activeChar.sendSysMessage("Invalid Target.");
            } else {
                final Creature creature = activeChar.getTarget().asCreature();
                final StringBuilder sb = new StringBuilder();
                final Set<String> questNames = new TreeSet<>();
                for (EventType type : EventType.values()) {
                    for (AbstractEventListener listener : creature.getListeners(type)) {
                        if (listener.getOwner() instanceof Quest) {
                            final Quest quest = (Quest) listener.getOwner();
                            if (!questNames.add(quest.getName())) {
                                continue;
                            }

                            sb.append(
                                    "<tr><td colspan=\"4\"><font color=\"LEVEL\"><a action=\"bypass -h admin_quest_info "
                                            + quest.getName() + "\">" + quest.getName() + "</a></font></td></tr>");
                        }
                    }
                }

                final HtmlDialog msg = HtmlDialog.ofItem(1);
                msg.setFile(activeChar, "data/html/admin/npc-quests.htm");
                msg.replace("%quests%", sb.toString());
                msg.replace("%objid%", creature.getObjectId());
                msg.replace("%questName%", "");
                activeChar.showHtml(msg);
            }
        } else if (command.startsWith("admin_quest_info ")) {
            final String questName = command.substring("admin_quest_info ".length());
            final Quest quest = ScriptManager.getInstance().getScript(questName);
            String events = "";
            String npcs = "";
            String items = "";
            String timers = "";
            int counter = 0;
            if (quest == null) {
                activeChar.sendSysMessage("Couldn't find quest or script with name " + questName + " !");
                return false;
            }

            final Set<EventType> listenerTypes = new TreeSet<>();
            for (AbstractEventListener listener : quest.getListeners()) {
                if (listenerTypes.add(listener.getType())) {
                    events += ", " + listener.getType().name();
                    counter++;
                }

                if (counter > 10) {
                    counter = 0;
                    break;
                }
            }

            final Set<Integer> npcIds = new TreeSet<>(quest.getRegisteredIds(ListenerRegisterType.NPC));
            for (int npcId : npcIds) {
                npcs += ", " + npcId;
                counter++;
                if (counter > 50) {
                    counter = 0;
                    break;
                }
            }

            if (!events.isEmpty()) {
                events = listenerTypes.size() + ": " + events.substring(2);
            }

            if (!npcs.isEmpty()) {
                npcs = npcIds.size() + ": " + npcs.substring(2);
            }

            if (quest.getRegisteredItemIds() != null) {
                for (int itemId : quest.getRegisteredItemIds()) {
                    items += ", " + itemId;
                    counter++;
                    if (counter > 20) {
                        counter = 0;
                        break;
                    }
                }

                items = quest.getRegisteredItemIds().length + ":" + items.substring(2);
            }

            for (QuestTimer timer : quest.getQuestTimers()) {
                timers +=
                        "<tr><td colspan=\"4\"><table width=270 border=0 bgcolor=131210><tr><td width=270><font color=\"LEVEL\">"
                                + timer.toString() + ":</font> <font color=00FF00>Active: " + timer.isActive()
                                + " Repeatable: " + timer.isRepeating() + " Player: " + timer.getPlayer() + " Npc: "
                                + timer.getNpc() + "</font></td></tr></table></td></tr>";
                counter++;
                if (counter > 10) {
                    break;
                }
            }

            final StringBuilder sb = new StringBuilder();
            sb.append(
                    "<tr><td colspan=\"4\"><table width=270 border=0 bgcolor=131210><tr><td width=270><font color=\"LEVEL\">ID:</font> <font color=00FF00>"
                            + quest.getId() + "</font></td></tr></table></td></tr>");
            sb.append(
                    "<tr><td colspan=\"4\"><table width=270 border=0 bgcolor=131210><tr><td width=270><font color=\"LEVEL\">Name:</font> <font color=00FF00>"
                            + quest.getName() + "</font></td></tr></table></td></tr>");
            sb.append(
                    "<tr><td colspan=\"4\"><table width=270 border=0 bgcolor=131210><tr><td width=270><font color=\"LEVEL\">Descr:</font> <font color=00FF00>"
                            + quest.getPath() + "</font></td></tr></table></td></tr>");
            sb.append(
                    "<tr><td colspan=\"4\"><table width=270 border=0 bgcolor=131210><tr><td width=270><font color=\"LEVEL\">Path:</font> <font color=00FF00>"
                            + quest.getClass()
                                    .getName()
                                    .substring(0, quest.getClass().getName().lastIndexOf('.'))
                                    .replaceAll("\\.", "/")
                            + "</font></td></tr></table></td></tr>");
            sb.append(
                    "<tr><td colspan=\"4\"><table width=270 border=0 bgcolor=131210><tr><td width=270><font color=\"LEVEL\">Events:</font> <font color=00FF00>"
                            + events + "</font></td></tr></table></td></tr>");
            if (!npcs.isEmpty()) {
                sb.append(
                        "<tr><td colspan=\"4\"><table width=270 border=0 bgcolor=131210><tr><td width=270><font color=\"LEVEL\">NPCs:</font> <font color=00FF00>"
                                + npcs + "</font></td></tr></table></td></tr>");
            }

            if (!items.isEmpty()) {
                sb.append(
                        "<tr><td colspan=\"4\"><table width=270 border=0 bgcolor=131210><tr><td width=270><font color=\"LEVEL\">Items:</font> <font color=00FF00>"
                                + items + "</font></td></tr></table></td></tr>");
            }

            if (!timers.isEmpty()) {
                sb.append(
                        "<tr><td colspan=\"4\"><table width=270 border=0 bgcolor=131210><tr><td width=270><font color=\"LEVEL\">Timers:</font> <font color=00FF00></font></td></tr></table></td></tr>");
                sb.append(timers);
            }

            final HtmlDialog msg = HtmlDialog.ofItem(1);
            msg.setFile(activeChar, "data/html/admin/npc-quests.htm");
            msg.replace("%quests%", sb.toString());
            msg.replace(
                    "%questName%",
                    "<table><tr><td width=\"250\" align=\"center\"><a action=\"bypass -h admin_quest_info "
                            + quest.getName() + "\">" + quest.getName() + "</a></td></tr></table>");
            activeChar.showHtml(msg);
        }

        return true;
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
