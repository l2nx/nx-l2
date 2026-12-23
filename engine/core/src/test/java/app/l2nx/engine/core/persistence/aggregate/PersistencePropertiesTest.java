/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PersistencePropertiesTest {
    @Nested
    class Constructor {
        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"PT0S", "PT-30S", "PT0.0005S", "PT1.5005S"})
        void constructor_shouldReject_whenTheWindowIsNotWholePositiveMillis(String interval) {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new PersistenceProperties(
                            Duration.parse(interval),
                            Duration.ofMillis(5),
                            Duration.ofSeconds(60),
                            Duration.ofSeconds(140)))
                    .withMessageContaining("l2nx.persistence.write-behind-interval");
        }

        @Test
        void constructor_shouldReject_whenTheShareOfLinkedSavesIsNegative() {
            assertThatIllegalArgumentException()
                    .isThrownBy(() -> new PersistenceProperties(
                            Duration.ofSeconds(30),
                            Duration.ofMillis(-1),
                            Duration.ofSeconds(60),
                            Duration.ofSeconds(140)))
                    .withMessageContaining("l2nx.persistence.linked-share");
        }

        @ParameterizedTest(name = "{0} of {1}")
        @CsvSource({
            "PT0S, PT140S, last-saves-stall-timeout",
            "PT-1S, PT140S, last-saves-stall-timeout",
            "PT60S, PT0S, last-saves-timeout",
            "PT141S, PT140S, must not be longer than",
        })
        void constructor_shouldReject_whenTheStopCouldNotWaitThatWay(Duration stall, Duration total, String message) {
            assertThatIllegalArgumentException()
                    .isThrownBy(
                            () -> new PersistenceProperties(Duration.ofSeconds(30), Duration.ofMillis(5), stall, total))
                    .withMessageContaining(message);
        }
    }
}
