/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.combat;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class VitalsTest {
    private final Vitals vitals = new Vitals();

    @ParameterizedTest(name = "{0} of at most 100: {1}")
    @CsvSource({"-1, 0", "0, 0", "0.4, 0.4", "100, 100", "101, 100"})
    void set_shouldStayBetweenZeroAndTheLimit(double value, double expected) {
        WorldLoopExtension.runInPass(() -> {
            vitals.setHp(value, 100);
            vitals.setMp(value, 100);
            vitals.setCp(value, 100);

            assertThat(vitals.hp()).isEqualTo(expected);
            assertThat(vitals.mp()).isEqualTo(expected);
            assertThat(vitals.cp()).isEqualTo(expected);
        });
    }

    @Test
    void isLying_shouldHoldForTheDeadAndForWhoPlaysDead() {
        WorldLoopExtension.runInPass(() -> {
            assertThat(vitals.isLying()).isFalse();
            vitals.setPlayingDead(true);
            assertThat(vitals.isLying()).isTrue();
            assertThat(vitals.isDead()).isFalse();
            vitals.setPlayingDead(false);
            vitals.setDead(true);
            assertThat(vitals.isLying()).isTrue();
        });
    }

    /** 1,000 HP on a bar of 352 pixels: a step is 2.84 HP. */
    @Nested
    class Bar {
        @Test
        void hasMoved_shouldBeAskedOfEachStepOnce() {
            WorldLoopExtension.runInPass(() -> {
                vitals.beginBars(1000, 1000, 1000);

                assertThat(moves(1000, 1000, 998, 997, 996, 995, 994.4, 994.3, 994.2))
                        .containsExactly(true, false, false, true, false, false, false, true, false);
            });
        }

        @Test
        void hasMoved_shouldAnswerForTheWayUpToo() {
            WorldLoopExtension.runInPass(() -> {
                vitals.beginBars(1000, 1000, 1000);

                assertThat(moves(500, 501, 502, 503, 999, 1000, 1000))
                        .containsExactly(true, false, false, true, true, true, false);
            });
        }

        @ParameterizedTest(name = "{0} of {1}")
        @CsvSource({"1, 1000", "0, 1000", "300, 351"})
        void hasMoved_shouldAlwaysHold_nearDeathAndOnAShortBar(double value, double max) {
            WorldLoopExtension.runInPass(() -> {
                vitals.beginBars(max, max, max);
                vitals.setHp(value, max);

                assertThat(List.of(vitals.hasHpBarMoved(max), vitals.hasHpBarMoved(max)))
                        .containsOnly(true);
            });
        }

        @Test
        void hasMoved_shouldAlwaysHold_whenTheBarWasNeverBegun() {
            WorldLoopExtension.runInPass(
                    () -> assertThat(moves(1000, 1000, 999)).containsOnly(true));
        }

        @Test
        void bars_shouldNotMoveEachOther() {
            WorldLoopExtension.runInPass(() -> {
                vitals.beginBars(1000, 1000, 1000);
                vitals.setHp(500, 1000);
                vitals.setMp(999, 1000);
                vitals.setCp(999, 1000);

                assertThat(List.of(vitals.hasHpBarMoved(1000), vitals.hasMpBarMoved(1000), vitals.hasCpBarMoved(1000)))
                        .containsExactly(true, false, false);
            });
        }

        private List<Boolean> moves(double... values) {
            return Arrays.stream(values)
                    .mapToObj(value -> {
                        vitals.setHp(value, 1000);
                        return vitals.hasHpBarMoved(1000);
                    })
                    .toList();
        }
    }
}
