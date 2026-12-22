/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;
import lombok.Builder;

/** Every skill the player can use now, those of its form included. */
public record SkillsShown(List<ShownSkill> skills) implements ViewEvent {
    public SkillsShown {
        skills = List.copyOf(skills);
    }

    /**
     * @param level above 100 for an enchanted skill: the route in hundreds and the enchant level
     * @param disabled a clan skill while the reputation of the clan is negative
     */
    @Builder(toBuilder = true)
    public record ShownSkill(int id, int level, boolean passive, boolean disabled, boolean enchantable) {}
}
