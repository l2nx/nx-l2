/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.olympiad;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.olympiad.Olympiad;
import org.springframework.stereotype.Service;

/** What the Olympiad has written down of a noble in the period that runs. */
@Service
public class OlympiadRecords {
    public int defeatsOf(Player player) {
        return Olympiad.getInstance().getCompetitionLost(player.getObjectId());
    }
}
