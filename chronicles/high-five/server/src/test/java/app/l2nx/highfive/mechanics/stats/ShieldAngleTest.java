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
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.type.ArmorType;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ResourceLock("GameSettings.COMBAT")
// The first use of BaseStat reads statBonus.xml under ServerConfig.DATAPACK_ROOT.
@ResourceLock(value = "ServerConfig", mode = ResourceAccessMode.READ)
class ShieldAngleTest {
    private static final double HEADINGS_IN_A_DEGREE = 65_536 / 360.0;

    private final Creature attacker = mock(Creature.class);
    private final Creature defender = mock(Creature.class);

    @Nested
    class CalcShldUse {
        @ParameterizedTest(name = "looks to {0}, attacked from {1}: {2}")
        @CsvSource({
            "350, 10, true",
            "10, 350, true",
            "0, 301, true",
            "0, 299, false",
            "0, 59, true",
            "0, 61, false",
            "90, 31, true",
            "180, 0, false"
        })
        void calcShldUse_shouldCoverSixtyDegreesToBothSides(int look, int direction, boolean expected) {
            assertThat(blocks(look, direction, 0)).isEqualTo(expected);
        }

        @ParameterizedTest(name = "attacked from {0}")
        @ValueSource(ints = {0, 90, 180, 270})
        void calcShldUse_shouldCoverEveryDirection_whenTheStatGivesTheRestOfTheCircle(int direction) {
            assertThat(blocks(0, direction, 240)).isTrue();
        }
    }

    /** The dice let the shield block whenever it is asked. */
    private boolean blocks(int look, int direction, double moreAngle) {
        final Armor shield = mock(Armor.class);
        when(shield.getItemType()).thenReturn(ArmorType.SHIELD);
        when(defender.getSecondaryWeaponItem()).thenReturn(shield);
        when(defender.getDEX()).thenReturn(30);
        when(defender.calcStat(eq(Stat.SHIELD_RATE), anyDouble(), any(), any())).thenReturn(20.0);
        when(defender.calcStat(eq(Stat.SHIELD_DEFENCE_ANGLE), anyDouble(), any(), any()))
                .thenReturn(moreAngle);
        when(defender.getHeading()).thenReturn((int) Math.round(look * HEADINGS_IN_A_DEGREE));
        when(defender.calculateDirectionTo(attacker)).thenReturn((double) direction);

        try (ChangedSetting<?> _ = ChangedSetting.of(GameSettings.COMBAT, "perfect-block=10");
                MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class)) {
            clock.when(ClockBridge::random).thenReturn(mock(RandomGenerator.class));

            return Formulas.calcShldUse(attacker, defender, null, false) != Formulas.SHIELD_DEFENSE_FAILED;
        }
    }
}
