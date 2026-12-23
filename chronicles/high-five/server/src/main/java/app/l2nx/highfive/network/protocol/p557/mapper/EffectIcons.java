/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.network.protocol.p557.P557SkillLevel;
import app.l2nx.highfive.skill.view.EffectIcon;
import app.l2nx.protocol.game.p557.wire.AbnormalIcon;
import java.util.List;

final class EffectIcons {
    private static final int NO_END = -1;

    private EffectIcons() {}

    static List<AbnormalIcon> of(List<EffectIcon> icons, SkillData skills) {
        return icons.stream().map(icon -> of(icon, skills)).toList();
    }

    static AbnormalIcon of(EffectIcon icon, SkillData skills) {
        final P557SkillLevel level = P557SkillLevel.of(icon.skillId(), icon.level(), skills);
        return AbnormalIcon.builder()
                .skillId(icon.skillId())
                .level(level.level())
                .subLevel(level.subLevel())
                .secondsLeft(icon.secondsLeft() == null ? NO_END : icon.secondsLeft())
                .build();
    }
}
