/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.stats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.item.holders.Elementals;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ResourceLock("GeneralConfig")
class FormulasTest {
    private final boolean enabled = GeneralConfig.ENABLE_FALLING_DAMAGE;

    @BeforeEach
    void enable() {
        GeneralConfig.ENABLE_FALLING_DAMAGE = true;
    }

    @AfterEach
    void restore() {
        GeneralConfig.ENABLE_FALLING_DAMAGE = enabled;
    }

    @Nested
    class CalcAttributeBonus {
        /** Without an elemental weapon the question works out six stats. */
        @Test
        void calcAttributeBonus_shouldAskForTheElementOnce() {
            final Creature attacker = mock(Creature.class);
            final Creature target = mock(Creature.class);
            when(attacker.getAttackElement()).thenReturn(Elementals.WATER);
            when(attacker.getAttackElementValue(Elementals.WATER)).thenReturn(300);
            when(target.getDefenseElementValue(Elementals.WATER)).thenReturn(300);

            assertThat(Formulas.calcAttributeBonus(attacker, target, null)).isEqualTo(1);
            verify(attacker).getAttackElement();
        }
    }

    @Nested
    class CalcFallDam {
        @ParameterizedTest(name = "{0} units with {1} HP: {2}")
        @CsvSource({
            "-1,5000,0",
            "0,5000,0",
            "999,5001,4995",
            "32000,67108,2147456",
            "32000,67109,2147488",
            "40000,200000,8000000"
        })
        void calcFallDam_shouldGrowWithTheHeightAndTheHp(int height, int maxHp, double expected) {
            final Creature creature = mock(Creature.class);
            when(creature.getMaxHp()).thenReturn(maxHp);
            when(creature.calcStat(eq(Stat.FALL), anyDouble(), any(), any())).thenAnswer(call -> call.getArgument(1));

            assertThat(Formulas.calcFallDam(creature, height)).isEqualTo(expected);
        }
    }
}
