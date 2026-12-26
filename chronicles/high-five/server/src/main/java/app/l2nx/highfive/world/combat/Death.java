/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import app.l2nx.highfive.combat.SceneProtection;
import app.l2nx.highfive.combat.Unkillable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Monsters;
import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
public class Death {
    /** @param killer {@code null} when nobody gets the credit */
    public void kill(Npc npc, Creature killer) {
        npc.doDie(killer);
    }

    /**
     * Takes HP as a blow does, and may kill.
     *
     * @param by {@code null} when nobody gets the credit
     */
    public void wound(Npc npc, double hp, Creature by) {
        npc.reduceCurrentHp(hp, by, null);
    }

    /** Scripts hear of a kill of this NPC so long after its death, and not after the usual while. */
    public void tellOfTheKillAfter(Npc npc, Duration delay) {
        Monsters.needed(npc, npc.asAttackable()).setOnKillDelay((int) delay.toMillis());
    }

    /** Nothing hurts the NPC until {@link #allow}; under {@link #survive} it is wounded. A respawn begins without that. */
    public void prevent(Npc npc) {
        if (!npc.isInvul()) {
            npc.setInvul(true);
            Lives.whenOver(npc, () -> allow(npc));
        }
    }

    public void allow(Npc npc) {
        npc.setInvul(false);
    }

    /** For a scene: nothing hurts the player until {@link #unprotect} or until they leave the game. */
    public void protect(Player player) {
        SceneProtection.begin(player);
    }

    public void unprotect(Player player) {
        SceneProtection.end(player);
    }

    /** Blows wound the NPC, and others may heal it, but none kills it; under {@link #prevent} no blow does anything. */
    public void survive(Npc npc) {
        Unkillable.begin(npc);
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
