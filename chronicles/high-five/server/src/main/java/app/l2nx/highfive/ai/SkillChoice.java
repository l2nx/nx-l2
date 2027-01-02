/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 *
 * Copyright (c) 2013 L2jMobius
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR
 * IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
 */
package app.l2nx.highfive.ai;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.enums.npc.AISkillScope;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.mechanics.skill.AbnormalType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;

/** What a monster casts in a turn, and on whom. Every answer is {@code null} when it casts nothing. */
@RequiredArgsConstructor
final class SkillChoice {
    private static final int SHORT_RANGE = 150;
    private static final int LAST_STAND_PERCENT = 30;
    private static final int PARAMETERIZED_SLOTS = 6;
    private static final int PROBABILITY_SCALE = 10_000;

    private final Attackable npc;

    sealed interface Order {}

    record Cast(Skill skill, WorldObject target) implements Order {}

    /** The one to help is out of reach: walk up to this distance first. */
    record Approach(Creature target, int distance) implements Order {}

    /** Near its death it blows itself up. A blast that is cast on the enemy, from up to 900, waits until they touch. */
    Cast lastStand(Creature enemy) {
        if (uses(AISkillScope.SUICIDE).isEmpty()
                || ((int) lifePercent(npc) >= LAST_STAND_PERCENT)
                || !npc.hasSkillChance()) {
            return null;
        }

        final Cast cast = firstReaching(enemy, AISkillScope.SUICIDE);
        return (cast != null) && LocationUtil.checkIfInRange(cast.skill().getAffectRange(), npc, enemy, false)
                ? cast
                : null;
    }

    Order inFight(Creature enemy) {
        if (!uses(AISkillScope.GENERAL).isEmpty()) {
            final Order help = heal();
            if (help != null) {
                return help;
            }
            final Order raising = raise();
            if (raising != null) {
                return raising;
            }
        }

        final Cast near = oneOf(npc.getShortRangeSkills(), enemy, SHORT_RANGE);
        return near != null ? near : oneOf(npc.getLongRangeSkills(), enemy, Integer.MAX_VALUE);
    }

    /** For a monster that cannot walk. One number decides, so the later uses include the chances of the earlier. */
    Cast whenRooted(Creature enemy) {
        final int roll = roll(100);
        Cast cast = (roll < 15) && !enemy.isImmobilized() ? firstReaching(enemy, AISkillScope.IMMOBILIZE) : null;
        if ((cast == null) && (roll < 20)) {
            cast = firstReaching(enemy, AISkillScope.COT);
        }
        if ((cast == null) && (roll < 30)) {
            cast = firstReaching(enemy, AISkillScope.DEBUFF);
        }
        if ((cast == null) && (roll < 40)) {
            cast = firstReaching(enemy, AISkillScope.NEGATIVE);
        }
        if (cast == null) {
            cast = firstReaching(enemy, AISkillScope.ATTACK);
        }
        return cast != null ? cast : firstReaching(enemy, AISkillScope.UNIVERSAL);
    }

    /** What it casts on itself in peace. */
    Cast buff() {
        for (Skill skill : uses(AISkillScope.BUFF)) {
            final boolean healsTheHealthy = (skill.getAbnormalType() == AbnormalType.LIFE_FORCE_OTHERS)
                    && (npc.getCurrentHp() >= npc.getMaxHp());
            if (!healsTheHealthy
                    && !npc.isAffectedBySkill(skill.getId())
                    && (npc.getCurrentMp() > skill.getMpConsume())) {
                return new Cast(skill, npc);
            }
        }
        return null;
    }

    private Order heal() {
        final List<Skill> heals = uses(AISkillScope.HEAL);
        if (heals.isEmpty()) {
            return null;
        }

        final Creature leader = npc.isMinion() ? npc.getLeader() : null;
        if ((leader != null) && !leader.isDead() && (roll(100) >= lifePercent(leader))) {
            final Order order = helpLeader(heals, leader);
            if (order != null) {
                return order;
            }
        }

        if (roll(100) < ((100 - lifePercent(npc)) / 3)) {
            for (Skill skill : heals) {
                if (isCastable(skill)) {
                    return new Cast(skill, npc);
                }
            }
        }

        return helpClan(
                heals, ally -> ally.isInMyClan(npc) && (roll(100) < ((100 - lifePercent(ally)) / 10)), npc.getTarget());
    }

    private Order raise() {
        final List<Skill> raisings = uses(AISkillScope.RES);
        if (raisings.isEmpty()) {
            return null;
        }

        final Creature leader = npc.isMinion() ? npc.getLeader() : null;
        if ((leader != null) && leader.isDead()) {
            final Order order = helpLeader(raisings, leader);
            if (order != null) {
                return order;
            }
        }

        return helpClan(raisings, ally -> npc.isInMyClan(ally) && (roll(100) < 10), npc);
    }

    private Order helpLeader(List<Skill> skills, Creature leader) {
        for (Skill skill : skills) {
            if ((skill.getTargetType() == TargetType.SELF) || !isCastable(skill)) {
                continue;
            }

            final int reach = skill.getCastRange() + body(npc) + body(leader);
            if (!LocationUtil.checkIfInRange(reach, npc, leader, false)
                    && !isForParty(skill)
                    && !npc.isMovementDisabled()) {
                return new Approach(leader, reach);
            }
            if (Geo.canSee(npc, leader)) {
                return new Cast(skill, leader);
            }
        }
        return null;
    }

