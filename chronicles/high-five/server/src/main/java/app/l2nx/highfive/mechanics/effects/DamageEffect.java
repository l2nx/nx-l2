/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.effects;

import app.l2nx.highfive.mechanics.conditions.Condition;
import app.l2nx.highfive.mechanics.skill.BuffInfo;
import app.l2nx.highfive.util.StatSet;

/** Damage done at once. It is not started when {@link BuffInfo#mayDamage()} says no. */
public abstract class DamageEffect extends AbstractEffect {
    protected DamageEffect(Condition attachCond, Condition applyCond, StatSet set, StatSet params) {
        super(attachCond, applyCond, set, params);
    }

    @Override
    public final boolean isInstant() {
        return true;
    }
}
