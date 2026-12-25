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
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.xml.ClassListData;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.message.MessageKey;
import java.util.Set;
import java.util.StringTokenizer;

/**
 * This class handles following admin commands:
 * <li>add_exp_sp_to_character <i>shows menu for add or remove</i>
 * <li>add_exp_sp exp sp <i>Adds exp & sp to target, displays menu if a parameter is missing</i>
 * <li>remove_exp_sp exp sp <i>Removes exp & sp from target, displays menu if a parameter is missing</i>
 * @version $Revision: 1.2.4.6 $ $Date: 2005/04/11 10:06:06 $
 */
public class AdminExpSp implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {
        "admin_add_exp_sp_to_character", "admin_add_exp_sp", "admin_remove_exp_sp"
    };

    @Override
    public boolean onCommand(String command, Player activeChar) {
        if (command.startsWith("admin_add_exp_sp")) {
            try {
                final String val = command.substring(16);
                if (!adminAddExpSp(activeChar, val)) {
                    activeChar.sendSysMessage("Usage: //add_exp_sp exp sp");
                }
            } catch (StringIndexOutOfBoundsException e) { // Case of missing parameter
                activeChar.sendSysMessage("Usage: //add_exp_sp exp sp");
            }
        } else if (command.startsWith("admin_remove_exp_sp")) {
            try {
                final String val = command.substring(19);
                if (!adminRemoveExpSP(activeChar, val)) {
                    activeChar.sendSysMessage("Usage: //remove_exp_sp exp sp");
                }
            } catch (StringIndexOutOfBoundsException e) { // Case of missing parameter
                activeChar.sendSysMessage("Usage: //remove_exp_sp exp sp");
            }
        }

        addExpSp(activeChar);
        return true;
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    @Override
    public Set<String> valueCommands() {
        return Set.of("admin_add_exp_sp", "admin_remove_exp_sp");
    }

    private void addExpSp(Player activeChar) {
        final WorldObject target = activeChar.getTarget();
        Player player = null;
        if ((target != null) && target.isPlayer()) {
            player = target.asPlayer();
        } else {
            activeChar.tell(MessageKey.INVALID_TARGET);
            return;
        }

        final HtmlDialog adminReply = new HtmlDialog();
        adminReply.setFile(activeChar, "data/html/admin/expsp.htm");
        adminReply.replace("%name%", player.getName());
        adminReply.replace("%level%", String.valueOf(player.getLevel()));
        adminReply.replace("%xp%", String.valueOf(player.getExp()));
        adminReply.replace("%sp%", String.valueOf(player.getSp()));
        adminReply.replace(
                "%class%",
                ClassListData.getInstance().getClass(player.getPlayerClass()).className());
        activeChar.showHtml(adminReply);
    }

    private boolean adminAddExpSp(Player activeChar, String expSp) {
        final WorldObject target = activeChar.getTarget();
        Player player = null;
        if ((target != null) && target.isPlayer()) {
            player = target.asPlayer();
        } else {
            activeChar.tell(MessageKey.INVALID_TARGET);
            return false;
        }

        final StringTokenizer st = new StringTokenizer(expSp);
        if (st.countTokens() != 2) {
            return false;
        }

        final String exp = st.nextToken();
        final String sp = st.nextToken();
        long expval = 0;
        long spval = 0;
        try {
            expval = Long.parseLong(exp);
            spval = Math.min(Long.parseLong(sp), GameSettings.EXPERIENCE.get().mostSp());
        } catch (Exception e) {
            return false;
        }

        if ((expval != 0) || (spval != 0)) {
            // Common character information
            ValueDeed.changes(player);
            player.sendMessage("Admin is adding you " + expval + " xp and " + spval + " sp.");
            player.getStat().addExp(expval);
            player.getStat().addSp(spval);

            // Admin information
            activeChar.sendSysMessage("Added " + expval + " xp and " + spval + " sp to " + player.getName() + ".");
        }

        return true;
    }

    private boolean adminRemoveExpSP(Player activeChar, String expSp) {
        final WorldObject target = activeChar.getTarget();
        Player player = null;
        if ((target != null) && target.isPlayer()) {
            player = target.asPlayer();
        } else {
            activeChar.tell(MessageKey.INVALID_TARGET);
            return false;
        }

        final StringTokenizer st = new StringTokenizer(expSp);
        if (st.countTokens() != 2) {
            return false;
        }

        final String exp = st.nextToken();
        final String sp = st.nextToken();
        long expval = 0;
        long spval = 0;
        try {
            expval = Long.parseLong(exp);
            spval = Long.parseLong(sp);
        } catch (Exception e) {
            return false;
        }

        if ((expval != 0) || (spval != 0)) {
            // Common character information
            ValueDeed.changes(player);
            player.sendMessage("Admin is removing you " + expval + " xp and " + spval + " sp.");
            player.removeExpAndSp(expval, spval);

            // Admin information
            activeChar.sendSysMessage("Removed " + expval + " xp and " + spval + " sp from " + player.getName() + ".");
        }

        return true;
    }
}
