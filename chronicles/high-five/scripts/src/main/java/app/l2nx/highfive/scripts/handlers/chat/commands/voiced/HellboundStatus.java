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
package app.l2nx.highfive.scripts.handlers.chat.commands.voiced;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IVoicedCommandHandler;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.scripts.ScriptText;

/**
 * Hellbound voiced command.
 * @author DS
 */
public class HellboundStatus implements IVoicedCommandHandler {
    private static final Hellbound HELLBOUND = new Hellbound();

    private static final String[] VOICED_COMMANDS = {"hellbound"};

    @Override
    public boolean onCommand(String command, Player activeChar, String params) {
        if (HELLBOUND.isLocked()) {
            activeChar.tell(ScriptText.HELLBOUND_LOCKED);
            return true;
        }

        final int maxTrust = HELLBOUND.mostTrust();
        final ServerTextShown.ServerTextShownBuilder text = ServerTextShown.builder(
                        maxTrust > 0 ? ScriptText.HELLBOUND_LEVEL_OF : ScriptText.HELLBOUND_LEVEL)
                .number(HELLBOUND.level())
                .number(HELLBOUND.trust());
        if (maxTrust > 0) {
            text.number(maxTrust);
        }
        activeChar.tell(text.build());
        return true;
    }

    @Override
    public String[] getCommandList() {
        return VOICED_COMMANDS;
    }
}
