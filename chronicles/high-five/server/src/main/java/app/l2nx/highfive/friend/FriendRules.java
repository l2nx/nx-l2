/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.friend;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.BlockList;
import app.l2nx.highfive.managers.CharacterRelationsManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;

/** Who may become friends. Asked for the invitation and again for the answer. */
public final class FriendRules {
    private FriendRules() {}

    /** @return for the player, {@code null} when nothing on their side stands against it */
    public static MessageShown refusal(Player player, Player friend) {
        if (player.isInOlympiadMode() || friend.isInOlympiadMode()) {
            return MessageShown.of(
                    MessageKey.A_USER_CURRENTLY_PARTICIPATING_IN_THE_OLYMPIAD_CANNOT_SEND_PARTY_AND_FRIEND_INVITATIONS);
        }
        if (BlockList.isBlocked(player, friend)) {
            return MessageShown.builder(MessageKey.YOU_HAVE_BLOCKED_C1)
                    .text(friend.getName())
                    .build();
        }
        if (player.isFriend(friend.getObjectId())) {
            return MessageShown.of(MessageKey.THIS_PLAYER_IS_ALREADY_REGISTERED_ON_YOUR_FRIENDS_LIST);
        }
        return CharacterRelationsManager.getInstance()
                .findFriendLimitRefusal(player, friend)
                .map(MessageShown::of)
                .orElse(null);
    }
}
