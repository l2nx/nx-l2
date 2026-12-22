/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.replication.CrowdEvent;
import it.unimi.dsi.fastutil.ints.IntImmutableList;
import java.util.Collection;

/**
 * A skill flies at its targets.
 *
 * @param skillLevel above 100 for an enchanted skill: the route in hundreds and the enchant level
 */
public record CastLaunched(int handle, int skillId, int skillLevel, IntImmutableList targetHandles)
        implements ViewEvent, CrowdEvent {
    public static CastLaunched of(
            Creature caster, int skillId, int skillLevel, Collection<? extends WorldObject> targets) {
        final int[] handles = new int[targets.size()];
        int next = 0;
        for (WorldObject target : targets) {
            handles[next++] = target.getObjectId();
        }
        return new CastLaunched(caster.getObjectId(), skillId, skillLevel, new IntImmutableList(handles));
    }

    @Override
    public Kind crowdKind() {
        return Kind.CAST;
    }
}
