/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.replication.CrowdEvent;
import java.util.Collection;
import java.util.List;

/**
 * A skill flies at its targets.
 *
 * @param skillLevel above 100 for an enchanted skill: the route in hundreds and the enchant level
 */
public record CastLaunched(int handle, int skillId, int skillLevel, List<Integer> targetHandles)
        implements ViewEvent, CrowdEvent {
    public CastLaunched {
        targetHandles = List.copyOf(targetHandles);
    }

    public static CastLaunched of(
            Creature caster, int skillId, int skillLevel, Collection<? extends WorldObject> targets) {
        return new CastLaunched(
                caster.getObjectId(),
                skillId,
                skillLevel,
                targets.stream().map(WorldObject::getObjectId).toList());
    }

    @Override
    public Kind crowdKind() {
        return Kind.CAST;
    }
}
