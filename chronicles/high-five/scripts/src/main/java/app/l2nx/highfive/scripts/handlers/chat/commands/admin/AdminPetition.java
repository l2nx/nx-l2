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

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IAdminCommandHandler;
import app.l2nx.highfive.managers.PetitionManager;
import app.l2nx.highfive.message.MessageKey;

/**
 * This class handles commands for GMs to respond to petitions.
 * @author Tempy
 */
public class AdminPetition implements IAdminCommandHandler {
    private static final String[] ADMIN_COMMANDS = {
        "admin_view_petitions",
        "admin_view_petition",
        "admin_accept_petition",
        "admin_reject_petition",
        "admin_reset_petitions",
        "admin_force_peti"
    };

    @Override
    public boolean onCommand(String command, Player activeChar) {
        int petitionId = -1;

        try {
            petitionId = Integer.parseInt(command.split(" ")[1]);
        } catch (Exception e) {
            // Managed above?
        }

        if (command.equals("admin_view_petitions")) {
            PetitionManager.getInstance().sendPendingPetitionList(activeChar);
        } else if (command.startsWith("admin_view_petition")) {
            PetitionManager.getInstance().viewPetition(activeChar, petitionId);
        } else if (command.startsWith("admin_accept_petition")) {
            if (PetitionManager.getInstance().isPlayerInConsultation(activeChar)) {
                activeChar.tell(MessageKey.YOU_MAY_ONLY_SUBMIT_ONE_PETITION_ACTIVE_AT_A_TIME);
                return true;
            }

            if (PetitionManager.getInstance().isPetitionInProcess(petitionId)) {
                activeChar.tell(MessageKey.YOUR_PETITION_IS_BEING_PROCESSED);
                return true;
            }

            if (!PetitionManager.getInstance().acceptPetition(activeChar, petitionId)) {
                activeChar.sendSysMessage("The petition is gone, or its player talks in another one.");
            }
        } else if (command.startsWith("admin_reject_petition")) {
            if (!PetitionManager.getInstance().rejectPetition(activeChar, petitionId)) {
                activeChar.tell(MessageKey.FAILED_TO_CANCEL_PETITION_PLEASE_TRY_AGAIN_LATER);
            }

            PetitionManager.getInstance().sendPendingPetitionList(activeChar);
        } else if (command.equals("admin_reset_petitions")) {
            if (PetitionManager.getInstance().isPetitionInProcess()) {
                activeChar.tell(MessageKey.YOUR_PETITION_IS_BEING_PROCESSED);
                return false;
            }

            PetitionManager.getInstance().clearPendingPetitions();
            PetitionManager.getInstance().sendPendingPetitionList(activeChar);
        } else if (command.startsWith("admin_force_peti")) {
            try {
                final WorldObject targetChar = activeChar.getTarget();
                if ((targetChar == null) || !targetChar.isPlayer()) {
                    activeChar.tell(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
                    return false;
                }

                final Player targetPlayer = targetChar.asPlayer();
                if (PetitionManager.getInstance().isPlayerInConsultation(activeChar)
                        || PetitionManager.getInstance().isPlayerInConsultation(targetPlayer)) {
                    activeChar.sendSysMessage("You or your target already talk in a petition.");
                    return false;
                }

                final String val = command.substring(15);
                petitionId = PetitionManager.getInstance().submitPetition(targetPlayer, val, 9);
                PetitionManager.getInstance().acceptPetition(activeChar, petitionId);
            } catch (StringIndexOutOfBoundsException e) {
                activeChar.sendSysMessage("Usage: //force_peti text");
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
