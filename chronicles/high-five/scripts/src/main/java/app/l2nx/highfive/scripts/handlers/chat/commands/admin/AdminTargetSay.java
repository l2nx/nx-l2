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

import app.l2nx.highfive.chat.ChatService;
import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.StaticObject;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.CreatureSay;

/**
 * This class handles following admin commands: - targetsay <message> = makes talk a Creature
 * @author nonom
 */
public class AdminTargetSay implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {"admin_targetsay"};

    @Override
    public boolean onCommand(String command, Player activeChar) {
        if (command.startsWith("admin_targetsay")) {
            try {
                final WorldObject obj = activeChar.getTarget();
                if ((obj instanceof StaticObject) || !obj.isCreature()) {
                    activeChar.sendPacket(SystemMessageId.INVALID_TARGET);
                    return false;
                }

                final String message = command.substring(16);
                final Creature target = obj.asCreature();
                if (target.isPlayer()) {
                    final Player speaker = target.asPlayer();
                    final ChatMessage line = ChatService.message(speaker, ChatType.GENERAL, message);
                    final ChatService chat = ChatService.getInstance();
                    speaker.forEachViewer(viewer -> chat.deliver(viewer, line));
                    chat.deliver(speaker, line);
                } else {
                    target.broadcastPacket(new CreatureSay(target, ChatType.NPC_GENERAL, target.getName(), message));
                }
            } catch (StringIndexOutOfBoundsException e) {
                activeChar.sendSysMessage("Usage: //targetsay <text>");
                return false;
            }
        }

        return true;
    }

    @Override
    public String[] getCommandList() {
        return ADMIN_COMMANDS;
    }
}
