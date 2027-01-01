/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.trade.StoreObstacle;
import org.springframework.stereotype.Component;

@Component
class NoStoreInABlockCheckerMatch implements StoreObstacle {
    @Override
    public boolean isFighting(Player owner) {
        return BlockChecker.isPlaying(owner);
    }
}
