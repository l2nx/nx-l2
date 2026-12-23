/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import org.springframework.stereotype.Component;

@Component
public class Death {
    /** @param killer {@code null} when nobody gets the credit */
    public void kill(Npc npc, Creature killer) {
        npc.doDie(killer);
    }
}
