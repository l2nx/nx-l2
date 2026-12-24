/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import java.util.List;

/** All skills of a player a game master looks at, also those its form does not use. */
public record SkillsInspected(String playerName, List<SkillsShown.ShownSkill> skills) implements ViewEvent {
    public SkillsInspected {
        skills = List.copyOf(skills);
    }
}
