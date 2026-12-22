/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.entity.actor.stat;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.mechanics.stats.Modifier;
import app.l2nx.highfive.mechanics.stats.Stat;
import app.l2nx.highfive.partition.WorldPartition;
import java.util.List;
import java.util.Set;

/**
 * Settles stat changes once, at the end of the pass: a buff recast or an item swap removes modifiers before it adds the
 * new ones, and current HP, MP and CP must not be cut to the maximum in between.
 */
public final class StatChanges {
    private StatChanges() {}

    public static void put(Creature creature, Object source, List<Modifier> modifiers) {
        changed(creature, creature.getStats().put(source, modifiers));
    }

    public static void remove(Creature creature, Object source) {
        changed(creature, creature.getStats().remove(source));
    }

    public static void hpChanged(Creature creature) {
        changed(creature, creature.getStats().recheck());
    }

    /** The level, the class or the transformation changed. */
    public static void maximumsChanged(Creature creature) {
        changed(creature, List.of(Stat.MAX_HP, Stat.MAX_MP, Stat.MAX_CP));
    }

    private static void changed(Creature creature, List<Stat> stats) {
        // An npc gets its passive skills before it spawns, tens of thousands of them at the start.
        if (stats.isEmpty() || (!creature.isPlayable() && !creature.isSpawned())) {
            return;
        }

        if (creature.getStats().mark(stats)) {
            WorldPartition.loop().defer(() -> settle(creature));
        }
    }

    private static void settle(Creature creature) {
        final Set<Stat> stats = creature.getStats().takeMarked();
        creature.getStatus().followMaximum();
        if (creature.isSpawned()) {
            creature.broadcastModifiedStats(stats);
        }
    }
}
