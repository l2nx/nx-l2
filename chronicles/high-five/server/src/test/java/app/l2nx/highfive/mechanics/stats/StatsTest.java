/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.stats;

import static app.l2nx.highfive.mechanics.stats.Modifier.always;
import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.enums.creature.Position;
import app.l2nx.highfive.mechanics.stats.Modifier.Op;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.lang.ref.WeakReference;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.DoubleUnaryOperator;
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
class StatsTest {
    private static final Stat STAT = Stat.POWER_ATTACK;
    private static final DoubleUnaryOperator DOUBLED = base -> base * 2;

    private final Stats stats = new Stats();
    private final Object weapon = new Object();
    private final Object buff = new Object();

    private void put(Object source, Modifier... modifiers) {
        WorldLoopExtension.runInPass(() -> stats.put(source, List.of(modifiers)));
    }

    private void remove(Object source) {
        WorldLoopExtension.runInPass(() -> stats.remove(source));
    }

    private double get(double base) {
        return get(base, null);
    }

    private double get(double base, Position side) {
        return WorldLoopExtension.callInPass(() -> stats.get(STAT, base, side, DOUBLED));
    }

    @Nested
    class Get {
        @Test
        void get_shouldBeTheFormulaOfTheBase_whenNothingChangesTheStat() {
            put(buff, always(Stat.POWER_DEFENCE, Op.ADD, 100));

            assertThat(get(10)).isEqualTo(20);
        }

        @Test
        void get_shouldCountWornItemsBeforeTheFormula_andBuffsAfterIt() {
            put(buff, always(STAT, Op.ADD, 7), always(STAT, Op.MUL, 1.5));
            put(weapon, always(STAT, Op.BASE, 5), always(STAT, Op.SET, 100));

            assertThat(get(10)).isEqualTo((100 + 5) * 2 * 1.5 + 7);
        }

        @Test
        void get_shouldKeepTheBaseOfTheReader_whenNoSourceReplacesIt() {
            put(buff, always(STAT, Op.MUL, 3));

            assertThat(get(10)).isEqualTo(60);
            assertThat(get(1)).isEqualTo(6);
        }

        @ParameterizedTest
        @CsvSource({"BACK, 40", "SIDE, 20", "FRONT, 20", ", 20"})
        void get_shouldCountASideOnly_whenTheReaderStandsThere(Position side, double expected) {
            put(buff, new Modifier(STAT, Op.MUL, 2, new When.From(EnumSet.of(Position.BACK))));

            assertThat(get(10, side)).isEqualTo(expected);
        }

        @Test
        void get_shouldAskTheStateAtEveryRead() {
            final AtomicBoolean lowHp = new AtomicBoolean();
            put(buff, new Modifier(STAT, Op.ADD, 5, new When.State(lowHp::get)));
            assertThat(get(10)).isEqualTo(20);

            lowHp.set(true);

            assertThat(get(10)).isEqualTo(25);
        }
    }

    @Nested
    class EquipmentChanged {
        @Test
        void equipmentChanged_shouldAskTheWornConditionsAgain() {
            final AtomicBoolean sword = new AtomicBoolean();
            put(buff, new Modifier(STAT, Op.MUL, 2, new When.Worn(sword::get)));
            assertThat(get(10)).isEqualTo(20);

            sword.set(true);
            WorldLoopExtension.runInPass(stats::equipmentChanged);

            assertThat(get(10)).isEqualTo(40);
        }
    }

    @Nested
    class Recheck {
        @Test
        void recheck_shouldNameAStatOnce_whenItsStateFlips() {
            final AtomicBoolean lowHp = new AtomicBoolean();
            put(buff, new Modifier(STAT, Op.ADD, 5, new When.State(lowHp::get)));
            get(10);
            assertThat(WorldLoopExtension.callInPass(stats::recheck)).isEmpty();

            lowHp.set(true);
            get(10);

            assertThat(WorldLoopExtension.callInPass(stats::recheck)).containsExactly(STAT);
            assertThat(WorldLoopExtension.callInPass(stats::recheck)).isEmpty();
        }
    }

    @Nested
    class Put {
        @Test
        void put_shouldReplaceWhatTheSourceGaveBefore() {
            put(weapon, always(STAT, Op.BASE, 5), always(Stat.CRITICAL_RATE, Op.ADD, 1));
            put(weapon, always(STAT, Op.BASE, 8));

            assertThat(get(10)).isEqualTo(36);
        }
    }

    @Nested
    class Remove {
        @Test
        void remove_shouldBringBackTheEarlierReplacement_whenTheLastOneGoes() {
            final Object secondWeapon = new Object();
            put(weapon, always(STAT, Op.SET, 100));
            put(secondWeapon, always(STAT, Op.SET, 300));
            assertThat(get(10)).isEqualTo(600);

            remove(secondWeapon);
            assertThat(get(10)).isEqualTo(200);

            remove(weapon);
            assertThat(get(10)).isEqualTo(20);
        }

        @Test
        void remove_shouldLeaveTheOtherSourcesOfTheStat() {
            put(weapon, always(STAT, Op.BASE, 5));
            put(buff, always(STAT, Op.MUL, 2), always(STAT, Op.ADD, 1));

            remove(weapon);

            assertThat(get(10)).isEqualTo(41);
        }

        @Test
        void remove_shouldLetGoOfTheCondition() throws InterruptedException {
            AtomicBoolean state = new AtomicBoolean(true);
            final WeakReference<AtomicBoolean> held = new WeakReference<>(state);
            put(buff, new Modifier(STAT, Op.ADD, 5, new When.State(state::get)));
            put(weapon, always(STAT, Op.ADD, 1));
            get(10);

            remove(buff);
            state = null;

            for (int i = 0; (i < 100) && (held.get() != null); i++) {
                System.gc();
                Thread.sleep(10);
            }
            assertThat(held.get()).isNull();
        }
    }
}
