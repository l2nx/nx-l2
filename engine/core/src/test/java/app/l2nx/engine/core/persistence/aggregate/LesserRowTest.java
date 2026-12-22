/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.persistence.aggregate;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import lombok.Builder;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class LesserRowTest {
    private static final Row STORED =
            Row.builder().id(1).count(100).enchant(3).place("BAG").slot(7).build();

    /** As the items: a count above nothing, a place that decides whether there is a slot, an enchant and a name. */
    @Builder(toBuilder = true)
    private record Row(int id, long count, int enchant, String name, String place, Integer slot) {
        private boolean taken() {
            return (count > 0)
                    && (enchant >= 0)
                    && !"".equals(name)
                    && (place != null)
                    && !place.equals("NOWHERE")
                    && (place.equals("BAG") == (slot != null));
        }
    }

    private static Row lesser(Row row, Row base) {
        return LesserRow.of(row, List.of(base), Row::taken);
    }

    @Nested
    class Of {
        @Test
        void of_shouldKeepAllButTheBadColumn() {
            final Row row = STORED.toBuilder()
                    .count(40)
                    .enchant(-1)
                    .name("Edge")
                    .place("WAREHOUSE")
                    .slot(null)
                    .build();

            assertThat(lesser(row, STORED)).isEqualTo(row.toBuilder().enchant(3).build());
        }

        @Test
        void of_shouldTakeEachGoodColumn_whenSeveralAreBad() {
            final Row row =
                    STORED.toBuilder().count(40).enchant(-1).name("").slot(8).build();

            assertThat(lesser(row, STORED))
                    .isEqualTo(STORED.toBuilder().count(40).slot(8).build());
        }

        /** The place and the slot are right only together, so neither is taken alone. */
        @Test
        void of_shouldKeepTiedColumnsAsStored_whenSeveralAreBad() {
            final Row row = STORED.toBuilder()
                    .count(40)
                    .enchant(-1)
                    .name("")
                    .place("WAREHOUSE")
                    .slot(null)
                    .build();

            assertThat(lesser(row, STORED))
                    .isEqualTo(STORED.toBuilder().count(40).build());
        }

        @Test
        void of_shouldTakeTheRowWhole_whenNothingOfItIsBad() {
            final Row row = STORED.toBuilder().count(40).build();

            assertThat(lesser(row, STORED)).isSameAs(row);
        }

        @Test
        void of_shouldFallBackToTheNextBase_whenTheFirstIsBad() {
            final Row row = STORED.toBuilder()
                    .count(40)
                    .enchant(-1)
                    .place("NOWHERE")
                    .slot(null)
                    .build();
            final Row nowhere = STORED.toBuilder().place("NOWHERE").build();
            final Row warehouse =
                    STORED.toBuilder().place("WAREHOUSE").slot(null).build();

            assertThat(LesserRow.of(row, List.of(nowhere, warehouse), Row::taken))
                    .isEqualTo(warehouse.toBuilder().count(40).build());
        }

        @Test
        void of_shouldTakeNothing_whenTheBaseIsBadToo() {
            final Row base = STORED.toBuilder().place("NOWHERE").build();

            assertThat(lesser(base.toBuilder().enchant(-1).build(), base)).isNull();
        }
    }

    @Nested
    class Missing {
        @Test
        void missing_shouldNameTheColumnsThatWereNotWritten() {
            final Row row = STORED.toBuilder().enchant(-1).name("").count(40).build();

            assertThat(LesserRow.missing(row, lesser(row, STORED))).isEqualTo("enchant=-1, name=");
            assertThat(LesserRow.missing(row, null)).isEqualTo(row.toString());
        }
    }
}
