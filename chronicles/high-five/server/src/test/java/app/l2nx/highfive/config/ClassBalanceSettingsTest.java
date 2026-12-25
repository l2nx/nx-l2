// SPDX-FileCopyrightText: 2026 L2NX contributors
// SPDX-License-Identifier: Apache-2.0
package app.l2nx.highfive.config;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ResourceLock("GameSettings.CLASS_BALANCE")
class ClassBalanceSettingsTest {
    @ParameterizedTest
    @CsvSource({"ARCHMAGE, 1.1", "ELVEN_FIGHTER, 0.5", "DUELIST, 1"})
    void factorOf_shouldBeThatOfTheClass_andOneForAClassWithoutAny(PlayerClass playerClass, float expected) {
        try (ChangedSetting<?> _ = ChangedSetting.of(
                GameSettings.CLASS_BALANCE,
                "pvp.magic.critical-damage.archmage=1.1",
                "pvp.magic.critical-damage.elven-fighter=0.5",
                "pve.magic.critical-damage.duelist=3")) {
            final float actual = ClassBalanceSettings.factorOf(
                    GameSettings.CLASS_BALANCE.get().pvp().magic().criticalDamage(), playerClass);

            assertThat(actual).isEqualTo(expected);
        }
    }
}
