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
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.message.view.MessageShown.MessageShownBuilder;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExRotation;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.util.LocationUtil;

/**
 * @author JIV
 */
public class AnswerCoupleAction extends ClientPacket {
    private int objectId;
    private int actionId;
    private int answer;

    @Override
    protected void readImpl() {
        actionId = readInt();
        answer = readInt();
        objectId = readInt();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        final Player target = World.getPlayer(objectId);
        if ((player == null) || (target == null)) {
            return;
        }

        if ((target.getMultiSocialTarget() != player.getObjectId()) || (target.getMultiSociaAction() != actionId)) {
            return;
        }

        if (answer == 0) // cancel
        {
            target.tell(MessageKey.THE_COUPLE_ACTION_WAS_DENIED);
        } else if (answer == 1) // approve
        {
            final int distance = (int) player.calculateDistance2D(target);
            if ((distance > 125) || (distance < 15) || (player.getObjectId() == target.getObjectId())) {
                player.tell(
                        MessageKey
                                .THE_REQUEST_CANNOT_BE_COMPLETED_BECAUSE_THE_TARGET_DOES_NOT_MEET_LOCATION_REQUIREMENTS);
                target.tell(
                        MessageKey
                                .THE_REQUEST_CANNOT_BE_COMPLETED_BECAUSE_THE_TARGET_DOES_NOT_MEET_LOCATION_REQUIREMENTS);
                return;
            }

            int heading = LocationUtil.calculateHeadingFrom(player, target);
            player.broadcastPacket(new ExRotation(player.getObjectId(), heading));
            player.setHeading(heading);
            heading = LocationUtil.calculateHeadingFrom(target, player);
            target.setHeading(heading);
            target.broadcastPacket(new ExRotation(target.getObjectId(), heading));
            Replication.emit(player, GestureShown.of(player, actionId));
            Replication.emit(target, GestureShown.of(target, actionId));
        } else if (answer == -1) // refused
        {
            final MessageShownBuilder sm = MessageShown.builder(
                    MessageKey.C1_IS_SET_TO_REFUSE_COUPLE_ACTIONS_AND_CANNOT_BE_REQUESTED_FOR_A_COUPLE_ACTION);
            sm.player(player.getAppearance().getVisibleName());
            target.tell(sm.build());
        }

        target.setMultiSocialAction(0, 0);
    }
}
