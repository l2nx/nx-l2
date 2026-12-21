/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class EnchantItemGroupsDataTest {

    @Nested
    class Load {

        @Test
        void load_shouldKeepTheMaxEnchants_whenReloaded() {
            final EnchantItemGroupsData data = new EnchantItemGroupsData();
            final List<Integer> expected =
                    List.of(data.getMaxWeaponEnchant(), data.getMaxArmorEnchant(), data.getMaxAccessoryEnchant());

            data.load();

            final List<Integer> actual =
                    List.of(data.getMaxWeaponEnchant(), data.getMaxArmorEnchant(), data.getMaxAccessoryEnchant());
            assertThat(actual).isEqualTo(expected);
        }
    }
}
