/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.RankChanges;
import org.springframework.stereotype.Component;

/** Makes a character a noble, with the skills of one. */
@Component
public class Nobility {
    public void grant(Player player) {
        RankChanges.setNoble(player, true);
        player.updateUserInfo();
    }
}
