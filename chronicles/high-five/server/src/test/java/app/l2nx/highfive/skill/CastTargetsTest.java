/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.mechanics.skill.targets.TargetType;
import java.util.List;
import org.junit.jupiter.api.Test;

class CastTargetsTest {
    @Test
    void aimOf_shouldBeTheFirstDeadOfTheClan_whenNobodyIsSelected() {
        final Player caster = mock(Player.class);
        final Player first = mock(Player.class);
        final Skill skill = mock(Skill.class);
        when(skill.getTargetType()).thenReturn(TargetType.CORPSE_CLAN);

        assertThat(CastTargets.aimOf(caster, skill, List.of(first, mock(Player.class))))
                .isSameAs(first);
        assertThat(CastTargets.aimOf(caster, skill, List.of())).isNull();
    }
}
