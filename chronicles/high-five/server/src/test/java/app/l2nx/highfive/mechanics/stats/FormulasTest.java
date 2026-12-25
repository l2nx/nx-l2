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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.combat.HigherMonsterSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.Armor;
import app.l2nx.highfive.entity.item.holders.Elementals;
import app.l2nx.highfive.entity.item.type.ArmorType;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ResourceLock("GeneralConfig")
@ResourceLock("GameSettings.COMBAT")
@ResourceLock("GameSettings.HIGHER_MONSTERS")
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
    class CalcShldUse {
        /** The setting is the number of rolls out of a hundred that stop the blow altogether. */
        @ParameterizedTest(name = "a roll of {0}: {1}")
        @CsvSource({"9, true", "10, false"})
        void calcShldUse_shouldStopTenBlowsOfAHundredAltogether(int roll, boolean expected) {
            final Creature attacker = mock(Creature.class);
            final Creature target = mock(Creature.class);
            final Armor shield = mock(Armor.class);
            when(shield.getItemType()).thenReturn(ArmorType.SHIELD);
            when(target.getSecondaryWeaponItem()).thenReturn(shield);
            when(target.getDEX()).thenReturn(30);
            when(target.calcStat(eq(Stat.SHIELD_RATE), anyDouble(), any(), any()))
                    .thenReturn(20.0);
            when(target.calcStat(eq(Stat.SHIELD_DEFENCE_ANGLE), anyDouble(), any(), any()))
                    .thenReturn(240.0);
            final RandomGenerator dice = mock(RandomGenerator.class);
            when(dice.nextInt(100)).thenReturn(roll);

            try (ChangedSetting<?> _ = ChangedSetting.of(GameSettings.COMBAT, "perfect-block=10");
                    MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class)) {
                clock.when(ClockBridge::random).thenReturn(dice);

                assertThat(Formulas.calcShldUse(attacker, target, null, false) == Formulas.SHIELD_DEFENSE_PERFECT_BLOCK)
                        .isEqualTo(expected);
            }
        }
    }

    /** The first number of each list is for the smallest gap, the last one for every larger gap too. */
    @Nested
    class AgainstHigherMonsters {
        private static Attackable monster(int level) {
            final Attackable monster = mock(Attackable.class);
            when(monster.getLevel()).thenReturn(level);
            return monster;
        }

        private static Player player(int level) {
            final Player player = mock(Player.class);
            when(player.getLevel()).thenReturn(level);
            return player;
        }

        private static double[] damage(Attackable monster, Player player) {
            return new double[] {
                Formulas.penaltyOfDamage(player, monster, HigherMonsterSettings::damage),
                Formulas.penaltyOfDamage(player, monster, HigherMonsterSettings::criticalDamage),
                Formulas.penaltyOfDamage(player, monster, HigherMonsterSettings::skillDamage)
            };
        }

        @ParameterizedTest(name = "{0} levels: {1} of a blow, {2} of a critical one, {3} of a skill")
        @CsvSource({
            "-3, 1, 1, 1",
            "1, 1, 1, 1",
            "2, 0.7, 0.75, 0.8",
            "3, 0.6, 0.65, 0.7",
            "4, 0.6, 0.6, 0.65",
            "5, 0.55, 0.58, 0.62",
            "6, 0.55, 0.58, 0.62",
            "40, 0.55, 0.58, 0.62"
        })
        void penaltyOfDamage_shouldFollowTheGapOfLevels(int gap, double blow, double critical, double skill) {
            assertThat(damage(monster(80), player(80 - gap))).containsExactly(blow, critical, skill);
        }

        @ParameterizedTest(name = "{0} levels: {1} times as often")
        @CsvSource({"2, 1", "3, 2.5", "4, 3.0", "5, 3.25", "6, 3.5", "7, 3.5", "40, 3.5"})
        void penaltyOfResistance_shouldFollowTheGapOfLevels(int gap, double expected) {
            assertThat(Formulas.penaltyOfResistance(player(80 - gap), monster(80)))
                    .isEqualTo(expected);
        }

        @Test
        void penalties_shouldBeOnlyForPlayers_againstCommonMonstersOfTheUpperLevels() {
            final Attackable boss = monster(80);
            when(boss.isRaid()).thenReturn(true);
            final Attackable minion = monster(80);
            when(minion.isRaidMinion()).thenReturn(true);

            assertThat(damage(monster(77), player(60))).containsOnly(1);
            assertThat(damage(monster(78), player(60))).doesNotContain(1);
            assertThat(damage(boss, player(60))).containsOnly(1);
            assertThat(damage(minion, player(60))).containsOnly(1);
            assertThat(damage(monster(80), null)).containsOnly(1);
            assertThat(Formulas.penaltyOfResistance(player(60), monster(77))).isEqualTo(1);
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
