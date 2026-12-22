/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class CrowdPropertiesTest {
    private static final CrowdProperties VALID = CrowdProperties.builder()
            .nearViewers(1)
            .nearRefresh(Duration.ofMillis(1))
            .build();

    @Test
    void constructor_shouldReject_whenNobodyIsNear() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> VALID.toBuilder().nearViewers(0).build())
                .withMessageContaining("l2nx.replication.crowd.near-viewers");
    }

    @Test
    void constructor_shouldReject_whenTheRefreshIsNotWholeMilliseconds() {
        assertThatIllegalArgumentException()
                .isThrownBy(() ->
                        VALID.toBuilder().nearRefresh(Duration.ofNanos(500_000)).build())
                .withMessageContaining("l2nx.replication.crowd.near-refresh");
    }
}
