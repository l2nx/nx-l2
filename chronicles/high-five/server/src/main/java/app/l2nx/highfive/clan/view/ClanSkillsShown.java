/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.clan.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.clan.Clan;
import java.util.List;

/** Every skill of the clan and of its units, whoever of the members has them. */
public record ClanSkillsShown(List<ClanSkill> skills, List<SquadSkill> squadSkills) implements ViewEvent {
    public ClanSkillsShown {
        skills = List.copyOf(skills);
        squadSkills = List.copyOf(squadSkills);
    }

    public static ClanSkillsShown of(Clan clan) {
        return new ClanSkillsShown(
                clan.getSkills().getOfTheClan().stream()
                        .map(skill -> new ClanSkill(skill.getDisplayId(), skill.getDisplayLevel()))
                        .toList(),
                clan.getSkills().getOfAllUnits());
    }

    public record ClanSkill(int id, int level) {}

    /** @param subunit 0 for the main clan */
    public record SquadSkill(int subunit, int id, int level) {}
}
