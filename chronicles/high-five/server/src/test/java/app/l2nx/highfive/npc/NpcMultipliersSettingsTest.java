/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.npc;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.npc.NpcMultipliersSettings.Stats;
import org.junit.jupiter.api.Test;

class NpcMultipliersSettingsTest {
    private static Stats times(double factor) {
        return new Stats(factor, factor, factor, factor, factor, factor, factor, factor);
    }

    @Test
    void of_shouldCountAStructureOfATerritoryAmongTheMonsters() {
        final NpcMultipliersSettings settings = new NpcMultipliersSettings(times(2), times(3), times(4), times(5));

        assertThat(settings.of("TerritoryStructure")).isEqualTo(times(2));
    }
}
