/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.scripts.handlers.skill.targets;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.handler.ITargetTypeHandler;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.skill.Reach;
import app.l2nx.highfive.util.LocationUtil;
import java.util.ArrayList;
import java.util.List;

/**
 * @author UnAfraid
 */
public class FrontArea implements ITargetTypeHandler {
    @Override
    public List<WorldObject> getTargetList(Skill skill, Creature creature, boolean onlyFirst, Damageable target) {
        final List<WorldObject> targetList = new ArrayList<>();
        if ((target == null)
                || (((target == creature) || target.isAlikeDead()) && (skill.getCastRange() >= 0))
                || (!(target.isAttackable() || target.isPlayable()))) {
            creature.tell(MessageKey.THAT_IS_AN_INCORRECT_TARGET);
            return targetList;
        }

        final Damageable origin;
        final boolean srcInArena = (creature.isInsideZone(ZoneId.PVP) && !creature.isInsideZone(ZoneId.SIEGE));
        if (skill.getCastRange() >= 0) {
            if (!Skill.checkForAreaOffensiveSkills(creature, target, skill, srcInArena)) {
                return targetList;
            }

            origin = target;
            targetList.add(origin); // Add target to target list

            if (onlyFirst) {
                return targetList;
            }
        } else {
            origin = creature;
        }

        // Update heading towards the origin
        if (creature != origin) {
            creature.setHeading(LocationUtil.calculateHeadingFrom(creature, origin));
        }

        final int limit = skill.getAffectLimit();
        final List<Creature> inRange = World.getVisibleObjects(
                creature,
                Creature.class,
                obj -> (obj.isAttackable() || obj.isPlayable())
                        && (obj != origin)
                        && LocationUtil.checkIfInRange(skill.getAffectRange(), origin, obj, true)
                        && obj.isInFrontOf(creature));
        Reach.fill(
                targetList,
                origin,
                inRange,
                limit,
                target,
                obj -> Skill.checkForAreaOffensiveSkills(creature, obj, skill, srcInArena));

        return targetList;
    }

    @Override
    public Enum<TargetType> getTargetType() {
        return TargetType.FRONT_AREA;
    }
}
