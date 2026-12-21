/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.replication.view.Despawned;
import app.l2nx.protocol.game.p267.serverpackets.SDeleteObject;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ReplicationMappersTest {
    @Nested
    class DespawnedMapping {
        @Test
        void map_shouldBeTheDeleteObjectOfTheHandle() {
            assertThat(new DespawnedMapper().map(new Despawned(0x10000001), null))
                    .isEqualTo(new SDeleteObject(0x10000001));
        }
    }
}
