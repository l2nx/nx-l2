/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.templates;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.util.StatSet;
import java.util.Map;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ResourceLock("GameSettings.NPC_MULTIPLIERS")
class NpcTemplateTest {
    @ParameterizedTest(name = "{0}: {1} HP, sees {2} far")
    @CsvSource({
        "Monster, 2000, 300",
        "RaidBoss, 3000, 300",
        "GrandBoss, 3000, 300",
        "Guard, 4000, 300",
        "Defender, 1000, 600",
        "Folk, 1000, 300"
    })
    void template_shouldTakeTheMultipliersOfItsKind(String type, int hp, int aggroRange) {
        try (ChangedSetting<?> _ = ChangedSetting.of(
                GameSettings.NPC_MULTIPLIERS,
                "monster.hp=2",
                "raid-boss.hp=3",
                "guard.hp=4",
                "defender.aggro-range=2")) {
            final NpcTemplate actual =
                    new NpcTemplate(new StatSet(Map.of("id", 1, "type", type, "baseHpMax", 1_000, "aggroRange", 300)));

            assertThat(actual.getBaseHpMax()).isEqualTo(hp);
            assertThat(actual.getAggroRange()).isEqualTo(aggroRange);
        }
    }
}
