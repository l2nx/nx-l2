/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class BattleLoadScenarios {
    @Bean
    BattleLoadScenario battle() {
        return BattleLoadScenario.NORMAL;
    }

    @Bean
    BattleLoadScenario heavyBattle() {
        return BattleLoadScenario.HEAVY;
    }

    @Bean
    BattleLoadScenario boss() {
        return BattleLoadScenario.BOSS;
    }

    @Bean
    BattleLoadScenario gathering() {
        return BattleLoadScenario.GATHERING;
    }
}
