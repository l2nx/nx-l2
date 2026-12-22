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
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import app.l2nx.highfive.clan.AllianceInvitation;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AskJoinAlly;
import app.l2nx.highfive.request.PlayerRequests;

/**
 * @version $Revision: 1.3.4.2 $ $Date: 2005/03/27 15:29:30 $
 */
public class RequestJoinAlly extends ClientPacket {
    private int id;

    @Override
    protected void readImpl() {
        id = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        final Player ob = World.getPlayer(id);
        if (ob == null) {
            player.tell(MessageKey.YOU_HAVE_INVITED_THE_WRONG_TARGET);
            return;
        }

        if (player.getClan() == null) {
            player.tell(MessageKey.YOU_ARE_NOT_A_CLAN_MEMBER_AND_CANNOT_PERFORM_THIS_ACTION);
            return;
        }

        final Player target = ob;
        final Clan clan = player.getClan();
        if (!clan.checkAllyJoinCondition(player, target)) {
            return;
        }

        if (!PlayerRequests.ask(player, target, new AllianceInvitation())) {
            return;
        }

        final MessageShownBuilder sm = MessageShown.builder(MessageKey.S1_LEADER_S2_HAS_REQUESTED_AN_ALLIANCE);
        sm.text(player.getClan().getAllyName());
        sm.text(player.getName());
        target.tell(sm.build());
        target.sendPacket(new AskJoinAlly(player.getObjectId(), player.getClan().getAllyName()));
    }
}
