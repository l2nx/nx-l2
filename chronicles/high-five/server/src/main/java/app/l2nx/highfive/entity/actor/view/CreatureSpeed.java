/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.world.view.SpeedView;

/** @param movementMultiplier calculated from the stats, so asked once for all speeds */
public record CreatureSpeed(Creature creature, double movementMultiplier) implements SpeedView {
    public CreatureSpeed(Creature creature) {
        this(creature, creature.getMovementSpeedMultiplier());
    }

    @Override
    public double run() {
        return creature.getRunSpeed() / movementMultiplier;
    }

    @Override
    public double walk() {
        return creature.getWalkSpeed() / movementMultiplier;
    }

    @Override
    public double swimRun() {
        return creature.getSwimRunSpeed() / movementMultiplier;
    }

    @Override
    public double swimWalk() {
        return creature.getSwimWalkSpeed() / movementMultiplier;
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