    // TODO: heals look for the dead as well, which looks like a slip; to be decided after the division of the AI.
    private Order helpClan(List<Skill> skills, Predicate<Attackable> wanted, WorldObject partyTarget) {
        for (Skill skill : skills) {
            if (!isCastable(skill)) {
                continue;
            }

            if (skill.getTargetType() == TargetType.ONE) {
                final Attackable ally = World.getFirstVisibleObjectInRange(
                        npc,
                        Attackable.class,
                        skill.getCastRange() + body(npc),
                        near -> near.isDead() && wanted.test(near) && Geo.canSee(npc, near));
                if (ally != null) {
                    return new Cast(skill, ally);
                }
            }
            if (isForParty(skill)) {
                return new Cast(skill, partyTarget);
            }
        }
        return null;
    }

    private Cast oneOf(List<Skill> skills, Creature enemy, int farthest) {
        if (skills.isEmpty() || !npc.hasSkillChance() || (npc.calculateDistance2D(enemy) > farthest)) {
            return null;
        }

        final Skill skill = skills.get(roll(skills.size()));
        final boolean reaches = (skill.getCastRange() < 1) || (npc.calculateDistance3D(enemy) < skill.getCastRange());
        return reaches && isCastable(skill) && passesItsParameters(skill, enemy) ? new Cast(skill, enemy) : null;
    }

    private Cast firstReaching(Creature enemy, AISkillScope use) {
        for (Skill skill : uses(use)) {
            if (isCastable(skill)
                    && (((skill.getCastRange() + body(enemy)) > npc.calculateDistance2D(enemy))
                            || hitsAround(skill, enemy))
                    && Geo.canSee(npc, enemy)
                    && passesItsParameters(skill, enemy)) {
                return new Cast(skill, enemy);
            }
        }
        return null;
    }

    private boolean hitsAround(Skill skill, Creature enemy) {
        return switch (skill.getTargetType()) {
            case AURA, BEHIND_AURA, FRONT_AURA, AURA_CORPSE_MOB ->
                World.getFirstVisibleObjectInRange(npc, Creature.class, skill.getAffectRange(), near -> near == enemy)
                        != null;
            default -> false;
        };
    }

    private boolean isCastable(Skill skill) {
        if ((npc.isCastingNow() && !skill.isSimultaneousCast())
                || (skill.getMpConsume() >= npc.getCurrentMp())
                || npc.isSkillDisabled(skill)) {
            return false;
        }
        return skill.isStatic() || !((skill.isMagic() && npc.isMuted()) || npc.isPhysicalMuted());
    }

    private boolean passesItsParameters(Skill skill, Creature enemy) {
        final StatSet parameters = npc.getTemplate().getParameters();
        final int slot = parameters.isEmpty() ? 0 : slotOf(skill, parameters);
        return (slot == 0) || passesSlot("Skill0" + slot + "_", parameters, enemy);
    }

    private static int slotOf(Skill skill, StatSet parameters) {
        for (int slot = 1; slot <= PARAMETERIZED_SLOTS; slot++) {
            final SkillHolder declared = parameters.getObject("Skill0" + slot + "_ID", SkillHolder.class);
            if ((declared != null) && (declared.getSkillId() == skill.getId())) {
                return slot;
            }
        }
        return 0;
    }

    private boolean passesSlot(String slot, StatSet parameters, Creature enemy) {
        // Retail AI classes spell this parameter three different ways, all present in npcdata.
        final int probability = parameters.getInt(
                slot + "Probablity", parameters.getInt(slot + "Probability", parameters.getInt(slot + "Prob", 0)));
        final boolean checksDistance = parameters.getInt(slot + "Check_Dist", 0) == 1;
        final int highHp = parameters.getInt(slot + "HighHP", 0);

        if (probability == 0) {
            final boolean isForAttack = (parameters.getInt(slot + "AttackSplash", 0) == 1)
                    || (parameters.getInt(slot + "MainAttack", 0) == 1)
                    || (parameters.getInt(slot + "Target", 0) > 0);
            if (!checksDistance && (highHp == 0) && !isForAttack) {
                return false;
            }
        } else if (roll(PROBABILITY_SCALE) >= probability) {
            return false;
        }

        if (checksDistance) {
            final int distance = (int) npc.calculateDistance2D(enemy);
            if ((distance < parameters.getInt(slot + "Dist_Min", 0))
                    || (distance > parameters.getInt(slot + "Dist_Max", Integer.MAX_VALUE))) {
                return false;
            }
        }

        return (highHp <= 0) || (lifePercent(parameters.getInt(slot + "HPTarget", 0) == 1 ? npc : enemy) > highHp);
    }

    private List<Skill> uses(AISkillScope use) {
        return npc.getTemplate().getAISkills(use);
    }

    private static boolean isForParty(Skill skill) {
        return skill.getTargetType() == TargetType.PARTY;
    }

    private static int body(Creature creature) {
        return creature.getTemplate().getCollisionRadius();
    }

    private static double lifePercent(Creature creature) {
        return (creature.getCurrentHp() / creature.getMaxHp()) * 100;
    }

    private static int roll(int bound) {
        return ClockBridge.random().nextInt(bound);
    }
}
