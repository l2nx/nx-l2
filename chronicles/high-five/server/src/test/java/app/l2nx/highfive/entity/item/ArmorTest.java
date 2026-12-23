/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.util.StatSet;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class ArmorTest {
    @Test
    void armor_shouldKeepItsEnchantSkill() {
        final Armor armor = new Armor(
                new StatSet(new HashMap<>(Map.of("item_id", 1, "name", "Test Mail", "enchant4_skill", "3000-1"))));
        final Skill skill = mock(Skill.class);
        final SkillData skills = mock(SkillData.class);
        when(skills.getSkill(3_000, 1)).thenReturn(skill);

        try (MockedStatic<SkillData> data = mockStatic(SkillData.class)) {
            data.when(SkillData::getInstance).thenReturn(skills);

            assertThat(armor.getEnchant4Skill()).isSameAs(skill);
        }
    }
}
