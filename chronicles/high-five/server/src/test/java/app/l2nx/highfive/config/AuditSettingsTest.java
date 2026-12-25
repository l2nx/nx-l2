/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.AuditSettings.Items;
import app.l2nx.highfive.entity.item.ItemTemplate;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AuditSettingsTest {
    private static final int LISTED = 1_000;

    @ParameterizedTest(name = "{0}: Adena {1}, a sword {2}, a listed potion {3}, another potion {4}")
    @CsvSource({"NONE, false, false, true, false", "VALUABLE, true, true, true, false", "ALL, true, true, true, true"})
    void writes_shouldFollowTheKindOfItem_andTheListBesides(
            Items items, boolean adena, boolean sword, boolean listed, boolean potion) {
        final AuditSettings audit = new AuditSettings(false, items, Set.of(LISTED), false, false, false);

        assertThat(audit.writes(item(57, false))).isEqualTo(adena);
        assertThat(audit.writes(item(1, true))).isEqualTo(sword);
        assertThat(audit.writes(item(LISTED, false))).isEqualTo(listed);
        assertThat(audit.writes(item(LISTED + 1, false))).isEqualTo(potion);
    }

    private static ItemTemplate item(int id, boolean equipable) {
        final ItemTemplate item = mock(ItemTemplate.class);
        when(item.getId()).thenReturn(id);
        when(item.isEquipable()).thenReturn(equipable);
        return item;
    }
}
