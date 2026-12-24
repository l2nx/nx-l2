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
package app.l2nx.highfive.scripts.handlers.chat.commands.voiced;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IVoicedCommandHandler;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.punishment.PunishmentAffect;
import app.l2nx.highfive.mechanics.punishment.PunishmentTask;
import app.l2nx.highfive.mechanics.punishment.PunishmentType;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.scripts.ScriptText;
import app.l2nx.highfive.util.GMAudit;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.StringTokenizer;
import java.util.concurrent.TimeUnit;
import org.apache.commons.lang3.math.NumberUtils;

public class ChatAdmin implements IVoicedCommandHandler {
    private static final String[] VOICED_COMMANDS = {"banchat", "chatban", "unbanchat", "chatunban"};

    @Override
    public boolean onCommand(String command, Player activeChar, String params) {
        if (!AdminData.getInstance().hasAccess(command, activeChar.getAccessLevel())) {
            return false;
        }

        switch (command) {
            case "banchat":
            case "chatban": {
                if (params == null) {
                    activeChar.sendSysMessage("Usage: .banchat name [minutes]");
                    return true;
                }

                final StringTokenizer st = new StringTokenizer(params);
                if (st.hasMoreTokens()) {
                    final String name = st.nextToken();
                    long expirationTime = 0;
                    if (st.hasMoreTokens()) {
                        final int minutes = NumberUtils.toInt(st.nextToken(), 0);
                        if (minutes <= 0) {
                            // Not a ban for ever because of a typing error.
                            activeChar.sendSysMessage("Usage: .banchat name [minutes]");
                            return true;
                        }

                        expirationTime = ClockBridge.wallMillis() + TimeUnit.MINUTES.toMillis(minutes);
                    }

                    final int objId = CharInfoTable.getInstance().getIdByName(name);
                    if (objId > 0) {
                        final Player player = World.getPlayer(objId);
                        if ((player == null) || !player.isOnline()) {
                            activeChar.sendSysMessage("Player not online!");
                            return false;
                        }

                        if (player == activeChar) {
                            activeChar.sendSysMessage("You can't ban yourself!");
                            return false;
                        }

                        if (player.isGM()) {
                            activeChar.sendSysMessage("You can't ban a GM!");
                            return false;
                        }

                        if (AdminData.getInstance().hasAccess(command, player.getAccessLevel())) {
                            activeChar.sendSysMessage("You can't ban moderator!");
                            return false;
                        }

                        final PunishmentTask ban = new PunishmentTask(
                                objId,
                                PunishmentAffect.CHARACTER,
                                PunishmentType.CHAT_BAN,
                                expirationTime,
                                "Chat banned by moderator",
                                activeChar.getName());
                        if (!PunishmentManager.getInstance().startPunishment(ban)) {
                            activeChar.sendSysMessage("Player is already chat banned for as long or longer!");
                            return false;
                        }

                        writeDown(activeChar, command + " " + params, player);
                        if (expirationTime > 0) {
                            activeChar.sendSysMessage("Player " + player.getName() + " chat banned until "
                                    + Instant.ofEpochMilli(expirationTime)
                                            .atZone(ClockBridge.wallClock().getZone())
                                            .truncatedTo(ChronoUnit.MINUTES)
                                            .toLocalDateTime()
                                    + ".");
                        } else {
                            activeChar.sendSysMessage("Player " + player.getName() + " chat banned forever.");
                        }

                        player.tell(ServerTextShown.builder(ScriptText.CHAT_BANNED_BY)
                                .text(activeChar.getName())
                                .build());
                    } else {
                        activeChar.sendSysMessage("Player not found!");
                        return false;
                    }
                }
                break;
            }
            case "unbanchat":
            case "chatunban": {
                if (params == null) {
                    activeChar.sendSysMessage("Usage: .unbanchat name");
                    return true;
                }

                final StringTokenizer st = new StringTokenizer(params);
                if (st.hasMoreTokens()) {
                    final String name = st.nextToken();
                    final int objId = CharInfoTable.getInstance().getIdByName(name);
                    if (objId > 0) {
                        final Player player = World.getPlayer(objId);
                        if ((player == null) || !player.isOnline()) {
                            activeChar.sendSysMessage("Player not online!");
                            return false;
                        }

                        if (!PunishmentManager.getInstance()
                                .hasPunishment(objId, PunishmentAffect.CHARACTER, PunishmentType.CHAT_BAN)) {
                            activeChar.sendSysMessage("Player is not chat banned!");
                            return false;
                        }

                        PunishmentManager.getInstance()
                                .stopPunishment(objId, PunishmentAffect.CHARACTER, PunishmentType.CHAT_BAN);
                        writeDown(activeChar, command, player);
                        activeChar.sendSysMessage("Player " + player.getName() + " chat unbanned.");
                        player.tell(ServerTextShown.builder(ScriptText.CHAT_UNBANNED_BY)
                                .text(activeChar.getName())
                                .build());
                    } else {
                        activeChar.sendSysMessage("Player not found!");
                        return false;
                    }
                }
                break;
            }
        }

        return true;
    }

    private static void writeDown(Player moderator, String command, Player player) {
        GMAudit.logAction(
                moderator.getName() + " [" + moderator.getObjectId() + "]",
                "." + command,
                player.getName() + " [" + player.getObjectId() + "]");
    }

    @Override
    public String[] getCommandList() {
        return VOICED_COMMANDS;
    }
}
