/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.spawn;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.Location;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class SpawnsTest {
    private final Spawns spawns = new Spawns();

    @Nested
    class SpawnNear {
        @Test
        void spawnNear_shouldRefuseAPlaceThatIsNone_insteadOfStandingBesideIt() {
            assertThatThrownBy(() -> spawns.spawnNear(29019, new Location(0, 0, -100)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("29019");
        }
    }

    @Nested
    class Spawn {
        @Test
        void spawn_shouldNameTheNpcItDoesNotKnow() {
            try (MockedStatic<NpcData> data = mockStatic(NpcData.class)) {
                data.when(NpcData::getInstance).thenReturn(mock(NpcData.class));

                assertThatThrownBy(() -> spawns.spawn(999_999, new Location(1, 2, 3)))
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("999999");
            }
        }
    }
}
