/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.app.seed.model.CharacterKit;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.UseSkill;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.observation.ObjectSeen;
import app.l2nx.load.bot.observation.PartyMemberShown;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class HealerBehaviourTest {
    private static final Position HERE = Position.builder().build();

    /** Between two casts lie 3 s, six slots. */
    private static final int CAST = 6;

    private final FakeBot bot = new FakeBot(HERE);
    private final HealerBehaviour healer = new HealerBehaviour((here, random) -> here, _ -> true);

    @Nested
    class Next {
        @Test
        void next_shouldHealWhoIsHurtMostOfItsParty() {
            member(1, 70, false);
            member(2, 30, false);
            member(3, 100, false);

            assertThat(casts(1)).containsExactly(heal(2));
        }

        @Test
        void next_shouldHealNobody_whenNobodyIsHurt_orOnlyOneOutOfSight() {
            member(1, 90, false);
            member(2, 30, false);
            bot.visible.remove(2);

            assertThat(casts(4)).isEmpty();
        }

        @Test
        void next_shouldRaiseTheDeadFirst_andAskAgainOnlyAfterAPause() {
            member(1, 30, false);
            member(2, 0, true);

            assertThat(casts(3)).containsExactly(raise(2), heal(1), raise(2));
        }

        @Test
        void next_shouldAskTheOnlyDeadAgain_whenThereIsNobodyToHeal() {
            member(2, 0, true);

            assertThat(casts(3)).containsExactly(raise(2), raise(2));
        }
    }

    private void member(int id, int hp, boolean dead) {
        bot.see(ObjectSeen.builder()
                .objectId(id)
                .kind(ObjectSeen.Kind.CHARACTER)
                .position(HERE)
                .dead(dead)
                .build());
        bot.party.add(PartyMemberShown.builder().objectId(id).hp(hp).maxHp(100).build());
    }

    private static Intent heal(int id) {
        return new UseSkill(CharacterKit.GREATER_BATTLE_HEAL, id);
    }

    private static Intent raise(int id) {
        return new UseSkill(CharacterKit.RESURRECTION, id);
    }

    private List<Intent> casts(int turns) {
        final SplittableRandom random = new SplittableRandom(1);
        final List<Intent> intents = new ArrayList<>();
        for (int i = 0; i < turns * CAST; i++) {
            if (healer.next(bot, random) instanceof UseSkill cast) {
                intents.add(cast);
            }
        }
        return intents;
    }
}
