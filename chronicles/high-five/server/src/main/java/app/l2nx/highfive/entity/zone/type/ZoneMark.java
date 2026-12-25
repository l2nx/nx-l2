/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.zone.type;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.zone.ZoneId;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import lombok.RequiredArgsConstructor;

/**
 * Something a zone gives only by a setting. Whoever leaves loses what this zone gave it, whatever the setting says by then:
 * zones overlap, and one that takes too much takes it from another.
 */
@SingleWriter
@RequiredArgsConstructor
final class ZoneMark {
    private final ZoneId id;
    private final IntSet holders = new IntOpenHashSet();

    void give(Creature creature) {
        if (holders.add(creature.getObjectId())) {
            creature.setInsideZone(id, true);
        }
    }

    /** @return whether the creature had it from this zone */
    boolean takeBack(Creature creature) {
        if (!holders.remove(creature.getObjectId())) {
            return false;
        }
        creature.setInsideZone(id, false);
        return true;
    }
}
