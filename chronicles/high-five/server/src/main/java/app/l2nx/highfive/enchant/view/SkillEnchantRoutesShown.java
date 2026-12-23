/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

/**
 * The levels a skill can be enchanted to.
 *
 * @param last whether the route has no step after this level
 * @param steps the level it has, when it is enchanted, then the same step of the other routes, or the first of each
 */
@Builder(toBuilder = true)
public record SkillEnchantRoutesShown(int skillId, int level, boolean last, List<Integer> steps) implements ViewEvent {
    public SkillEnchantRoutesShown {
        steps = List.copyOf(steps);
    }
}
