/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.loot;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import org.springframework.stereotype.Component;

/** What an NPC of a script throws down alive, beside the drop of its template. */
@Component
public class Drops {
    /** @param looter has it for itself and its party a while, {@code null} for everybody at once */
    public void drop(Npc npc, Creature looter, int itemId, long count) {
        GroundItems.drop(npc, looter, itemId, count);
    }
}
