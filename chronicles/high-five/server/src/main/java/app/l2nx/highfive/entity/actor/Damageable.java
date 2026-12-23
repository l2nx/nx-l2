/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import app.l2nx.engine.core.loop.SingleWriter;
import app.l2nx.highfive.combat.Vitals;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.partition.WorldPartition;

/** What a blow or a skill can take health from. It says what they read of their target, and does nothing by itself. */
@SingleWriter
public abstract sealed class Damageable extends WorldObject permits Creature {
    private final Vitals vitals = new Vitals();

    protected Damageable(int objectId) {
        super(objectId);
    }

    public Vitals vitals() {
        WorldPartition.assertOwner();
        return vitals;
    }

    public abstract int getLevel();

    public abstract int getMaxHp();
}
