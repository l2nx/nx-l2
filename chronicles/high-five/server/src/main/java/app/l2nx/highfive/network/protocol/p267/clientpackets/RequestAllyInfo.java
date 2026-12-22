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

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.ClanInfo;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AllianceInfo;

/**
 * @version $Revision: 1479 $ $Date: 2005-11-09 00:47:42 +0100 (mer., 09 nov. 2005) $
 */
public class RequestAllyInfo extends ClientPacket {
    @Override
    protected void readImpl() {}

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        MessageShownBuilder sm;
        final int allianceId = player.getAllyId();
        if (allianceId > 0) {
            final AllianceInfo ai = new AllianceInfo(allianceId);
            player.sendPacket(ai);

            // send for player
            sm = MessageShown.builder(MessageKey.ALLIANCE_INFORMATION);
            player.tell(sm.build());

            sm = MessageShown.builder(MessageKey.ALLIANCE_NAME_S1);
            sm.text(ai.getName());
            player.tell(sm.build());

            sm = MessageShown.builder(MessageKey.ALLIANCE_LEADER_S2_OF_S1);
            sm.text(ai.getLeaderC());
            sm.text(ai.getLeaderP());
            player.tell(sm.build());

            sm = MessageShown.builder(MessageKey.CONNECTION_S1_TOTAL_S2);
            sm.number(ai.getOnline());
            sm.number(ai.getTotal());
            player.tell(sm.build());

            sm = MessageShown.builder(MessageKey.AFFILIATED_CLANS_TOTAL_S1_CLAN_S);
            sm.number(ai.getAllies().length);
            player.tell(sm.build());

            sm = MessageShown.builder(MessageKey.CLAN_INFORMATION);
            for (ClanInfo aci : ai.getAllies()) {
                player.tell(sm.build());

                sm = MessageShown.builder(MessageKey.CLAN_NAME_S1);
                sm.text(aci.getClan().getName());
                player.tell(sm.build());

                sm = MessageShown.builder(MessageKey.CLAN_LEADER_S1);
                sm.text(aci.getClan().getLeaderName());
                player.tell(sm.build());

                sm = MessageShown.builder(MessageKey.CLAN_LEVEL_S1);
                sm.number(aci.getClan().getLevel());
                player.tell(sm.build());

                sm = MessageShown.builder(MessageKey.CONNECTION_S1_TOTAL_S2);
                sm.number(aci.getOnline());
                sm.number(aci.getTotal());
                player.tell(sm.build());

                sm = MessageShown.builder(MessageKey.EMPTY_4);
            }

            sm = MessageShown.builder(MessageKey.EMPTY_5);
            player.tell(sm.build());
        } else {
            player.tell(MessageKey.YOU_ARE_NOT_CURRENTLY_ALLIED_WITH_ANY_CLANS);
        }
    }
}
