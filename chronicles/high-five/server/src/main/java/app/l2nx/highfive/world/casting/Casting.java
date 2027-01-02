/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.casting;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.transform.Transformations;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.mechanics.skill.enums.SkillFinishType;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.skill.Casts;
import app.l2nx.highfive.skill.Cooldowns;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
public class Casting {
    private static final int LOOK_MILLIS = 6_000;

    /** Whether the skill is ready and the NPC can pay for it. */
    public boolean canCast(Npc npc, SkillHolder skill) {
        return npc.checkDoCastConditions(skill.getSkill());
    }

    /** The skill picks its targets itself. {@code false} when the cast does not begin. */
    public boolean cast(Npc npc, SkillHolder skill) {
        return Casts.start(npc, skill.getSkill(), false);
    }

    /** At once, whatever the NPC is doing. */
    public void cast(Npc npc, Creature target, SkillHolder skill) {
        npc.setTarget(target);
        npc.doCast(skill.getSkill());
    }

    /** Beside whatever else it is casting. The skill picks its targets itself. */
    public void castBeside(Npc npc, SkillHolder skill) {
        npc.doSimultaneousCast(skill.getSkill());
    }

    public void castBeside(Npc npc, Creature target, SkillHolder skill) {
        npc.setTarget(target);
        castBeside(npc, skill);
    }

    public boolean isCasting(Npc npc, SkillHolder skill) {
        return Casts.skillsOf(npc).stream().anyMatch(running -> running.getId() == skill.getSkillId());
    }

    /** The player casts it as if they had it, at the cost it has. */
    public void castThemselves(Player player, SkillHolder skill) {
        player.doCast(skill.getSkill());
    }

    public void castThemselvesBeside(Player player, SkillHolder skill) {
        player.doSimultaneousCast(skill.getSkill());
    }

    /** What the skill does to the target is over, whoever has cast it. */
    public void end(Creature target, SkillHolder skill) {
        target.stopSkillEffects(SkillFinishType.REMOVED, skill.getSkillId());
    }

    /** Whatever of this kind is on the target is over: effects of one kind never stand beside each other. */
    public void endKind(Creature target, AbnormalType kind) {
        target.getEffectList().stopSkillEffects(SkillFinishType.REMOVED, kind);
    }

    /** The NPC does not cast it for so long, or until {@link #makeReady}. */
    public void holdBack(Npc npc, SkillHolder skill, Duration time) {
        Cooldowns.holdBack(npc, skill.getSkill(), time.toMillis());
    }

    /** Whatever kept the skill from being ready. */
    public void makeReady(Npc npc, SkillHolder skill) {
        Cooldowns.end(npc, skill.getSkill());
    }

    /** What the skill does to the target, at once and without a look: nothing is cast. */
    public void strike(Creature caster, Creature target, SkillHolder skill) {
        skill.getSkill().applyEffects(caster, target);
    }

    /** As {@link #strike(Creature, Creature, SkillHolder)}, for so long instead of the time of the skill. */
    public void strike(Creature caster, Creature target, SkillHolder skill, Duration time) {
        skill.getSkill().applyEffects(caster, target, true, (int) time.toSeconds());
    }

    /** @return the level of the skill whose effects the target is under, 0 for none */
    public int levelOn(Creature target, int skillId) {
        final BuffInfo effects = target.getEffectList().getBuffInfoBySkillId(skillId);
        return effects == null ? 0 : effects.getSkill().getLevel();
    }

    /** Only the look of a skill, on the NPC and on the player: nothing is cast. */
    public void show(Npc npc, Player player, int skillId) {
        Replication.emit(player, SkillAnimationPlayed.of(player, skillId, 1, LOOK_MILLIS));
        Replication.emit(player, SkillAnimationPlayed.of(npc, skillId, 1, LOOK_MILLIS));
    }

    /** Every other effect of the player stays. */
    public void endTransformation(Player player) {
        Transformations.end(player);
    }

    /** What the skill does to each of them, with nobody who casts it. In portions: a whole crowd may stand there. */
    public void strikeEach(Iterable<? extends Creature> targets, SkillHolder skill) {
        for (Creature target : targets) {
            MassWork.run(MassWork.Kind.HIT, target instanceof Player player ? player : null, () -> {
                if (!target.isDead()) {
                    skill.getSkill().applyEffects(target, target);
                }
            });
        }
    }
}
