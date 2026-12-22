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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.CommandChannel;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.party.CommandChannelInvitation;
import app.l2nx.highfive.party.CommandChannelRules;
import app.l2nx.highfive.request.PlayerRequests;
import app.l2nx.highfive.request.ReceivedRequest;

/**
 * format: (ch) d
 * @author -Wooden-
 */
public class RequestExAcceptJoinMPCC extends ClientPacket {
    private int response;

    @Override
    protected void readImpl() {
        response = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player != null) {
            final ReceivedRequest<CommandChannelInvitation> received =
                    PlayerRequests.take(player, CommandChannelInvitation.class, response == 1);
            MessageShownBuilder sm;
            if (received == null) {
                return;
            }

            final Player requestor = received.from();

            if ((response == 1) && !CommandChannelRules.mayJoin(requestor, player)) {
                requestor.tell(ServerText.COMMAND_CHANNEL_DECLINED);
                player.tell(ServerText.INVITATION_NO_LONGER_VALID);
                return;
            }

            if (response == 1) {
                boolean newCc = false;
                if (!requestor.getParty().isInCommandChannel()) {
                    new CommandChannel(requestor); // Create new CC
                    sm = MessageShown.builder(MessageKey.THE_COMMAND_CHANNEL_HAS_BEEN_FORMED);
                    requestor.tell(sm.build());
                    newCc = true;
                }

                requestor.getParty().getCommandChannel().addParty(player.getParty());
                if (!newCc) {
                    sm = MessageShown.builder(MessageKey.YOU_HAVE_JOINED_THE_COMMAND_CHANNEL);
                    player.tell(sm.build());
                }
            } else {
                requestor.tell(ServerText.COMMAND_CHANNEL_DECLINED);
            }
        }
    }
}
