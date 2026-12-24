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
package app.l2nx.highfive.scripts.handlers.skill.effects;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.effects.EffectType;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.FlyType;
import app.l2nx.highfive.movement.Flights;
import app.l2nx.highfive.movement.view.PositionCorrected;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.util.LocationUtil;
import app.l2nx.highfive.util.StatSet;

/**
 * Teleport To Target effect implementation.
 * @author Didldak, Adry_85
 */
public class TeleportToTarget extends AbstractEffect {
    public TeleportToTarget(Condition attachCond, Condition applyCond, StatSet set, StatSet params) {
        super(attachCond, applyCond, set, params);
    }

    @Override
    public EffectType getEffectType() {
        return EffectType.TELEPORT_TO_TARGET;
    }

    @Override
    public boolean canStart(Creature effector, Creature effected, Skill skill) {
        return (effected != null) && Geo.canSee(effected, effector);
    }

    @Override
    public boolean isInstant() {
        return true;
    }

    @Override
    public void onStart(Creature effector, Creature effected, Skill skill) {
        if (effected != null) {
            moveBehind(effector, effected);
        }
    }

    @Override
    public void onDoor(Creature effector, Door door, Skill skill) {
        moveBehind(effector, door);
    }

    private static void moveBehind(Creature effector, Damageable effected) {
        final int px = effected.getX();
        final int py = effected.getY();
        double ph = LocationUtil.convertHeadingToDegree(effected.getHeading());
        ph += 180;
        if (ph > 360) {
            ph -= 360;
        }

        ph = (Math.PI * ph) / 180;
        final int x = (int) (px + (25 * Math.cos(ph)));
        final int y = (int) (py + (25 * Math.sin(ph)));
        final int z = effected.getZ();
        final Location loc = Geo.reachable(effector, x, y, z);
        effector.getAI().setIntentionIdle();
        Flights.show(effector, loc, FlyType.DUMMY);
        effector.abortAttack();
        effector.abortCast();
        effector.setXYZ(loc);
        Replication.emit(effector, PositionCorrected.of(effector));
    }
}
