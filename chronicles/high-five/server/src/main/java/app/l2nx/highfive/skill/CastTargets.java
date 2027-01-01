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
package app.l2nx.highfive.skill;

import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.EffectScope;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.message.MessageKey;
import java.util.ArrayList;
import java.util.List;

/** Whom a cast is aimed at, and who of them is still in reach when the skill flies. */
final class CastTargets {
    /** A quicker cast is not checked for sight. */
    private static final int QUICK_MILLIS = 550;

    private CastTargets() {}

    /** Whom the caster turns to; {@code null} when there is nobody to cast at. */
    static WorldObject aimOf(Creature caster, Skill skill, List<WorldObject> targets) {
        return switch (skill.getTargetType()) {
            case AREA_SUMMON -> caster instanceof Player player ? player.getSummon() : null;
            case AURA, AURA_CORPSE_MOB, FRONT_AURA, BEHIND_AURA, GROUND, AURA_FRIENDLY -> caster;
            case SELF,
                    PET,
                    SERVITOR,
                    SUMMON,
                    OWNER_PET,
                    PARTY,
                    CLAN,
                    PARTY_CLAN,
                    CORPSE_CLAN,
                    COMMAND_CHANNEL,
                    FLAGPOLE -> firstOf(targets);
            default -> {
                if (targets.isEmpty()) {
                    yield null;
                }
                if ((skill.isContinuous() && !skill.isDebuff())
                        || skill.hasEffectType(EffectType.CPHEAL, EffectType.HEAL)) {
                    yield firstOf(targets);
                }
                yield caster.getTarget() instanceof Damageable aim ? aim : null;
            }
        };
    }

    private static WorldObject firstOf(List<WorldObject> targets) {
        return targets.isEmpty() ? null : targets.getFirst();
    }

    static boolean keepTargetsInReach(Cast cast) {
        final Creature caster = cast.caster;
        final Skill skill = cast.skill;
        if (cast.targets.isEmpty()) {
            return isAroundTheCaster(skill);
        }
        final int range = escapeRangeOf(skill);
        if (range <= 0) {
            return true;
        }

        MessageKey tooFar = null;
        MessageKey hidden = null;
        MessageKey peaceful = null;
        final List<WorldObject> reached = new ArrayList<>();
        for (WorldObject target : cast.targets) {
            if (!caster.isInsideRadius3D(
                    target.getX(),
                    target.getY(),
                    target.getZ(),
                    range + caster.getTemplate().getCollisionRadius())) {
                tooFar = MessageKey.THE_DISTANCE_IS_TOO_FAR_AND_SO_THE_CASTING_HAS_BEEN_STOPPED;
            } else if (needsSight(cast) && !Geo.canSee(caster, target)) {
                hidden = MessageKey.CANNOT_SEE_TARGET;
            } else if (skill.hasNegativeEffect() && target.isCreature() && isAtPeace(caster, target)) {
                peaceful = MessageKey.A_MALICIOUS_SKILL_CANNOT_BE_USED_IN_A_PEACE_ZONE;
            } else {
                reached.add(target);
            }
        }
        if (reached.isEmpty()) {
            if (worksWithNobody(skill)) {
                cast.targets = List.of();
                return true;
            }
            final MessageKey reason = tooFar != null ? tooFar : hidden != null ? hidden : peaceful;
            if (caster.isPlayer() && (reason != null)) {
                caster.tell(reason);
            }
            return false;
        }
        cast.targets = List.copyOf(reached);
        return true;
    }

    /**
     * A blow around the caster that also does something to the caster itself, such as a jump away: that part needs nobody
     * to be hit. One at a target ends with it, or it would be a free buff.
     */
    static boolean worksWithNobody(Skill skill) {
        return isAroundTheCaster(skill) && skill.hasEffects(EffectScope.SELF);
    }

    private static boolean isAroundTheCaster(Skill skill) {
        return switch (skill.getTargetType()) {
            case AURA, FRONT_AURA, BEHIND_AURA, AURA_CORPSE_MOB, AURA_FRIENDLY -> true;
            default -> false;
        };
    }

    private static int escapeRangeOf(Skill skill) {
        if (skill.getEffectRange() > 0) {
            return skill.getEffectRange();
        }
        return (skill.getCastRange() < 0) && (skill.getAffectRange() > 80) ? skill.getAffectRange() : 0;
    }

    /** Healing of a party reaches round a corner. */
    private static boolean needsSight(Cast cast) {
        return (cast.millis > QUICK_MILLIS)
                && ((cast.skill.getTargetType() != TargetType.PARTY) || !cast.skill.hasEffectType(EffectType.HEAL));
    }

    private static boolean isAtPeace(Creature caster, WorldObject target) {
        return caster instanceof Player player
                ? target.asCreature().isInsidePeaceZone(player)
                : target.asCreature().isInsidePeaceZone(caster, target);
    }

    static void shareHate(Cast cast) {
        final Creature caster = cast.caster;
        final int points = cast.skill.getEffectPoint();
        for (WorldObject target : cast.targets) {
            if (target.isPlayable()) {
                if (caster.isPlayer() && target.isSummon()) {
                    target.asSummon().updateAndBroadcastStatus();
                }
            } else if (caster.isPlayable() && target.isAttackable()) {
                if (points > 0) {
                    target.asCreature().asAttackable().reduceHate(caster, points);
                } else if (points < 0) {
                    target.asCreature().asAttackable().addDamageHate(caster, 0, -points);
                }
            }
        }
    }
}
