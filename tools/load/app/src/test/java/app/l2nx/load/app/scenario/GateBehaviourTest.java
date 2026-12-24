/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.seed.model.CharacterKit;
import app.l2nx.load.bot.intent.Attack;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.UseItem;
import app.l2nx.load.bot.intent.UseSkill;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.observation.DoorSeen;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class GateBehaviourTest {
    private static final int DOOR = 23220001;
    private static final int OBJECT = 55;
    private static final CharacterKit KIT = CharacterKit.of(0);
    private static final Position FRONT = Position.builder().x(0).build();
    private static final Position BEFORE = Position.builder().x(2_000).build();

    private final FakeBot bot = new FakeBot(BEFORE);
    private int fallen;
    private final GateBehaviour gate = new GateBehaviour(DOOR, BEFORE, KIT, () -> fallen++);

    @Nested
    class Next {
        @Test
        void next_shouldWalkUpFirst_sinceNobodySeesTheGateFromFarAway() {
            bot.position = FRONT;

            assertThat(steps(15)).containsOnlyOnce(new MoveTo(BEFORE)).allMatch(new MoveTo(BEFORE)::equals);
            bot.position = BEFORE;
            assertThat(steps(1)).as("not seen yet").isEmpty();
            stands(true);
            assertThat(steps(1)).containsExactly(new Attack(OBJECT));
        }

        @Test
        void next_shouldStrikeOnce_andUseItsSkillNowAndThen() {
            stands(true);

            assertThat(steps(33))
                    .startsWith(new Attack(OBJECT))
                    .containsOnlyOnce(new Attack(OBJECT))
                    .filteredOn(new UseSkill(KIT.skillId())::equals)
                    .hasSizeBetween(4, 5);
        }

        @Test
        void next_shouldStrikeAgain_whenTheBlowFailed() {
            stands(true);
            steps(1);
            bot.failed.put(IntentKind.ATTACK, 1L);

            assertThat(steps(1)).containsExactly(new Attack(OBJECT));
        }

        @Test
        void next_shouldDrink_whenItRunsOutOfMp() {
            stands(true);
            steps(1);
            bot.mp = 0;

            assertThat(steps(8)).hasSize(2).allMatch(new UseItem(CharacterKit.MANA_POTION)::equals);
        }

        @Test
        void next_shouldTellThatTheGateFell_onlyOfOneItStruck() {
            stands(false);
            assertThat(steps(5)).isEmpty();
            assertThat(fallen).as("before the siege puts it up").isZero();

            stands(true);
            steps(3);
            stands(false);

            assertThat(steps(1)).isEmpty();
            assertThat(fallen).isEqualTo(1);
        }
    }

    private void stands(boolean standing) {
        bot.doors.put(DOOR, new DoorSeen(DOOR, OBJECT, standing));
    }

    private List<Intent> steps(int count) {
        final SplittableRandom random = new SplittableRandom(1);
        final List<Intent> intents = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            final Intent intent = gate.next(bot, random);
            if (intent != null) {
                intents.add(intent);
            }
        }
        return intents;
    }
}
