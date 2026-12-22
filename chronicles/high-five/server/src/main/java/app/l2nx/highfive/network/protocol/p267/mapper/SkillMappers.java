/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AcquireSkillDone;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AcquireSkillInfo;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AcquireSkillList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.PledgeSkillList;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SkillCoolTime;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SkillList;
import app.l2nx.highfive.skill.view.ClanSkillsShown;
import app.l2nx.highfive.skill.view.CooldownsShown;
import app.l2nx.highfive.skill.view.SkillAnimationPlayed;
import app.l2nx.highfive.skill.view.SkillLearned;
import app.l2nx.highfive.skill.view.SkillToLearnShown;
import app.l2nx.highfive.skill.view.SkillsShown;
import app.l2nx.highfive.skill.view.SkillsToLearnShown;
import app.l2nx.protocol.game.p267.serverpackets.SMagicSkillUse;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class SkillMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(CooldownsShown.class, SkillCoolTime::new),
                shared(
                        SkillAnimationPlayed.class,
                        event -> SMagicSkillUse.builder()
                                .objectId(event.handle())
                                .targetObjectId(event.targetHandle())
                                .skillId(event.skillId())
                                .skillLevel(event.skillLevel())
                                .hitTime((int) event.time().toMillis())
                                .x(event.place().x())
                                .y(event.place().y())
                                .z(event.place().z())
                                .groundLocations(List.of())
                                .targetX(event.targetPlace().x())
                                .targetY(event.targetPlace().y())
                                .targetZ(event.targetPlace().z())
                                .build()),
                shared(ClanSkillsShown.class, PledgeSkillList::new),
                shared(SkillLearned.class, _ -> new AcquireSkillDone()),
                shared(SkillToLearnShown.class, AcquireSkillInfo::new),
                shared(SkillsShown.class, SkillList::new),
                shared(SkillsToLearnShown.class, AcquireSkillList::new));
    }
}
