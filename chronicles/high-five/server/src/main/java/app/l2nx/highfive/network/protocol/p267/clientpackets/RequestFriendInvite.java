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

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.RequestKind;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.managers.CharacterRelationsManager;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.network.protocol.p267.serverpackets.FriendAddRequest;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SystemMessage;
import java.util.Optional;

public class RequestFriendInvite extends ClientPacket {
    private String name;

    @Override
    protected void readImpl() {
        name = readString();
    }

    @Override
    protected void runImpl() {
        final Player player = getPlayer();
        if (player == null) {
            return;
        }

        final Player friend = World.getPlayer(name);

        if ((friend == null) || !friend.isOnline() || friend.isInvisible()) {
            player.sendPacket(SystemMessageId.THE_USER_WHO_REQUESTED_TO_BECOME_FRIENDS_IS_NOT_FOUND_IN_THE_GAME);
            return;
        }

        if (friend == player) {
            player.sendPacket(SystemMessageId.YOU_CANNOT_ADD_YOURSELF_TO_YOUR_OWN_FRIEND_LIST);
            return;
        }

        if (player.isInOlympiadMode() || friend.isInOlympiadMode()) {
            player.sendPacket(
                    SystemMessageId
                            .A_USER_CURRENTLY_PARTICIPATING_IN_THE_OLYMPIAD_CANNOT_SEND_PARTY_AND_FRIEND_INVITATIONS);
            return;
        }

        if (BlockList.isBlocked(friend, player)) {
            player.sendMessage("You are in target's block list.");
            return;
        }

        SystemMessage sm;

        if (BlockList.isBlocked(player, friend)) {
            sm = new SystemMessage(SystemMessageId.YOU_HAVE_BLOCKED_C1);
            sm.addString(friend.getName());
            player.sendPacket(sm);
            return;
        }

        if (player.isFriend(friend.getObjectId())) {
            player.sendPacket(SystemMessageId.THIS_PLAYER_IS_ALREADY_REGISTERED_ON_YOUR_FRIENDS_LIST);
            return;
        }

        final Optional<SystemMessageId> limitRefusal =
                CharacterRelationsManager.getInstance().findFriendLimitRefusal(player, friend);
        if (limitRefusal.isPresent()) {
            player.sendPacket(limitRefusal.get());
            return;
        }

        if (friend.isProcessingRequest()) {
            sm = new SystemMessage(SystemMessageId.C1_IS_ON_ANOTHER_TASK_PLEASE_TRY_AGAIN_LATER);
            sm.addString(name);
            player.sendPacket(sm);
            return;
        }

        player.onTransactionRequest(friend, RequestKind.FRIEND);
        friend.sendPacket(new FriendAddRequest(player.getName()));
        sm = new SystemMessage(SystemMessageId.YOU_VE_REQUESTED_C1_TO_BE_ON_YOUR_FRIENDS_LIST);
        sm.addString(name);
        player.sendPacket(sm);
    }
}
