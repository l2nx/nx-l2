/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Damageable;
import app.l2nx.highfive.mechanics.stats.Stats;

public final class StandIns {
    private StandIns() {}

    /** Gives a mock what {@link Health} asks for: vitals of its own, a status that does nothing and stats without conditions. */
    public static <T extends Damageable> T withVitals(T damageable) {
        doReturn(new Vitals()).when(damageable).vitals();
        if (damageable instanceof Creature creature) {
            doReturn(mock(statusOf(creature))).when(creature).getStatus();
            doReturn(mock(Stats.class)).when(creature).getStats();
        }
        return damageable;
    }

    // A door, a player and a summon answer with a status of their own type.
    private static Class<?> statusOf(Creature creature) {
        try {
            return creature.getClass().getMethod("getStatus").getReturnType();
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }
}
