/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.world.view.VitalsView;

public record CreatureVitals(Creature creature) implements VitalsView {
    @Override
    public boolean looksDead() {
        return creature.isAlikeDead();
    }

    @Override
    public double hpShare() {
        return looksDead() ? 0 : share(hp(), maxHp());
    }

    @Override
    public double cpShare() {
        return share(cp(), maxCp());
    }

    @Override
    public double hp() {
        return creature.getCurrentHp();
    }

    @Override
    public int maxHp() {
        return creature.getMaxHp();
    }

    @Override
    public double mp() {
        return creature.getCurrentMp();
    }

    @Override
    public int maxMp() {
        return creature.getMaxMp();
    }

    @Override
    public double cp() {
        return creature.getCurrentCp();
    }

    @Override
    public int maxCp() {
        return creature.getMaxCp();
    }

    /** Only a player has CP. */
    private static double share(double current, int max) {
        return (max == 0) ? 0 : Math.min(1, current / max);
    }
}
