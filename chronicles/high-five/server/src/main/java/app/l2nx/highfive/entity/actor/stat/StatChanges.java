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
 * new ones, and current HP, MP and CP must not be cut to the maximum in between. A speed that is the same after it is no
 * change, or every renewed buff would send the looks to all who see the creature.
 */
public final class StatChanges {
    private StatChanges() {}

    public static void put(Creature creature, Object source, List<Modifier> modifiers) {
        final ShownSpeeds before = speedsBefore(creature);
        changed(creature, creature.getStats().put(source, modifiers), before);
    }

    public static void remove(Creature creature, Object source) {
        final ShownSpeeds before = speedsBefore(creature);
        changed(creature, creature.getStats().remove(source), before);
    }

    public static void hpChanged(Creature creature) {
        // Not asked for the speeds before: this runs on every hit, and a threshold is crossed for a change.
        changed(creature, creature.getStats().recheck(), null);
    }

    /** The level, the class or the transformation changed. */
    public static void maximumsChanged(Creature creature) {
        changed(creature, List.of(Stat.MAX_HP, Stat.MAX_MP, Stat.MAX_CP), null);
    }

    /** @return {@code null} when a change of this pass is waiting already, or nobody sees the creature yet */
    private static ShownSpeeds speedsBefore(Creature creature) {
        return creature.isSpawned() && !creature.getStats().isMarked() ? ShownSpeeds.of(creature) : null;
    }

    /** @param before {@code null} when not known: then a speed among the stats counts as changed */
    private static void changed(Creature creature, List<Stat> stats, ShownSpeeds before) {
        // An npc gets its passive skills before it spawns, tens of thousands of them at the start.
        if (stats.isEmpty() || (!creature.isPlayable() && !creature.isSpawned())) {
            return;
        }

        if (creature.getStats().mark(stats)) {
            WorldPartition.loop().defer(() -> settle(creature, before));
        }
    }

    private static void settle(Creature creature, ShownSpeeds before) {
        // Who came into view between the end of an effect and its renewal has got the speed of that moment.
        final boolean comparable = before != null && !creature.getStats().wasShownMeanwhile();
        final Set<Stat> stats = creature.getStats().takeMarked();
        creature.getStatus().followMaximum();
        if (creature.isSpawned()) {
            if (comparable) {
                before.dropUnchanged(creature, stats);
            }
            creature.broadcastModifiedStats(stats);
        }
    }
}
