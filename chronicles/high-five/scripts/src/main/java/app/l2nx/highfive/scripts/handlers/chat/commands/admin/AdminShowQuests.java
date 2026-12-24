/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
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

import app.l2nx.highfive.admin.ValueDeed;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.quest.view.QuestMarked;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

/**
 * TODO: Rework and cleanup.
 * @author Korvin, Zoey76
 */
@Slf4j
public class AdminShowQuests implements IAdminCommandHandler {

    private static final String[] ADMIN_COMMANDS = {"admin_charquestmenu", "admin_setcharquest"};

    private static final String[] states = {"CREATED", "STARTED", "COMPLETED"};

    @Override
    public boolean onCommand(String command, Player activeChar) {
        final String[] cmdParams = command.split(" ");
        Player target = null;
        WorldObject targetObject = null;
        final String[] val = new String[4];
        val[0] = null;
        if (cmdParams.length > 1) {
            target = World.getPlayer(cmdParams[1]);
            if (cmdParams.length > 2) {
                if (cmdParams[2].equals("0")) {
                    val[0] = "var";
                    val[1] = "Start";
                }

                if (cmdParams[2].equals("1")) {
                    val[0] = "var";
                    val[1] = "Started";
                }

                if (cmdParams[2].equals("2")) {
                    val[0] = "var";
                    val[1] = "Completed";
                }

                if (cmdParams[2].equals("3")) {
                    val[0] = "full";
                }

                if (cmdParams[2].contains("_")) {
                    val[0] = "name";
                    val[1] = cmdParams[2];
                }

                if ((cmdParams.length > 3) && cmdParams[3].equals("custom")) {
                    val[0] = "custom";
                    val[1] = cmdParams[2];
                }
            }
        } else {
            targetObject = activeChar.getTarget();
            if ((targetObject != null) && targetObject.isPlayer()) {
                target = targetObject.asPlayer();
            }
        }

        if (target == null) {
            activeChar.tell(MessageKey.INVALID_TARGET);
            return false;
        }

        if (command.startsWith("admin_charquestmenu")) {
            if (val[0] != null) {
                showQuestMenu(target, activeChar, val);
            } else {
                showFirstQuestMenu(target, activeChar);
            }
        } else if (command.startsWith("admin_setcharquest")) {
            if (cmdParams.length >= 5) {
                val[0] = cmdParams[2];
                val[1] = cmdParams[3];
                val[2] = cmdParams[4];
                if (cmdParams.length == 6) {
                    val[3] = cmdParams[5];
                }

                ValueDeed.changes(target);
                final String quest = nameOf(val[0]);
                final String before = shown(target, quest, val[1]);
                setQuestVar(target, activeChar, val);
                ValueDeed.add("quest %s of %s, %s: %s -> %s"
                        .formatted(quest, target.getName(), val[1], before, shown(target, quest, val[1])));
            } else {
                return false;
            }
        }

        return true;
    }

    private void showFirstQuestMenu(Player target, Player actor) {
        final StringBuilder replyMSG = new StringBuilder(
                "<html><body><table width=270><tr><td width=45><button value=\"Main\" action=\"bypass admin_admin\""
                        + " width=45 height=21 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td><td"
                        + " width=180><center>Player: "
                        + target.getName()
                        + "</center></td><td width=45><button value=\"Back\" action=\"bypass admin_admin6\" width=45"
                        + " height=21 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr></table>");
        final HtmlDialog adminReply = new HtmlDialog();
        final int id = target.getObjectId();
        replyMSG.append(
                "Quest Menu for <font color=\"LEVEL\">" + target.getName() + "</font> (ID:" + id + ")<br><center>");
        replyMSG.append("<table width=250><tr><td><button value=\"CREATED\" action=\"bypass -h admin_charquestmenu "
                + target.getName()
                + " 0\" width=85 height=21 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr>");
        replyMSG.append("<tr><td><button value=\"STARTED\" action=\"bypass -h admin_charquestmenu " + target.getName()
                + " 1\" width=85 height=21 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr>");
        replyMSG.append("<tr><td><button value=\"COMPLETED\" action=\"bypass -h admin_charquestmenu " + target.getName()
                + " 2\" width=85 height=21 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr>");
        replyMSG.append("<tr><td><br><button value=\"All\" action=\"bypass -h admin_charquestmenu " + target.getName()
                + " 3\" width=85 height=21 back=\"L2UI_ct1.button_df\" fore=\"L2UI_ct1.button_df\"></td></tr>");
        replyMSG.append("<tr><td><br><br>Manual Edit by Quest number:<br></td></tr>");
        replyMSG.append("<tr><td><edit var=\"qn\" width=50 height=15><br><button value=\"Edit\" action=\"bypass -h"
                + " admin_charquestmenu "
                + target.getName()
                + " $qn custom\" width=50 height=21 back=\"L2UI_ct1.button_df\""
                + " fore=\"L2UI_ct1.button_df\"></td></tr>");
        replyMSG.append("</table></center></body></html>");
        adminReply.setHtml(replyMSG.toString());
        actor.showHtml(adminReply);
    }

