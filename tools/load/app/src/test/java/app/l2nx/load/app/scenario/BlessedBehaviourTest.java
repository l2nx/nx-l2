/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.seed.model.CharacterKit;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.IntentKind;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.intent.UseSkill;
import app.l2nx.load.bot.model.Position;
import java.time.Duration;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class BlessedBehaviourTest {
    private static final Position HERE = Position.builder().build();
    private static final Intent WALK = new MoveTo(HERE);

    private final FakeBot bot = new FakeBot(HERE);
    private final SplittableRandom random = new SplittableRandom(1);
    /** Walks at every step. */
    private final BlessedBehaviour behaviour =
            new BlessedBehaviour(new WalkBehaviour((here, random) -> here, Duration.ofSeconds(1)));

    @Nested
    class Next {
        @Test
        void next_shouldOnlyPlayItsPart_untilItDies() {
            assertThat(next()).isEqualTo(WALK);
            assertThat(next()).isEqualTo(WALK);
        }

        @Test
        void next_shouldBlessItselfOnce_afterItHasGotUp() {
            die();

            assertThat(next()).isEqualTo(blessing());
            bot.casting = true;
            assertThat(next()).as("during the cast").isNull();
            bot.casting = false;
            assertThat(next()).isEqualTo(WALK);
            assertThat(next()).isEqualTo(WALK);
        }

        @Test
        void next_shouldTryAgain_whenRefused_andPlayItsPartBetween() {
            die();

            assertThat(next()).isEqualTo(blessing());
            bot.failed.put(IntentKind.USE_SKILL, 1L);
            assertThat(next()).isEqualTo(WALK);
            assertThat(next()).isEqualTo(blessing());
            assertThat(next()).isEqualTo(WALK);
            assertThat(next()).isEqualTo(WALK);
        }
    }

    private void die() {
        bot.dead = true;
        next();
        bot.dead = false;
    }

    private Intent blessing() {
        return new UseSkill(CharacterKit.NOBLESSE_BLESSING, bot.selfObjectId());
    }

    private Intent next() {
        return behaviour.next(bot, random);
    }
}
