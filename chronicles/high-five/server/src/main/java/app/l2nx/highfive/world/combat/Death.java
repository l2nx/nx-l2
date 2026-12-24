/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.script.Lives;
import org.springframework.stereotype.Component;

@Component
public class Death {
    /** @param killer {@code null} when nobody gets the credit */
    public void kill(Npc npc, Creature killer) {
        npc.doDie(killer);
    }

    /** Nothing hurts the NPC until {@link #allow}; a respawn begins without that. */
    public void prevent(Npc npc) {
        if (!npc.isInvul()) {
            npc.setInvul(true);
            Lives.whenOver(npc, () -> allow(npc));
        }
    }

    public void allow(Npc npc) {
        npc.setInvul(false);
    }

    /** Nobody gets the credit. In portions, since everybody around sees each of them fall. */
    public void killEach(Iterable<? extends Npc> npcs) {
        for (Npc npc : npcs) {
            MassWork.run(MassWork.Kind.HIT, () -> {
                if (!npc.isDead()) {
                    npc.doDie(null);
                }
            });
        }
    }
}
