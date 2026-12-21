/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class EnchantSkillGroupsDataTest {

    private static final int GROUP_ID = 1;
    private static final int FIRST_SKILL_ID = 3;
    private static final int SECOND_SKILL_ID = 16;

    // Own instance: the routes of the shared one belong to the skill load.
    private final EnchantSkillGroupsData data = new EnchantSkillGroupsData();

    @Nested
    class LoadRoutes {

        @Test
        void loadRoutes_shouldReplaceRoutesOfPreviousLoad() {
            data.loadRoutes(() -> data.addNewRouteForSkill(FIRST_SKILL_ID, 37, 1, GROUP_ID));
            data.loadRoutes(() -> data.addNewRouteForSkill(SECOND_SKILL_ID, 37, 1, GROUP_ID));

            assertThat(data.getSkillEnchantmentBySkillId(FIRST_SKILL_ID)).isNull();
            assertThat(data.getSkillEnchantmentBySkillId(SECOND_SKILL_ID).getAllRoutes())
                    .containsExactly(1);
        }
    }

    @Nested
    class Load {

        @Test
        void load_shouldKeepRoutes_whenGroupsReload() {
            data.loadRoutes(() -> data.addNewRouteForSkill(FIRST_SKILL_ID, 37, 1, GROUP_ID));

            data.load();

            assertThat(data.getSkillEnchantmentBySkillId(FIRST_SKILL_ID).getAllRoutes())
                    .containsExactly(1);
            assertThat(data.getEnchantSkillGroupById(GROUP_ID)).isNotNull();
        }
    }
}
