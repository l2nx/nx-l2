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
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.handler.IUserCommandHandler;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.message.view.ServerTextShown;
import app.l2nx.highfive.scripts.ScriptText;

/**
 * Party Info user command.
 * @author Tempy
 */
public class PartyInfo implements IUserCommandHandler {
    private static final int[] COMMAND_IDS = {81};

    @Override
    public boolean onCommand(int id, Player player) {
        if (id != COMMAND_IDS[0]) {
            return false;
        }

        player.tell(MessageKey.PARTY_INFORMATION);
        if (player.isInParty()) {
            final Party party = player.getParty();
            switch (party.getDistributionType()) {
                case FINDERS_KEEPERS: {
                    player.tell(MessageKey.LOOTING_METHOD_FINDERS_KEEPERS);
                    break;
                }
                case RANDOM: {
                    player.tell(MessageKey.LOOTING_METHOD_RANDOM);
                    break;
                }
                case RANDOM_INCLUDING_SPOIL: {
                    player.tell(MessageKey.LOOTING_METHOD_RANDOM_INCLUDING_SPOIL);
                    break;
                }
                case BY_TURN: {
                    player.tell(MessageKey.LOOTING_METHOD_BY_TURN);
                    break;
                }
                case BY_TURN_INCLUDING_SPOIL: {
                    player.tell(MessageKey.LOOTING_METHOD_BY_TURN_INCLUDING_SPOIL);
                    break;
                }
            }

            if (!party.isLeader(player)) {
                final MessageShownBuilder sm = MessageShown.builder(MessageKey.PARTY_LEADER_C1);
                sm.player(party.getLeader().getAppearance().getVisibleName());
                player.tell(sm.build());
            }

            player.tell(ServerTextShown.builder(ScriptText.PARTY_MEMBERS)
                    .number(party.getMemberCount())
                    .build()); // TODO: Custom?
        }

        player.tell(MessageKey.EMPTY_3);
        return true;
    }

    @Override
    public int[] getCommandList() {
        return COMMAND_IDS;
    }
}
