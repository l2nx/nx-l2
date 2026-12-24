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

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.handler.ITargetTypeHandler;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import app.l2nx.highfive.skill.Reach;
import app.l2nx.highfive.world.casting.PressedSkills;
import java.util.ArrayList;
import java.util.List;

/**
 * @author St3eT
 */
public class Ground implements ITargetTypeHandler {
    @Override
    public List<WorldObject> getTargetList(Skill skill, Creature creature, boolean onlyFirst, Damageable target) {
        final List<WorldObject> targetList = new ArrayList<>();
        final Location place = PressedSkills.point(creature.asPlayer());
        final int limit = skill.getAffectLimit();
        final boolean srcInArena = (creature.isInsideZone(ZoneId.PVP) && !creature.isInsideZone(ZoneId.SIEGE));
        final List<Creature> inRange = World.getVisibleObjects(
                creature, Creature.class, obj -> obj.isInsideRadius2D(place, skill.getAffectRange()));
        Reach.fill(
                targetList,
                place,
                inRange,
                limit,
                null,
                obj -> Skill.checkForAreaOffensiveSkills(creature, obj, skill, srcInArena));

        if (targetList.isEmpty() && skill.hasEffectType(EffectType.SUMMON_NPC)) {
            targetList.add(creature);
        }

        return targetList;
    }

    @Override
    public Enum<TargetType> getTargetType() {
        return TargetType.GROUND;
    }
}