    private void showQuestMenu(Player target, Player actor, String[] val) {
        try {
            final int id = target.getObjectId();
            final StringBuilder replyMSG = new StringBuilder("<html><body>");
            final HtmlDialog adminReply = new HtmlDialog();

            switch (val[0]) {
                case "full": {
                    replyMSG.append("<table width=250><tr><td>Full Quest List for <font color=\"LEVEL\">"
                            + target.getName() + "</font> (ID:" + id + ")</td></tr>");
                    for (String questName : QuestLog.namesOf(target)) {
                        replyMSG.append("<tr><td><a action=\"bypass -h admin_charquestmenu " + target.getName() + " "
                                + questName + "\">" + questName + "</a></td></tr>");
                    }
                    replyMSG.append("</table></body></html>");
                    break;
                }
                case "name": {
                    final QuestState qs = target.getQuestState(val[1]);
                    final String state = (qs != null) ? states[qs.getState()] : "CREATED";
                    replyMSG.append("Character: <font color=\"LEVEL\">" + target.getName()
                            + "</font><br>Quest: <font color=\"LEVEL\">" + val[1]
                            + "</font><br>State: <font color=\"LEVEL\">" + state + "</font><br><br>");
                    replyMSG.append("<center><table width=250><tr><td>Var</td><td>Value</td><td>New"
                            + " Value</td><td>&nbsp;</td></tr>");
                    for (Map.Entry<String, String> variable :
                            QuestLog.variablesOf(target, val[1]).entrySet()) {
                        final String varName = variable.getKey();
                        replyMSG.append("<tr><td>" + varName + "</td><td>" + displayed(variable.getValue())
                                + "</td><td><edit var=\"var"
                                + varName
                                + "\" width=80 height=15></td><td><button value=\"Set\" action=\"bypass -h"
                                + " admin_setcharquest "
                                + target.getName() + " " + val[1] + " " + varName + " $var" + varName
                                + "\" width=30 height=15 back=\"L2UI_ct1.button_df\""
                                + " fore=\"L2UI_ct1.button_df\"></td><td><button value=\"Del\" action=\"bypass"
                                + " -h admin_setcharquest "
                                + target.getName() + " " + val[1] + " " + varName
                                + " delete\" width=30 height=15 back=\"L2UI_ct1.button_df\""
                                + " fore=\"L2UI_ct1.button_df\"></td></tr>");
                    }

                    replyMSG.append("</table><br><br><table width=250><tr><td>Repeatable quest:</td><td>Unrepeatable"
                            + " quest:</td></tr>");
                    replyMSG.append("<tr><td><button value=\"Quest Complete\" action=\"bypass -h admin_setcharquest "
                            + target.getName() + " " + val[1]
                            + " state COMPLETED 1\" width=120 height=21 back=\"L2UI_ct1.button_df\""
                            + " fore=\"L2UI_ct1.button_df\"></td>");
                    replyMSG.append("<td><button value=\"Quest Complete\" action=\"bypass -h admin_setcharquest "
                            + target.getName() + " " + val[1]
                            + " state COMPLETED 0\" width=120 height=21 back=\"L2UI_ct1.button_df\""
                            + " fore=\"L2UI_ct1.button_df\"></td></tr>");
                    replyMSG.append("</table><br><br><font color=\"ff0000\">Delete Quest from DB:</font><br><button"
                            + " value=\"Quest Delete\" action=\"bypass -h admin_setcharquest "
                            + target.getName() + " " + val[1]
                            + " state DELETE\" width=120 height=21 back=\"L2UI_ct1.button_df\""
                            + " fore=\"L2UI_ct1.button_df\">");
                    replyMSG.append("</center></body></html>");
                    break;
                }
                case "var": {
                    replyMSG.append("Character: <font color=\"LEVEL\">" + target.getName()
                            + "</font><br>Quests with state: <font color=\"LEVEL\">" + val[1] + "</font><br>");
                    replyMSG.append("<table width=250>");
                    for (String questName : QuestLog.namesOf(target, val[1])) {
                        replyMSG.append("<tr><td><a action=\"bypass -h admin_charquestmenu " + target.getName() + " "
                                + questName + "\">" + questName + "</a></td></tr>");
                    }

                    replyMSG.append("</table></body></html>");
                    break;
                }
                case "custom": {
                    boolean exqdb = true;
                    boolean exqch = true;
                    final int qnumber = Integer.parseInt(val[1]);
                    String state = null;
                    String qname = null;
                    QuestState qs = null;

                    final Quest quest = ScriptManager.getInstance().getQuest(qnumber);
                    if (quest != null) {
                        qname = quest.getName();
                        qs = target.getQuestState(qname);
                    } else {
                        exqdb = false;
                    }

                    if (qs != null) {
                        state = states[qs.getState()];
                    } else {
                        exqch = false;
                        state = "N/A";
                    }

                    if (exqdb) {
                        if (exqch) {
                            replyMSG.append("Character: <font color=\"LEVEL\">" + target.getName()
                                    + "</font><br>Quest: <font color=\"LEVEL\">" + qname
                                    + "</font><br>State: <font color=\"LEVEL\">" + state + "</font><br><br>");
                            replyMSG.append("<center><table width=250><tr><td>Var</td><td>Value</td><td>New"
                                    + " Value</td><td>&nbsp;</td></tr>");
                            for (Map.Entry<String, String> variable :
                                    QuestLog.variablesOf(target, qname).entrySet()) {
                                final String var_name = variable.getKey();
                                replyMSG.append("<tr><td>" + var_name + "</td><td>" + displayed(variable.getValue())
                                        + "</td><td><edit var=\"var" + var_name
                                        + "\" width=80 height=15></td><td><button value=\"Set\""
                                        + " action=\"bypass -h admin_setcharquest "
                                        + target.getName() + " " + qname + " " + var_name + " $var" + var_name
                                        + "\" width=30 height=15 back=\"L2UI_ct1.button_df\""
                                        + " fore=\"L2UI_ct1.button_df\"></td><td><button value=\"Del\""
                                        + " action=\"bypass -h admin_setcharquest "
                                        + target.getName() + " " + qname + " " + var_name
                                        + " delete\" width=30 height=15 back=\"L2UI_ct1.button_df\""
                                        + " fore=\"L2UI_ct1.button_df\"></td></tr>");
                            }
                            replyMSG.append(
                                    "</table><br><br><table width=250><tr><td>Repeatable quest:</td><td>Unrepeatable"
                                            + " quest:</td></tr>");
                            replyMSG.append(
                                    "<tr><td><button value=\"Quest Complete\" action=\"bypass -h admin_setcharquest "
                                            + target.getName() + " " + qname
                                            + " state COMPLETED 1\" width=100 height=21 back=\"L2UI_ct1.button_df\""
                                            + " fore=\"L2UI_ct1.button_df\"></td>");
                            replyMSG.append(
                                    "<td><button value=\"Quest Complete\" action=\"bypass -h admin_setcharquest "
                                            + target.getName() + " " + qname
                                            + " state COMPLETED 0\" width=100 height=21 back=\"L2UI_ct1.button_df\""
                                            + " fore=\"L2UI_ct1.button_df\"></td></tr>");
                            replyMSG.append(
                                    "</table><br><br><font color=\"ff0000\">Delete Quest from DB:</font><br><button"
                                            + " value=\"Quest Delete\" action=\"bypass -h admin_setcharquest "
                                            + target.getName() + " " + qname
                                            + " state DELETE\" width=100 height=21 back=\"L2UI_ct1.button_df\""
                                            + " fore=\"L2UI_ct1.button_df\">");
                            replyMSG.append("</center></body></html>");
                        } else {
                            replyMSG.append("Character: <font color=\"LEVEL\">" + target.getName()
                                    + "</font><br>Quest: <font color=\"LEVEL\">" + qname
                                    + "</font><br>State: <font color=\"LEVEL\">" + state + "</font><br><br>");
                            replyMSG.append("<center>Start this Quest for player:<br>");
                            replyMSG.append("<button value=\"Create Quest\" action=\"bypass -h admin_setcharquest "
                                    + target.getName() + " " + qnumber
                                    + " state CREATE\" width=100 height=21 back=\"L2UI_ct1.button_df\""
                                    + " fore=\"L2UI_ct1.button_df\"><br><br>");
                            replyMSG.append("<font color=\"ee0000\">Only for Unrepeateble quests:</font><br>");
                            replyMSG.append("<button value=\"Create & Complete\" action=\"bypass -h admin_setcharquest "
                                    + target.getName() + " " + qnumber
                                    + " state CC\" width=130 height=21 back=\"L2UI_ct1.button_df\""
                                    + " fore=\"L2UI_ct1.button_df\"><br><br>");
                            replyMSG.append("</center></body></html>");
                        }
                    } else {
                        replyMSG.append("<center><font color=\"ee0000\">Quest with number </font><font color=\"LEVEL\">"
                                + qnumber
                                + "</font><font color=\"ee0000\"> doesn't exist!</font></center></body></html>");
                    }
                    break;
                }
            }

            adminReply.setHtml(replyMSG.toString());
            actor.showHtml(adminReply);
        } catch (Exception e) {
            actor.sendMessage("There was an error.");
            log.warn("{}", e.getMessage());
        }
    }

