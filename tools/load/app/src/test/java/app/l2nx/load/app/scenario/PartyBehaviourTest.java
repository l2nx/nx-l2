/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.app.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.load.bot.intent.AcceptInvitation;
import app.l2nx.load.bot.intent.Intent;
import app.l2nx.load.bot.intent.InviteToParty;
import app.l2nx.load.bot.intent.MoveTo;
import app.l2nx.load.bot.model.Position;
import app.l2nx.load.bot.model.Union;
import app.l2nx.load.bot.observation.PartyMemberShown;
import app.l2nx.load.scenario.LoadBehaviour;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class PartyBehaviourTest {
    private static final Position HERE = Position.builder().build();

    private final FakeBot bot = new FakeBot(HERE);
    /** Walks at every step, once a second. */
    private final LoadBehaviour part = new WalkBehaviour((here, random) -> here, Duration.ofSeconds(1));

    @Nested
    class Next {
        @Test
        void next_shouldInviteInTurn_whoIsMissing_andPlayItsPartBetween() {
            final PartyBehaviour leader = leader();
            assertThat(steps(leader, 4)).containsExactly(walk(), invite(5), walk(), invite(6));
            joined(5);

            assertThat(steps(leader, 4)).containsExactly(walk(), invite(7), walk(), invite(6));
        }

        @Test
        void next_shouldPlayItsPartEverySecondTime_whenItsStepsAreFarApart() {
            final LoadBehaviour slow = new WalkBehaviour((here, random) -> here, Duration.ofSeconds(4));
            final PartyBehaviour leader = new PartyBehaviour(List.of(5), String::valueOf, slow);

            assertThat(steps(leader, 4))
                    .containsExactly(new InviteToParty("5"), walk(), new InviteToParty("5"), walk());
        }

        @Test
        void next_shouldOnlyPlayItsPart_onceEverybodyIsIn() {
            joined(5);
            joined(6);
            joined(7);

            assertThat(steps(leader(), 10)).containsOnly(walk());
        }

        @Test
        void next_shouldAccept_whenItIsInvited() {
            final PartyBehaviour member = new PartyBehaviour(List.of(), String::valueOf, part);
            assertThat(steps(member, 5)).containsOnly(walk());
            bot.invitation = Union.PARTY;

            assertThat(steps(member, 1)).containsExactly(new AcceptInvitation(Union.PARTY));
        }
    }

    private PartyBehaviour leader() {
        return new PartyBehaviour(List.of(5, 6, 7), index -> "s" + index, part);
    }

    private void joined(int loadBot) {
        bot.party.add(PartyMemberShown.builder()
                .objectId(100 + loadBot)
                .loadBot(loadBot)
                .build());
    }

    private static Intent invite(int index) {
        return new InviteToParty("s" + index);
    }

    private static Intent walk() {
        return new MoveTo(HERE);
    }

    private List<Intent> steps(LoadBehaviour behaviour, int count) {
        final SplittableRandom random = new SplittableRandom(1);
        final List<Intent> intents = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            intents.add(behaviour.next(bot, random));
        }
        return intents;
    }
}
