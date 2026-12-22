/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.stats;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.item.type.CrystalType;
import app.l2nx.highfive.entity.item.type.WeaponType;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EnchantBonusTest {
    @Nested
    class Defence {
        @ParameterizedTest
        @CsvSource({"0, 0", "3, 3", "4, 6", "16, 42"})
        void defence_shouldTripleTheStep_afterPlusThree(int enchant, int expected) {
            assertThat(EnchantBonus.defence(enchant)).isEqualTo(expected);
        }
    }

    @Nested
    class MagicAttack {
        @ParameterizedTest
        @CsvSource({"S, 3, 12", "S, 4, 20", "A, 4, 15", "C, 1, 3", "D, 4, 10", "NONE, 3, 6"})
        void magicAttack_shouldFollowTheGrade(CrystalType grade, int enchant, int expected) {
            assertThat(EnchantBonus.magicAttack(grade, enchant)).isEqualTo(expected);
        }
    }

    @Nested
    class PhysicalAttack {
        @ParameterizedTest
        @CsvSource({
            "S, BOW, true, 10", "S, CROSSBOW, true, 7", "S, SWORD, true, 6", "S, SWORD, false, 5",
            "A, BOW, true, 8", "A, CROSSBOW, true, 6", "A, SWORD, true, 5", "A, SWORD, false, 4",
            "B, BOW, true, 6", "B, CROSSBOW, true, 5", "C, SWORD, true, 4", "C, SWORD, false, 3",
            "D, BOW, true, 4", "D, CROSSBOW, true, 3", "D, SWORD, true, 2", "NONE, SWORD, false, 2"
        })
        void physicalAttack_shouldAddOneStepPerLevelUpToThree_andTwoAfter(
                CrystalType grade, WeaponType type, boolean twoHanded, int step) {
            assertThat(EnchantBonus.physicalAttack(grade, type, twoHanded, 3)).isEqualTo(3 * step);
            assertThat(EnchantBonus.physicalAttack(grade, type, twoHanded, 5)).isEqualTo(7 * step);
        }
    }
}
