/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.replication.CrowdEvent;

/** A creature raises its weapon for a fight, or lowers it when the fight is over. */
public record AttackStanceChanged(int handle, boolean fighting) implements ViewEvent, CrowdEvent {
    public static AttackStanceChanged begun(WorldObject creature) {
        return new AttackStanceChanged(creature.getObjectId(), true);
    }

    public static AttackStanceChanged over(WorldObject creature) {
        return new AttackStanceChanged(creature.getObjectId(), false);
    }

    @Override
    public Kind crowdKind() {
        return Kind.COMBAT_STANCE;
    }
}
