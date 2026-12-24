/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.password;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PasswordPropertiesTest {
    @Nested
    class HashesAtOnce {
        @ParameterizedTest(name = "{0} processors")
        @CsvSource({"1, 1", "2, 1", "3, 1", "4, 2", "6, 3", "8, 4", "32, 4"})
        void hashesAtOnce_shouldLeaveProcessorsFree_whenNoneAreConfigured(int processors, int expected) {
            assertThat(properties(0).hashesAtOnce(processors)).isEqualTo(expected);
        }

        @Test
        void hashesAtOnce_shouldBeTheConfiguredOnes_howeverFewProcessorsThereAre() {
            assertThat(properties(8).hashesAtOnce(2)).isEqualTo(8);
        }

        private static PasswordProperties properties(int maxConcurrentHashes) {
            return PasswordProperties.builder()
                    .maxConcurrentHashes(maxConcurrentHashes)
                    .maxQueuedHashes(1)
                    .build();
        }
    }
}
