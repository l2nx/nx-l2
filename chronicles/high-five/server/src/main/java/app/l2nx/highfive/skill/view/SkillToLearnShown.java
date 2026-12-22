/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.skill.SkillTreeKind;
import java.util.List;
import lombok.Builder;

/** @param points SP, or the reputation of the clan */
@Builder(toBuilder = true)
public record SkillToLearnShown(SkillTreeKind kind, int skillId, int level, int points, List<RequiredItem> items)
        implements ViewEvent {
    public SkillToLearnShown {
        items = List.copyOf(items);
    }

    public record RequiredItem(int itemTemplateId, long count) {}
}
