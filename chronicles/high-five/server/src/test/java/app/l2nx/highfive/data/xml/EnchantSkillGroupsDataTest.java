/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class EnchantSkillGroupsDataTest {

    @Nested
    class LoadRoutes {

        @Test
        void loadRoutes_shouldPublishTheRoutesTheSkillLoadCollects() {
            final EnchantSkillGroupsData data = new EnchantSkillGroupsData();

            data.loadRoutes(() -> data.addNewRouteForSkill(3, 37, 1, 1));

            assertThat(data.getSkillEnchantmentBySkillId(3).getAllRoutes()).containsExactly(1);
        }
    }
}
