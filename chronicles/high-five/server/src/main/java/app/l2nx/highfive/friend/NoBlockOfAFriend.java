/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.friend;

import app.l2nx.highfive.block.BlockObstacle;
import app.l2nx.highfive.entity.actor.Player;
import org.springframework.stereotype.Component;

@Component
class NoBlockOfAFriend implements BlockObstacle {
    @Override
    public boolean isFriend(Player player, int handle) {
        return FriendLists.isFriend(player, handle);
    }
}
