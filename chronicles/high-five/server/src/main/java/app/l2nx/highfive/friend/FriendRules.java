/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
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
package app.l2nx.highfive.friend;

import app.l2nx.highfive.block.BlockLists;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.olympiad.OlympiadMatches;

/** Who may become friends. Asked for the invitation and again for the answer. */
public final class FriendRules {
    /** The most names the list of the client holds. */
    private static final int MOST_FRIENDS = 128;

    private FriendRules() {}

    /** @return what the player is told when the two may not become friends, {@code null} when they may */
    public static MessageShown refusal(Player player, Player friend) {
        if (OlympiadMatches.isInArena(player) || OlympiadMatches.isInArena(friend)) {
            return MessageShown.of(
                    MessageKey.A_USER_CURRENTLY_PARTICIPATING_IN_THE_OLYMPIAD_CANNOT_SEND_PARTY_AND_FRIEND_INVITATIONS);
        }
        if (BlockLists.isBlocked(player, friend)) {
            return MessageShown.builder(MessageKey.YOU_HAVE_BLOCKED_C1)
                    .text(friend.getName())
                    .build();
        }
        if (FriendLists.isFriend(player, friend.getObjectId())) {
            return MessageShown.of(MessageKey.THIS_PLAYER_IS_ALREADY_REGISTERED_ON_YOUR_FRIENDS_LIST);
        }
        // Their own full list is told first.
        if (FriendLists.count(player) >= MOST_FRIENDS) {
            return MessageShown.of(MessageKey.YOU_CAN_ONLY_ENTER_UP_128_NAMES_IN_YOUR_FRIENDS_LIST);
        }
        return FriendLists.count(friend) >= MOST_FRIENDS
                ? MessageShown.of(
                        MessageKey
                                .THE_FRIEND_S_LIST_OF_THE_PERSON_YOU_ARE_TRYING_TO_ADD_IS_FULL_SO_REGISTRATION_IS_NOT_POSSIBLE)
                : null;
    }
}
