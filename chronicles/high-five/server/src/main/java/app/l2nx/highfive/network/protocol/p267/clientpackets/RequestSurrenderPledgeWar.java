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

import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class RequestSurrenderPledgeWar extends ClientPacket {
    private String pledgeName;

    @Override
    protected void readImpl() {
        pledgeName = readString();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        final Clan playerClan = player.getClan();
        if (playerClan == null) {
            return;
        }

        if (!player.hasAccess(ClanAccess.WAR_DECLARATION)) {
            player.sendPacket(SystemMessageId.YOU_ARE_NOT_AUTHORIZED_TO_DO_THAT);
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        final Clan clan = ClanTable.getInstance().getClanByName(pledgeName);
        if (clan == null) {
            player.sendMessage("No such clan.");
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        log.info("RequestSurrenderPledgeWar by {} with {}", player.getClan().getName(), pledgeName);
        if (!playerClan.isAtWarWith(clan.getId())) {
            player.sendMessage("You aren't at war with this clan.");
            player.sendPacket(ActionFailed.STATIC_PACKET);
            return;
        }

        final SystemMessage msg = new SystemMessage(SystemMessageId.YOU_HAVE_SURRENDERED_TO_THE_S1_CLAN);
        msg.addString(pledgeName);
        player.sendPacket(msg);
        ClanTable.getInstance().deleteClanWars(playerClan.getId(), clan.getId());

        // Zoey76: TODO: Implement or cleanup.
        // Player leader = World.getPlayer(clan.getLeaderName());
        // if ((leader != null) && (leader.isOnline() == 0))
        // {
        // player.sendMessage("Clan leader isn't online.");
        // player.sendPacket(ActionFailed.STATIC_PACKET);
        // return;
        // }
        //
        // if (leader.isTransactionInProgress())
        // {
        // SystemMessage sm = new SystemMessage(SystemMessageId.S1_IS_BUSY_TRY_LATER);
        // sm.addString(leader.getName());
        // player.sendPacket(sm);
        // return;
        // }
        //
        // leader.setTransactionRequester(player);
        // player.setTransactionRequester(leader);
        // leader.sendPacket(new SurrenderPledgeWar(_clan.getName(), player.getName()));
    }
}
