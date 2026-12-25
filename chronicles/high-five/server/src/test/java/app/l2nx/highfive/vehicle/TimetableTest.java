/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TimetableTest {
    @Test
    void run_shouldTryAStepAgain_untilItIsPossible_andBeginAnewAfterTheLast() {
        final List<String> steps = new ArrayList<>();
        final Timetable timetable = new Timetable(
                null,
                List.of(
                        (_, refused) -> {
                            steps.add("first " + refused);
                            return true;
                        },
                        (_, refused) -> {
                            steps.add("second " + refused);
                            return refused == 2;
                        }));

        for (int call = 0; call < 6; call++) {
            timetable.run();
        }

        assertThat(steps).containsExactly("first 0", "second 0", "second 1", "second 2", "first 0", "second 0");
    }
}
