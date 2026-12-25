/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.AI.Lindvior;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LindviorTest {
    @ParameterizedTest(name = "after {0}: {1}")
    @CsvSource({
        "2026-12-20T12:00, 2026-12-22T18:58",
        "2026-12-22T18:57, 2026-12-22T18:58",
        "2026-12-22T18:58, 2026-12-25T18:58",
        "2026-12-24T23:59, 2026-12-25T18:58",
        "2026-12-25T18:58, 2026-12-29T18:58",
        "2026-12-26T00:00, 2026-12-29T18:58"
    })
    void visit_shouldBeOnTheNextTuesdayOrFriday(LocalDateTime moment, LocalDateTime visit) {
        assertThat(Lindvior.visitAfter(moment.atZone(ZoneOffset.UTC))).isEqualTo(visit.atZone(ZoneOffset.UTC));
    }
}
