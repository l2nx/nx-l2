/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.ai;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import org.springframework.stereotype.Component;

@Component
public class NpcAi {
    /** @param hate how much damage by others it takes to draw the NPC off */
    public void attack(Npc npc, Creature target, int hate) {
        Quest.addAttackDesire(npc, target, hate);
    }

    /** The NPC does nothing by itself any more: neither fights nor walks home. */
    public void pause(Npc npc) {
        npc.disableCoreAI(true);
    }

    public void resume(Npc npc) {
        npc.disableCoreAI(false);
    }

    public void letWander(Npc npc, boolean wanders) {
        npc.setRandomWalking(wanders);
    }

    /** However far a fight led it from its spawn. */
    public void neverReturn(Npc npc) {
        npc.asAttackable().setCanReturnToSpawnPoint(false);
    }

    public void castOnSelf(Npc npc, SkillHolder skill) {
        npc.getAI().setIntentionCast(skill.getSkill(), npc);
    }

    /** As soon as the NPC is free to; {@code Casting} casts at once. */
    public void cast(Npc npc, Creature target, SkillHolder skill, int hate) {
        Quest.addSkillCastDesire(npc, target, skill.getSkill(), hate);
    }
}
