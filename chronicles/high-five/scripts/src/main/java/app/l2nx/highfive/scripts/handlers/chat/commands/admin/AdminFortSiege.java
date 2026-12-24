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
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.List;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.function.Consumer;

/**
 * This class handles all siege commands: Todo: change the class name, and neaten it up
 */
public class AdminFortSiege implements IAdminCommandHandler {

    private static final String[] ADMIN_COMMANDS = {
        "admin_fortsiege",
        "admin_add_fortattacker",
        "admin_list_fortsiege_clans",
        "admin_clear_fortsiege_list",
        "admin_spawn_fortdoors",
        "admin_endfortsiege",
        "admin_startfortsiege",
        "admin_setfort",
        "admin_removefort"
    };

    @Override
    public boolean onCommand(String commandValue, Player activeChar) {
        String command = commandValue;
        final StringTokenizer st = new StringTokenizer(command, " ");
        command = st.nextToken(); // Get actual command

        // Get fort
        Fort fort = null;
        int fortId = 0;
        if (st.hasMoreTokens()) {
            fortId = Integer.parseInt(st.nextToken());
            fort = FortManager.getInstance().getFortById(fortId);
        }

        // Get fort
        if (((fort == null) || (fortId == 0))) {
            // No fort specified
            showFortSelectPage(activeChar);
        } else {
            final WorldObject target = activeChar.getTarget();
            Player player = null;
            if ((target != null) && target.isPlayer()) {
                player = target.asPlayer();
            }

            if (command.equalsIgnoreCase("admin_add_fortattacker")) {
                if (player == null) {
                    activeChar.tell(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
                } else {
                    if (fort.getSiege().addAttacker(player, false) == 4) {
                        final MessageShownBuilder sm =
                                MessageShown.builder(MessageKey.YOUR_CLAN_HAS_BEEN_REGISTERED_TO_S1_S_FORTRESS_BATTLE);
                        sm.residence(fort.getResidenceId());
                        player.tell(sm.build());
                    } else {
                        player.sendMessage("During registering error occurred!");
                    }
                }
            } else if (command.equalsIgnoreCase("admin_clear_fortsiege_list")) {
                fort.getSiege().clearSiegeClan();
            } else if (command.equalsIgnoreCase("admin_endfortsiege")) {
                fort.getSiege().endSiege();
            } else if (command.equalsIgnoreCase("admin_list_fortsiege_clans")) {
                activeChar.sendSysMessage("Not implemented yet.");
            } else if (command.equalsIgnoreCase("admin_setfort")) {
                if ((player == null) || (player.getClan() == null)) {
                    activeChar.tell(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
                } else {
                    ValueDeed.ownerBefore("fort", fortId, fort.getOwnerClan());
                    final Fort given = fort;
                    final Consumer<String> audit = ValueDeed.answerLater();
                    // With it go the reputation and the fort that the clan has now.
                    ValueDeed.changes(player);
                    fort.endOfSiege(player.getClan());
                    ValueDeed.settlesLater();
                    // It gives the fort away in the next pass, or to nobody.
                    WorldPartition.loop()
                            .execute(() -> audit.accept("fort %d, its owner now: %s"
                                    .formatted(
                                            given.getResidenceId(),
                                            given.getOwnerClan() == null
                                                    ? "none"
                                                    : given.getOwnerClan().getName() + " ["
                                                            + given.getOwnerClan()
                                                                    .getId() + "]")));
                }
            } else if (command.equalsIgnoreCase("admin_removefort")) {
                final Clan clan = fort.getOwnerClan();
                if (clan != null) {
                    ValueDeed.ownerBefore("fort", fortId, clan);
                    fort.removeOwner();
                } else {
                    activeChar.sendSysMessage("Unable to remove fort");
                }
            } else if (command.equalsIgnoreCase("admin_spawn_fortdoors")) {
                fort.resetDoors();
            } else if (command.equalsIgnoreCase("admin_startfortsiege")) {
                fort.getSiege().startSiege();
            }

            showFortSiegePage(activeChar, fort);
        }

        return true;
    }

    private void showFortSelectPage(Player activeChar) {
        int i = 0;
        final HtmlDialog adminReply = new HtmlDialog();
        adminReply.setFile(activeChar, "data/html/admin/forts.htm");

        final List<Fort> forts = FortManager.getInstance().getForts();
        final StringBuilder cList = new StringBuilder(forts.size() * 100);
        for (Fort fort : forts) {
            if (fort != null) {
                cList.append("<td fixwidth=90><a action=\"bypass -h admin_fortsiege " + fort.getResidenceId() + "\">"
                        + fort.getName() + " id: " + fort.getResidenceId() + "</a></td>");
                i++;
            }

            if (i > 2) {
                cList.append("</tr><tr>");
                i = 0;
            }
        }

        adminReply.replace("%forts%", cList.toString());
        activeChar.showHtml(adminReply);
    }

    private void showFortSiegePage(Player activeChar, Fort fort) {
        final HtmlDialog adminReply = new HtmlDialog();
        adminReply.setFile(activeChar, "data/html/admin/fort.htm");
        adminReply.replace("%fortName%", fort.getName());
        adminReply.replace("%fortId%", String.valueOf(fort.getResidenceId()));
        activeChar.showHtml(adminReply);
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    @Override
    public Set<String> valueCommands() {
        return Set.of("admin_setfort", "admin_removefort");
    }
}
