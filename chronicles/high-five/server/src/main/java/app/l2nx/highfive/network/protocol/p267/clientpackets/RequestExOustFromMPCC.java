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

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;

/**
 * D0 0F 00 5A 00 77 00 65 00 72 00 67 00 00 00
 * @author -Wooden-
 */
public class RequestExOustFromMPCC extends ClientPacket {
    private String name;

    @Override
    protected void readImpl() {
        name = readString();
    }

    @Override
    protected void runImpl() {
        final Player target = World.getPlayer(name);
        final Player player = getPlayer();
        final Party party = player.getParty();
        if ((target != null)
                && target.isInParty()
                && (party != null)
                && party.isInCommandChannel()
                && target.getParty().isInCommandChannel()
                && party.getCommandChannel().getLeader().equals(player)
                && party.getCommandChannel().equals(target.getParty().getCommandChannel())) {
            if (player.equals(target)) {
                return;
            }

            target.getParty().getCommandChannel().removeParty(target.getParty());

            MessageShownBuilder sm = MessageShown.builder(MessageKey.YOU_WERE_DISMISSED_FROM_THE_COMMAND_CHANNEL);
            target.getParty().tell(sm.build());

            // Check if CC has not been canceled.
            if (party.isInCommandChannel()) {
                sm = MessageShown.builder(MessageKey.C1_S_PARTY_HAS_BEEN_DISMISSED_FROM_THE_COMMAND_CHANNEL);
                sm.text(target.getParty().getLeader().getName());
                party.getCommandChannel().tell(sm.build());
            }
        } else {
            player.tell(MessageKey.YOUR_TARGET_CANNOT_BE_FOUND);
        }
    }
}
