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
package app.l2nx.highfive.scripts.handlers.chat.commands.user;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IUserCommandHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import java.util.Calendar;

/**
 * My Birthday user command.
 * @author JIV
 */
public class MyBirthday implements IUserCommandHandler {
    private static final int[] COMMAND_IDS = {126};

    @Override
    public boolean onCommand(int id, Player player) {
        if (id != COMMAND_IDS[0]) {
            return false;
        }

        final Calendar date = player.getCreateDate();
        final MessageShownBuilder sm = MessageShown.builder(MessageKey.C1_S_BIRTHDAY_IS_S3_S4_S2);
        sm.player(player.getAppearance().getVisibleName());
        sm.text(Integer.toString(date.get(Calendar.YEAR)));
        sm.text(Integer.toString(date.get(Calendar.MONTH) + 1));
        sm.text(Integer.toString(date.get(Calendar.DATE)));

        player.tell(sm.build());
        return true;
    }

    @Override
    public int[] getCommandList() {
        return COMMAND_IDS;
    }
}
