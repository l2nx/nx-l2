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

import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IVoicedCommandHandler;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.mount.Mounts;
import app.l2nx.highfive.scripts.ScriptText;

public class CastleHandler implements IVoicedCommandHandler {
    private static final String[] VOICED_COMMANDS = {"opendoors", "closedoors", "ridewyvern"};

    @Override
    public boolean onCommand(String command, Player activeChar, String params) {
        switch (command) {
            case "opendoors": {
                if (!params.equals("castle")) {
                    activeChar.tell(ScriptText.ONLY_CASTLE_DOORS_OPEN);
                    return false;
                }

                if (!activeChar.isClanLeader()) {
                    activeChar.tell(MessageKey.ONLY_THE_CLAN_LEADER_MAY_ISSUE_COMMANDS);
                    return false;
                }

                final Door door = activeChar.getTarget().asDoor();
                if (door == null) {
                    activeChar.tell(MessageKey.INVALID_TARGET);
                    return false;
                }

                final Castle castle = CastleManager.getInstance()
                        .getCastleById(activeChar.getClan().getCastleId());
                if (castle == null) {
                    activeChar.tell(ScriptText.CLAN_WITHOUT_CASTLE);
                    return false;
                }

                if (castle.getSiege().isInProgress()) {
                    activeChar.tell(MessageKey.THE_CASTLE_GATES_CANNOT_BE_OPENED_AND_CLOSED_DURING_A_SIEGE);
                    return false;
                }

                if (castle.checkIfInZone(door.getX(), door.getY(), door.getZ())) {
                    activeChar.tell(MessageKey.THE_GATE_IS_BEING_OPENED);
                    Doors.open(door);
                }
                break;
            }
            case "closedoors": {
                if (!params.equals("castle")) {
                    activeChar.tell(ScriptText.ONLY_CASTLE_DOORS_CLOSE);
                    return false;
                }

                if (!activeChar.isClanLeader()) {
                    activeChar.tell(MessageKey.ONLY_THE_CLAN_LEADER_MAY_ISSUE_COMMANDS);
                    return false;
                }

                final Door door = activeChar.getTarget().asDoor();
                if (door == null) {
                    activeChar.tell(MessageKey.INVALID_TARGET);
                    return false;
                }

                final Castle castle = CastleManager.getInstance()
                        .getCastleById(activeChar.getClan().getCastleId());
                if (castle == null) {
                    activeChar.tell(ScriptText.CLAN_WITHOUT_CASTLE);
                    return false;
                }

                if (castle.getSiege().isInProgress()) {
                    activeChar.tell(MessageKey.THE_CASTLE_GATES_CANNOT_BE_OPENED_AND_CLOSED_DURING_A_SIEGE);
                    return false;
                }

                if (castle.checkIfInZone(door.getX(), door.getY(), door.getZ())) {
                    activeChar.tell(ScriptText.GATE_CLOSING);
                    Doors.close(door);
                }
                break;
            }
            case "ridewyvern": {
                if (activeChar.isClanLeader() && (activeChar.getClan().getCastleId() > 0)) {
                    Mounts.mount(activeChar, 12621, true);
                }
                break;
            }
        }

        return true;
    }

    @Override
    public String[] getCommandList() {
        return VOICED_COMMANDS;
    }
}
