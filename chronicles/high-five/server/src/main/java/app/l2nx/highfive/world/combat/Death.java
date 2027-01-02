/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.combat;

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.combat.SceneProtection;
import app.l2nx.highfive.combat.Unkillable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Playable;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.Monsters;
import app.l2nx.highfive.taskmanagers.DecayTaskManager;
import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
public class Death {
    /** @param killer {@code null} when nobody gets the credit */
    public void kill(Creature creature, Creature killer) {
        creature.doDie(killer);
    }

    /** The body of a dead NPC stays until the script takes it away. */
    public void keepTheBody(Npc npc) {
        DecayTaskManager.getInstance().cancel(npc);
    }

    /**
     * Takes HP as a blow does, and may kill.
     *
     * @param by {@code null} when nobody gets the credit
     */
    public void wound(Creature creature, double hp, Creature by) {
        creature.reduceCurrentHp(hp, by, null);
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

    /** For a scene: nothing hurts the player, or the summon, until {@link #unprotect} or until they leave the game. */
    public void protect(Playable playable) {
        SceneProtection.begin(playable);
    }

    public void unprotect(Playable playable) {
        SceneProtection.end(playable);
    }

    /** Blows wound the NPC, and others may heal it, but none kills it; under {@link #prevent} no blow does anything. */
    public void survive(Npc npc) {
        Unkillable.begin(npc);
    }

    /**
     * The NPC lies there as if dead until {@link #getUp} or {@link #killFallen}: nobody gets anything for it, no script hears of a death,
     * and the body stays. Nothing for one that is dead.
     */
    public void fall(Npc npc) {
        if (npc.isDead()) {
            return;
        }
        Health.setHp(npc, 0);
        npc.vitals().setDead(true);
        npc.abortCast();
        npc.setTarget(null);
        npc.stopMove(null);
        npc.getStatus().stopHpMpRegeneration();
        npc.stopAllEffectsExceptThoseThatLastThroughDeath();
        npc.broadcastStatusUpdate();
        npc.getAI().notifyActionDeath();
    }

    /** One that has fallen lives again. */
    public void getUp(Npc npc, double hp) {
        npc.doRevive();
        Health.setHp(npc, hp);
    }

    /** The real death of one that has fallen. */
    public void killFallen(Npc npc, Creature killer) {
        npc.vitals().setDead(false);
        npc.doDie(killer);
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
