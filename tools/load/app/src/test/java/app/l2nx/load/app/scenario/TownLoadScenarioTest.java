/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.seed.model.CharacterKit;
import app.l2nx.load.app.seed.model.CharacterPlan;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.UseSkill;
import app.l2nx.load.scenario.LoadBehaviour;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class TownLoadScenarioTest {
    private static final int BOTS = 200;
    private static final Duration WALK_EVERY = Duration.ofSeconds(4);
    private static final Duration MINUTE = Duration.ofMinutes(1);

    @Test
    void behaviour_shouldGiveEachRoleItsShareAmongBothKits() {
        final TownLoadScenario scenario = new TownLoadScenario(20, WALK_EVERY, 10);
        final List<Integer> walkers = new ArrayList<>();
        final List<Integer> buffers = new ArrayList<>();

        for (int index = 0; index < BOTS; index++) {
            final List<Intent> actual = minute(scenario, index);
            if (actual.isEmpty()) {
                continue;
            }
            final UseSkill skill = new UseSkill(CharacterKit.of(index).townSkillId());
            if (actual.getFirst() instanceof MoveTo) {
                assertThat(actual).hasOnlyElementsOfType(MoveTo.class).hasSizeBetween(14, 15);
                walkers.add(index);
            } else {
                assertThat(actual).containsOnly(skill).hasSizeBetween(14, 15);
                buffers.add(index);
            }
        }

        assertThat(walkers).hasSize(40);
        assertThat(buffers).hasSize(20);
        assertThat(walkers.stream().map(CharacterKit::of).distinct()).hasSize(2);
        assertThat(buffers.stream().map(CharacterKit::of).distinct()).hasSize(2);
    }

    @Test
    void mustSucceed_shouldNameOnlyWhatSomebodyDoes() {
        assertThat(new TownLoadScenario(0, WALK_EVERY, 0).mustSucceed()).isEmpty();
        assertThat(new TownLoadScenario(10, WALK_EVERY, 0).mustSucceed()).containsExactly(IntentKind.MOVE_TO);
        assertThat(new TownLoadScenario(0, WALK_EVERY, 10).mustSucceed()).containsExactly(IntentKind.USE_SKILL);
    }

    private static List<Intent> minute(TownLoadScenario scenario, int index) {
        final FakeBot bot = new FakeBot(CharacterPlan.RING_CENTER);
        bot.index = index;
        final LoadBehaviour behaviour = scenario.behaviour(bot);
        final List<Intent> intents = new ArrayList<>();
        if (behaviour.schedule().isEmpty()) {
            return intents;
        }
        final SplittableRandom random = new SplittableRandom(index);
        final long turns = MINUTE.dividedBy(behaviour.schedule().get().interval());
        for (int turn = 0; turn < turns; turn++) {
            final Intent intent = behaviour.next(bot, random);
            if (intent != null) {
                intents.add(intent);
            }
        }
        return intents;
    }
}
