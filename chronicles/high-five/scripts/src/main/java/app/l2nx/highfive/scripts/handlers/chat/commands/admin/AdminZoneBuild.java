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

import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.entity.actor.GameMasterStates;
import app.l2nx.highfive.entity.actor.GameMasterStates.ClickMove;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.ZoneBuildManager;
import app.l2nx.highfive.question.Question;
import app.l2nx.highfive.question.Questions;
import java.util.StringTokenizer;
import org.apache.commons.lang3.StringUtils;

/**
 * @author Mobius
 */
public class AdminZoneBuild implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {
        "admin_zone_build",
        "admin_zone_build_save",
        "admin_zone_build_delete",
        "admin_zone_build_toggle",
        "admin_zone_build_clear"
    };

    @Override
    public boolean onCommand(String command, Player activeChar) {
        if (command.equals("admin_zone_build")) {
            sendHtml(activeChar);
            return true;
        } else if (command.startsWith("admin_zone_build_toggle")) {
            if (GameMasterStates.clickMoveOf(activeChar) == ClickMove.MARKS) {
                GameMasterStates.setClickMove(activeChar, ClickMove.WALKS);
                activeChar.sendMessage("Draw zone disabled. You can move.");
            } else {
                GameMasterStates.setClickMove(activeChar, ClickMove.MARKS);
                activeChar.sendMessage("Draw zone active. Click on point to record.");
            }

            sendHtml(activeChar);
            return true;
        } else if (command.startsWith("admin_zone_build_clear")) {
            ZoneBuildManager.getInstance().clearZone(activeChar);
            sendHtml(activeChar);
            return true;
        } else if (command.startsWith("admin_zone_build_delete")) {
            final StringTokenizer st = new StringTokenizer(command);
            st.nextToken();
            if (st.hasMoreTokens()) {
                final String nextT = st.nextToken();
                if (StringUtils.isNumeric(nextT)) {
                    final int entry = Integer.parseInt(nextT);
                    ZoneBuildManager.getInstance().deleteEntry(activeChar, entry);
                    sendHtml(activeChar);
                    return true;
                }
            }
        } else if (command.equals("admin_zone_build_save")) {
            Questions.ask(
                    activeChar,
                    Question.inWords("Do you wish to save the zone?")
                            .asker(AdminZoneBuild.class)
                            .answered(yes -> {
                                // The right may be gone since.
                                if (yes
                                        && activeChar.isGM()
                                        && AdminData.getInstance()
                                                .hasAccess("admin_zone_build_save", activeChar.getAccessLevel())) {
                                    ZoneBuildManager.getInstance().buildZone(activeChar);
                                }
                            })
                            .build());
            return true;
        }

        return false;
    }

    public void sendHtml(Player activeChar) {
        final HtmlDialog html = new HtmlDialog();
        html.setFile(activeChar, "data/html/admin/zone_builder.htm");
        html.replace("%paths%", ZoneBuildManager.getInstance().getPathsForHtml(activeChar));
        html.replace(
                "%movement%",
                GameMasterStates.clickMoveOf(activeChar) == ClickMove.MARKS ? "Disable Draw" : "Enable Draw");
        activeChar.showHtml(html);
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
