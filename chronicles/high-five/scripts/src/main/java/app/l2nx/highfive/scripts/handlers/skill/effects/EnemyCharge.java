/*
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
package app.l2nx.highfive.scripts.handlers.skill.effects;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.effects.AbstractEffect;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.enums.FlyType;
import app.l2nx.highfive.movement.Flights;
import app.l2nx.highfive.movement.view.PositionCorrected;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.util.StatSet;
import lombok.extern.slf4j.Slf4j;

/**
 * Enemy Charge effect implementation.
 */
@Slf4j
public class EnemyCharge extends AbstractEffect {
    public EnemyCharge(Condition attachCond, Condition applyCond, StatSet set, StatSet params) {
        super(attachCond, applyCond, set, params);
    }

    @Override
    public boolean isInstant() {
        return true;
    }

    @Override
    public void onStart(Creature effector, Creature effected, Skill skill) {
        charge(effector, effected, skill);
    }

    @Override
    public void onDoor(Creature effector, Door door, Skill skill) {
        charge(effector, door, skill);
    }

    private static void charge(Creature effector, Damageable effected, Skill skill) {
        if (effector.isMovementDisabled()) {
            return;
        }

        // Get current position of the Creature
        final int curX = effector.getX();
        final int curY = effector.getY();
        final int curZ = effector.getZ();

        // Calculate distance (dx,dy) between current position and destination
        final double dx = effected.getX() - curX;
        final double dy = effected.getY() - curY;
        final double distance = Math.sqrt((dx * dx) + (dy * dy));
        if (distance > 2000) {
            log.info(
                    "EffectEnemyCharge was going to use invalid coordinates for characters, getEffector: {},{} and getEffected: {},{}",
                    curX,
                    curY,
                    effected.getX(),
                    effected.getY());
            return;
        }

        final double dz = effected.getZ() - curZ;

        int offset = Math.max(skill.getFlyRadius(), 30);

        // approximation for moving closer when z coordinates are different
        // TODO: handle Z axis movement better
        offset -= Math.abs(dz);
        if (offset < 5) {
            offset = 5;
        }

        // If no distance
        if ((distance < 1) || ((distance - offset) <= 0)) {
            return;
        }

        // Calculate movement angles needed
        final double sin = dy / distance;
        final double cos = dx / distance;

        // Calculate the new destination with offset included
        final int x = curX + (int) ((distance - offset) * cos);
        final int y = curY + (int) ((distance - offset) * sin);
        final int z = effected.getZ();
        final Location destination = Geo.reachable(effector, x, y, z);
        Flights.show(effector, destination, FlyType.CHARGE);
        effector.setXYZ(destination);
        Replication.emit(effector, PositionCorrected.of(effector));
    }
}
