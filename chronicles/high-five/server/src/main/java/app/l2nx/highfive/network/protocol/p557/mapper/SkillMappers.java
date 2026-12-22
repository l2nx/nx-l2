/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p557.P557SkillLevel;
import app.l2nx.highfive.skill.view.ClanSkillsShown;
import app.l2nx.highfive.skill.view.SkillsShown;
import app.l2nx.highfive.skill.view.SkillsShown.ShownSkill;
import app.l2nx.protocol.game.p557.wire.SExPledgeSkillList;
import app.l2nx.protocol.game.p557.wire.SSkillList;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class SkillMappers implements P557Table {
    private final SkillData skills;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(ClanSkillsShown.class, this::clanSkills),
                shared(
                                SkillsShown.class,
                                event -> new SSkillList(
                                        event.skills().stream().map(this::skill).toList()))
                        .sizeHint(1_024));
    }

    private SExPledgeSkillList clanSkills(ClanSkillsShown event) {
        return new SExPledgeSkillList(
                event.skills().stream()
                        .map(skill -> clanSkill(skill.id(), skill.level()))
                        .toList(),
                event.squadSkills().stream()
                        .map(skill -> new SExPledgeSkillList.SubunitSkill(
                                skill.subunit(), clanSkill(skill.id(), skill.level())))
                        .toList());
    }

    private SExPledgeSkillList.Skill clanSkill(int id, int shownLevel) {
        final P557SkillLevel level = P557SkillLevel.of(id, shownLevel, skills);
        return new SExPledgeSkillList.Skill(id, level.level(), level.subLevel());
    }

    private SSkillList.Entry skill(ShownSkill skill) {
        final P557SkillLevel level = P557SkillLevel.of(skill.id(), skill.level(), skills);
        return SSkillList.Entry.builder()
                .id(skill.id())
                .level(level.level())
                .subLevel(level.subLevel())
                .passive(skill.passive())
                .disabled(skill.disabled())
                .enchantable(skill.enchantable())
                .build();
    }
}
