/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class AggregateIdsTest {
    @Nested
    class Named {
        @Test
        void named_shouldBeTheNameBasedUuidOfTypeAndId() {
            final UUID actual = AggregateIds.named("castle", 5);

            assertThat(actual).isEqualTo(UUID.nameUUIDFromBytes("castle:5".getBytes(StandardCharsets.UTF_8)));
        }

        @Test
        void named_shouldBeTheNameBasedUuidOfTheType_whenTheTypeHasOneAggregate() {
            final UUID actual = AggregateIds.named("territory-war");

            assertThat(actual).isEqualTo(UUID.nameUUIDFromBytes("territory-war".getBytes(StandardCharsets.UTF_8)));
        }

        @Test
        void named_shouldDiffer_whenTheTypeDiffersForTheSameId() {
            final UUID actual = AggregateIds.named("fort", 5);

            assertThat(actual).isNotEqualTo(AggregateIds.named("castle", 5));
        }
    }
}
