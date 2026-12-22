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

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.mapper.P267Messages;
import org.apache.commons.lang3.EnumUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;

/**
 * Allows Game Masters to test System Messages.<br>
 * admin_msg display the raw message.<br>
 * admin_msgx is an extended version that allows to set parameters.
 * @author Zoey76
 */
public class AdminMessages implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {"admin_msg", "admin_msgx"};

    @Override
    public boolean onCommand(String command, Player activeChar) {
        if (command.startsWith("admin_msg ")) {
            final MessageKey key = key(command.substring(10).trim());
            if (key != null) {
                activeChar.tell(key);
                return true;
            }
            activeChar.sendSysMessage("Command format: //msg <number or key of a message the server uses>");
        } else if (command.startsWith("admin_msgx ")) {
            final String[] tokens = command.split(" ");
            final MessageKey key = (tokens.length <= 2) ? null : key(tokens[1]);
            if (key == null) {
                activeChar.sendSysMessage(
                        "Command format: //msgx <number or key> [item:Id] [skill:Id] [npc:Id] [zone:x,y,x] [castle:Id] [str:'text']");
                return false;
            }

            final MessageShownBuilder sm = MessageShown.builder(key);
            String val;
            int lastPos = 0;
            for (int i = 2; i < tokens.length; i++) {
                try {
                    val = tokens[i];
                    if (val.startsWith("item:")) {
                        sm.item(Integer.parseInt(val.substring(5)));
                    } else if (val.startsWith("skill:")) {
                        sm.skill(Integer.parseInt(val.substring(6)), 1);
                    } else if (val.startsWith("npc:")) {
                        sm.npc(Integer.parseInt(val.substring(4)));
                    } else if (val.startsWith("zone:")) {
                        final int x = Integer.parseInt(val.substring(5, val.indexOf(",")));
                        final int y = Integer.parseInt(val.substring(val.indexOf(",") + 1, val.lastIndexOf(",")));
                        final int z = Integer.parseInt(val.substring(val.lastIndexOf(",") + 1, val.length()));
                        sm.place(x, y, z);
                    } else if (val.startsWith("castle:")) {
                        sm.residence(Integer.parseInt(val.substring(7)));
                    } else if (val.startsWith("str:")) {
                        final int pos = command.indexOf("'", lastPos + 1);
                        lastPos = command.indexOf("'", pos + 1);
                        sm.text(command.substring(pos + 1, lastPos));
                    }
                } catch (Exception e) {
                    activeChar.sendSysMessage("Exception: " + e.getMessage());
                }
            }

            activeChar.tell(sm.build());
        }

        return false;
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }

    /** @return {@code null} for a message the server does not use */
    private static MessageKey key(String text) {
        return StringUtils.isNumeric(text)
                ? P267Messages.key(NumberUtils.toInt(text, -1))
                : EnumUtils.getEnum(MessageKey.class, text);
    }
}
