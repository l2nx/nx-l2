/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.entity.PlayerLifecycle;
import app.l2nx.highfive.entity.actor.Player;
import org.springframework.stereotype.Component;

@Component
class PlayerLives implements PlayerLifecycle {
    @Override
    public void entered(Player player) {
        Lives.begin(player);
    }

    @Override
    public void leaving(Player player) {
        Lives.end(player);
    }
}
