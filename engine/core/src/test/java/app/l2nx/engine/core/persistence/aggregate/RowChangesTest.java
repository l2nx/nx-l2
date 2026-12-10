/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class RowChangesTest {
    @Nested
    class Of {
        static Stream<Arguments> cases() {
            return Stream.of(
                    Arguments.of(
                            "no change", Map.of("a", 1, "b", 2), Map.of("a", 1, "b", 2), Map.of(), Map.of(), Map.of()),
                    Arguments.of("changed value", Map.of("a", 1), Map.of("a", 5), Map.of(), Map.of("a", 5), Map.of()),
                    Arguments.of("new key", Map.of("a", 1), Map.of("a", 1, "b", 2), Map.of("b", 2), Map.of(), Map.of()),
                    Arguments.of(
                            "removed key", Map.of("a", 1, "b", 2), Map.of("a", 1), Map.of(), Map.of(), Map.of("b", 2)),
                    Arguments.of(
                            "inserts, updates and deletes",
                            Map.of("a", 1, "b", 2, "c", 3),
                            Map.of("a", 1, "b", 7, "d", 4),
                            Map.of("d", 4),
                            Map.of("b", 7),
                            Map.of("c", 3)));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("cases")
        void of_shouldGiveTheKeyedDifference(
                String name,
                Map<String, Integer> saved,
                Map<String, Integer> current,
                Map<String, Integer> inserts,
                Map<String, Integer> updates,
                Map<String, Integer> deletes) {
            final RowChanges<String, Integer> actual = RowChanges.of(saved, current);

            assertThat(actual.inserts()).isEqualTo(inserts);
            assertThat(actual.updates()).isEqualTo(updates);
            assertThat(actual.deletes()).isEqualTo(deletes);
            assertThat(actual.isEmpty()).isEqualTo(inserts.isEmpty() && updates.isEmpty() && deletes.isEmpty());
        }
    }
}
