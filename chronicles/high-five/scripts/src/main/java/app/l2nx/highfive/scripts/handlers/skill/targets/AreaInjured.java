/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.skill.targets;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;

/** The target and its friends around it, the most injured first. */
public class AreaInjured extends AreaFriendly {
    @Override
    protected double rankOf(Creature candidate, Damageable target) {
        return candidate.getCurrentHp() / candidate.getMaxHp();
    }

    @Override
    public Enum<TargetType> getTargetType() {
        return TargetType.AREA_INJURED;
    }
}
