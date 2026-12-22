/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.world.view.SpeedView;

public record CreatureSpeed(Creature creature) implements SpeedView {
    @Override
    public double run() {
        return creature.getRunSpeed() / creature.getMovementSpeedMultiplier();
    }

    @Override
    public double walk() {
        return creature.getWalkSpeed() / creature.getMovementSpeedMultiplier();
    }

    @Override
    public double swimRun() {
        return creature.getSwimRunSpeed() / creature.getMovementSpeedMultiplier();
    }

    @Override
    public double swimWalk() {
        return creature.getSwimWalkSpeed() / creature.getMovementSpeedMultiplier();
    }

    @Override
    public double movementMultiplier() {
        return creature.getMovementSpeedMultiplier();
    }

    @Override
    public double attackMultiplier() {
        return creature.getAttackSpeedMultiplier();
    }

    @Override
    public int attackSpeed() {
        return (int) creature.getPAtkSpd();
    }

    @Override
    public int castSpeed() {
        return creature.getMAtkSpd();
    }

    @Override
    public boolean running() {
        return creature.isRunning();
    }

    @Override
    public boolean inWater() {
        return creature.isInsideZone(ZoneId.WATER);
    }

    @Override
    public boolean flying() {
        return creature.isFlying();
    }
}