    private static void showLog(Player target, QuestState changed) {
        QuestLog.show(target);
        target.tell(QuestMarked.builder()
                .questId(changed.getQuest().getId())
                .step(changed.getCond())
                .build());
    }

    private static String displayed(String value) {
        return value == null ? "" : value;
    }

    private void setQuestVar(Player target, Player actor, String[] val) {
        QuestState qs = target.getQuestState(val[0]);
        final String[] outval = new String[3];
        if (val[1].equals("state")) {
            switch (val[2]) {
                case "COMPLETED": {
                    qs.exitQuest(val[3].equals("1"));
                    break;
                }
                case "DELETE": {
                    qs.exitQuest(true);
                    QuestLog.remove(target, qs.getQuestName());
                    showLog(target, qs);
                    break;
                }
                case "CREATE": {
                    qs = ScriptManager.getInstance()
                            .getQuest(Integer.parseInt(val[0]))
                            .newQuestState(target);
                    qs.setState(State.STARTED);
                    qs.setCond(1);
                    showLog(target, qs);
                    val[0] = qs.getQuest().getName();
                    break;
                }
                case "CC": {
                    qs = ScriptManager.getInstance()
                            .getQuest(Integer.parseInt(val[0]))
                            .newQuestState(target);
                    qs.exitQuest(false);
                    showLog(target, qs);
                    val[0] = qs.getQuest().getName();
                    break;
                }
            }
        } else {
            if (val[2].equals("delete")) {
                qs.unset(val[1]);
            } else {
                qs.set(val[1], val[2]);
            }

            showLog(target, qs);
        }

        actor.sendMessage("");
        outval[0] = "name";
        outval[1] = val[0];
        showQuestMenu(target, actor, outval);
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    @Override
    public Set<String> valueCommands() {
        return Set.of("admin_setcharquest");
    }

    /** A quest that is begun is named by its number, any other by its name. */
    private static String nameOf(String quest) {
        return StringUtils.isNumeric(quest)
                ? ScriptManager.getInstance().getQuest(Integer.parseInt(quest)).getName()
                : quest;
    }

    private static String shown(Player target, String quest, String variable) {
        final QuestState state = target.getQuestState(quest);
        if (state == null) {
            return "-";
        }
        final String value = variable.equals("state") ? State.getStateName(state.getState()) : state.get(variable);
        return value == null ? "-" : value;
    }
}
