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
import app.l2nx.highfive.network.protocol.p267.serverpackets.SkillList;
import app.l2nx.highfive.skill.view.ClanSkillsShown;
import app.l2nx.highfive.skill.view.SkillLearned;
import app.l2nx.highfive.skill.view.SkillToLearnShown;
import app.l2nx.highfive.skill.view.SkillsShown;
import app.l2nx.highfive.skill.view.SkillsToLearnShown;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class SkillMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                shared(ClanSkillsShown.class, PledgeSkillList::new),
                shared(SkillLearned.class, _ -> new AcquireSkillDone()),
                shared(SkillToLearnShown.class, AcquireSkillInfo::new),
                shared(SkillsShown.class, SkillList::new),
                shared(SkillsToLearnShown.class, AcquireSkillList::new));
    }
}
