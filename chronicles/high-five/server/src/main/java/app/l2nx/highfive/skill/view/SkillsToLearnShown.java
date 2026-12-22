/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.skill.SkillTreeKind;
import java.util.List;
import lombok.Builder;

/** What a trainer teaches the player now. */
public record SkillsToLearnShown(SkillTreeKind kind, List<Offer> offers) implements ViewEvent {
    public SkillsToLearnShown {
        offers = List.copyOf(offers);
    }

    /**
     * @param points SP, or the reputation of the clan
     * @param characterLevel from which the skill is taught; of a clan skill the level of the clan
     * @param condition of a clan skill the rank a member needs to have it, else whether it asks for more than points
     */
    @Builder(toBuilder = true)
    public record Offer(int skillId, int level, int points, int characterLevel, int condition) {}
}
