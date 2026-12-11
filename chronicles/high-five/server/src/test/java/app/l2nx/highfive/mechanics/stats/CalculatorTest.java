/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.stats;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.mechanics.stats.functions.FuncAdd;
import app.l2nx.highfive.mechanics.stats.functions.FuncMul;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CalculatorTest {
    private static final int ADD_ORDER = 0x40;
    private static final int MUL_ORDER = 0x30;

    private final Object owner = new Object();

    @Nested
    class With {
        @Test
        void with_shouldRunTheFunctionsByOrder_whenAddedOutOfOrder() {
            final Calculator calculator = Calculator.of(new FuncAdd(Stat.POWER_ATTACK, ADD_ORDER, owner, 10, null))
                    .with(new FuncMul(Stat.POWER_ATTACK, MUL_ORDER, owner, 2, null));

            assertThat(calculator.calc(null, null, null, 1)).isEqualTo(12);
        }

        // Creatures share calculators, so a change must never reach the one another creature holds.
        @Test
        void with_shouldLeaveTheCalculatorItWasCalledOnUnchanged() {
            final Calculator shared = Calculator.of(new FuncAdd(Stat.POWER_ATTACK, ADD_ORDER, owner, 10, null));

            shared.with(new FuncMul(Stat.POWER_ATTACK, MUL_ORDER, owner, 2, null));

            assertThat(shared.size()).isEqualTo(1);
            assertThat(shared.calc(null, null, null, 1)).isEqualTo(11);
        }
    }

    @Nested
    class WithoutOwner {
        @Test
        void withoutOwner_shouldDropEveryFunctionOfTheOwnerOnly() {
            final Object other = new Object();
            final Calculator calculator = Calculator.of(new FuncAdd(Stat.POWER_ATTACK, ADD_ORDER, owner, 10, null))
                    .with(new FuncMul(Stat.POWER_ATTACK, MUL_ORDER, other, 2, null))
                    .with(new FuncAdd(Stat.POWER_ATTACK, ADD_ORDER, owner, 5, null));

            final Calculator actual = calculator.withoutOwner(owner);

            assertThat(actual.size()).isEqualTo(1);
            assertThat(actual.calc(null, null, null, 1)).isEqualTo(2);
            assertThat(calculator.size()).isEqualTo(3);
        }

        @Test
        void withoutOwner_shouldReturnTheSameCalculator_whenTheOwnerHasNoFunction() {
            final Calculator calculator = Calculator.of(new FuncAdd(Stat.POWER_ATTACK, ADD_ORDER, owner, 10, null));

            assertThat(calculator.withoutOwner(new Object())).isSameAs(calculator);
        }
    }
}
