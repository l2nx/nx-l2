/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.view;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.world.view.HealthView;

/** What the others see: who falls in the olympiad does not lie there as a dead one. */
public record PlayerHealth(Player player) implements HealthView {
    @Override
    public boolean looksDead() {
        return !OlympiadMatches.isInArena(player) && player.isAlikeDead();
    }

    @Override
    public double hpShare() {
        return new CreatureVitals(player).hpShare();
    }

    @Override
    public double cpShare() {
        return new CreatureVitals(player).cpShare();
    }
}
