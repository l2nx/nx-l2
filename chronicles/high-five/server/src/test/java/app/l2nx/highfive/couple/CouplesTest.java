/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.couple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CouplesTest {
    private static final long COUPLE = 5;

    private final Player first = WorldTestObjects.player(1);
    private final Player second = WorldTestObjects.player(2);
    private final Couple couple = mock(Couple.class);
    private final CoupleManager manager = mock(CoupleManager.class);

    @BeforeEach
    void setUp() {
        when(couple.getId()).thenReturn(COUPLE);
        when(couple.getPlayer1Id()).thenReturn(1);
        when(couple.getPlayer2Id()).thenReturn(2);
        when(manager.getCouple(COUPLE)).thenReturn(couple);
        when(manager.getCouples()).thenReturn(List.of(couple));
    }

    private void inWorld(Runnable body) {
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<World> world = mockStatic(World.class);
                    MockedStatic<CoupleManager> managers = mockStatic(CoupleManager.class)) {
                world.when(() -> World.getPlayer(1)).thenReturn(first);
                world.when(() -> World.getPlayer(2)).thenReturn(second);
                managers.when(CoupleManager::getInstance).thenReturn(manager);
                body.run();
            }
        });
    }

    @Nested
    class AnswerProposal {
        @Test
        void answerProposal_shouldMakeTheCouple_whenTheAskedAccepts() {
            inWorld(() -> {
                Couples.propose(first, second);
                Couples.answerProposal(second, true);

                assertThat(Couples.hasProposal(second)).isFalse();
            });

            verify(manager).createCouple(first, second);
        }

        @Test
        void answerProposal_shouldOnlyTellTheSuitor_whenTheAskedDeclines() {
            inWorld(() -> {
                Couples.propose(first, second);
                Couples.answerProposal(second, false);

                assertThat(Couples.hasProposal(second)).isFalse();
            });

            verifyNoInteractions(manager);
            verify(first).tell(ServerText.ENGAGEMENT_DENIED);
        }

        @Test
        void answerProposal_shouldMakeNoCouple_whenTheAnswerComesLongAfterTheQuestion(ManualGameClock clock) {
            inWorld(() -> Couples.propose(first, second));
            clock.advance(Duration.ofMinutes(1));

            inWorld(() -> Couples.answerProposal(second, true));

            verifyNoInteractions(manager);
        }
    }

    @Nested
    class Marry {
        @Test
        void marry_shouldMarryBothAndEndTheirVows() {
            inWorld(() -> {
                Couples.engage(first, couple);
                Couples.engage(second, couple);
                Couples.giveVow(first);
                when(couple.getMaried()).thenReturn(true);

                Couples.marry(second, first);

                assertThat(List.of(Couples.isMarried(first), Couples.isMarried(second)))
                        .containsOnly(true);
                assertThat(Couples.hasGivenVow(first)).isFalse();
            });

            verify(couple).marry();
        }
    }

    @Nested
    class HasProposal {
        @Test
        void hasProposal_shouldEnd_whenTheClientHasClosedTheQuestion(ManualGameClock clock) {
            inWorld(() -> {
                Couples.propose(first, second);
                assertThat(Couples.hasProposal(second)).isTrue();
            });
            clock.advance(Duration.ofMillis(Couples.PROPOSAL_MILLIS));

            inWorld(() -> assertThat(Couples.hasProposal(second)).isFalse());
        }
    }

    @Nested
    class Entered {
        @Test
        void entered_shouldFindTheCoupleAndTellThePartner_forBothSides() {
            when(couple.getMaried()).thenReturn(true);

            inWorld(() -> {
                new Couples().entered(second);

                assertThat(Couples.partnerOf(second)).isEqualTo(1);
                assertThat(Couples.coupleOf(second)).isEqualTo(COUPLE);
                assertThat(Couples.isMarried(second)).isTrue();
            });

            verify(first).tell(ServerText.PARTNER_LOGGED_IN);
        }

        @Test
        void entered_shouldDoNothing_whenThePlayerIsSingle() {
            final Player single = WorldTestObjects.player(3);

            inWorld(() -> {
                new Couples().entered(single);

                assertThat(Couples.isInCouple(single)).isFalse();
            });

            verify(first, never()).tell(any(TextKey.class));
        }
    }
}
