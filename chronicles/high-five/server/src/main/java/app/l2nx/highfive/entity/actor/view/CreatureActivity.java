/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.world.view.ActivityView;

public record CreatureActivity(Creature creature) implements ActivityView {
    @Override
    public boolean inCombat() {
        return creature.isInCombat();
    }
}
