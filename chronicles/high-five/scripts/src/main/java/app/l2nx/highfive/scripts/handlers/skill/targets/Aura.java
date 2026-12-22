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
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.handler.ITargetTypeHandler;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.AffectLimit;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import java.util.ArrayList;
import java.util.List;

/**
 * Aura target handler.
 * @author UnAfraid
 */
public class Aura implements ITargetTypeHandler {
    @Override
    public List<WorldObject> getTargetList(Skill skill, Creature creature, boolean onlyFirst, Creature target) {
        final List<WorldObject> targetList = new ArrayList<>();
        final boolean srcInArena = (creature.isInsideZone(ZoneId.PVP) && !creature.isInsideZone(ZoneId.SIEGE));
        final List<Creature> candidates =
                World.getVisibleObjectsInRange(creature, Creature.class, skill.getAffectRange(), obj -> {
                    // Stealth door targeting.
                    if (obj.isDoor()
                            ? !obj.asDoor().getTemplate().isStealth()
                            : !(obj.isAttackable() || obj.isPlayable())) {
                        return false;
                    }

                    return Skill.mayAffectInArea(creature, obj, skill, srcInArena)
                            && !(creature.isPlayable() && obj.isAttackable() && !skill.hasNegativeEffect());
                });
        AffectLimit.fill(
                targetList,
                candidates,
                onlyFirst ? 1 : skill.getAffectLimit(),
                creature,
                obj -> Geo.canSee(creature, obj));

        return targetList;
    }

    @Override
    public Enum<TargetType> getTargetType() {
        return TargetType.AURA;
    }
}
