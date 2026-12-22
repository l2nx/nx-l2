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

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.vitality.Recommendations;

public class RequestVoteNew extends ClientPacket {
    private int targetId;

    @Override
    protected void readImpl() {
        targetId = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        final WorldObject object = player.getTarget();
        if (!(object instanceof Player target)) {
            if (object == null) {
                player.tell(MessageKey.SELECT_TARGET);
            } else {
                player.tell(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
            }
            return;
        }

        if (target.getObjectId() != targetId) {
            return;
        }

        if (target == player) {
            player.tell(MessageKey.YOU_CANNOT_RECOMMEND_YOURSELF);
            return;
        }

        if (Recommendations.leftToGive(player) <= 0) {
            player.tell(MessageKey.YOU_ARE_OUT_OF_RECOMMENDATIONS_TRY_AGAIN_LATER);
            return;
        }

        if (Recommendations.receivedBy(target) >= Recommendations.MAX_RECEIVED) {
            player.tell(MessageKey.YOUR_SELECTED_TARGET_CAN_NO_LONGER_RECEIVE_A_RECOMMENDATION);
            return;
        }

        Recommendations.recommend(player, target);

        MessageShownBuilder sm =
                MessageShown.builder(MessageKey.YOU_HAVE_RECOMMENDED_C1_YOU_HAVE_S2_RECOMMENDATIONS_LEFT);
        sm.player(target.getAppearance().getVisibleName());
        sm.number(Recommendations.leftToGive(player));
        player.tell(sm.build());

        sm = MessageShown.builder(MessageKey.YOU_HAVE_BEEN_RECOMMENDED_BY_C1);
        sm.player(player.getAppearance().getVisibleName());
        target.tell(sm.build());

        target.broadcastUserInfo();

        if (PlayerConfig.NEVIT_ENABLED) {
            Recommendations.show(player);
            Recommendations.show(target);
        }
    }
}
