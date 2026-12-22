/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.casting;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import org.springframework.stereotype.Component;

@Component
public class Casting {
    /** Whether the skill is ready and the NPC can pay for it. */
    public boolean canCast(Npc npc, SkillHolder skill) {
        return npc.checkDoCastConditions(skill.getSkill());
    }

    /** The skill picks its targets itself. */
    public void cast(Npc npc, SkillHolder skill) {
        npc.doCast(skill.getSkill());
    }

    /** At once, whatever the NPC is doing. */
    public void cast(Npc npc, Creature target, SkillHolder skill) {
        npc.setTarget(target);
        npc.doCast(skill.getSkill());
    }
}
