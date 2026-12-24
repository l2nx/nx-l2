/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.skill;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.mechanics.skill.holders.SkillUseHolder;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.skill.CastPoint;
import app.l2nx.highfive.world.casting.PressedSkills;

/** The point a player casts a skill of the type {@link TargetType#GROUND} at. It is fixed for as long as the cast lasts. */
public final class GroundPoint {
    private GroundPoint() {}

    /**
     * The client sends any numbers: a height far from the ground would make the check of the sight walk to it step by step,
     * and see over doors.
     *
     * @return {@code null} for a point off the map
     */
    public static Location onTheMap(int x, int y, int z) {
        if ((x < World.WORLD_X_MIN)
                || (x >= World.WORLD_X_MAX)
                || (y < World.WORLD_Y_MIN)
                || (y >= World.WORLD_Y_MAX)
                || (z < World.WORLD_Z_MIN)
                || (z > World.WORLD_Z_MAX)) {
            return null;
        }
        return new Location(x, y, Geo.height(x, y, z));
    }

    /** During another cast the skill waits in the queue and keeps its own point there. */
    public static void cast(Player player, Skill skill, Location point, boolean ctrlPressed, boolean shiftPressed) {
        if (!player.isCastingNow()) {
            final Location before = PressedSkills.point(player);
            PressedSkills.aimAt(player, point);
            if (!player.useMagic(skill, ctrlPressed, shiftPressed)) {
                // The character may still walk to the point of the cast before.
                PressedSkills.aimAt(player, before);
            }
            return;
        }

        player.useMagic(skill, ctrlPressed, shiftPressed);
        final SkillUseHolder queued = PressedSkills.next(player);
        if ((queued != null) && (queued.getSkillId() == skill.getId())) {
            queued.setPoint(point);
        }
    }

    /** {@code null} for a skill that is not cast on the ground. */
    public static CastPoint of(Creature caster, Skill skill) {
        if ((skill.getTargetType() != TargetType.GROUND) || !(caster instanceof Player player)) {
            return null;
        }
        final Location point = PressedSkills.point(player);
        return new CastPoint(point.getX(), point.getY(), point.getZ());
    }

    /** Asked at the start of a cast and when it lands, as the caster may be moved in between. */
    public static boolean isInReach(Creature caster, Skill skill) {
        if ((skill.getTargetType() != TargetType.GROUND) || !(caster instanceof Player player)) {
            return true;
        }

        final Location point = PressedSkills.point(player);
        return (point != null)
                && player.isInsideRadius2D(
                        point,
                        player.getMagicalAttackRange(skill)
                                + player.getTemplate().getCollisionRadius())
                && Geo.canSee(player, point);
    }
}
