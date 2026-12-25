/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.olympiad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.OlympiadConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.OlympiadStadiumZone;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.olympiad.OnOlympiadMatchResult;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

/** The scripts hear of each match once. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("OlympiadConfig")
class OlympiadMatchToldTest {
    private final Participant one = participant("One");
    private final Participant two = participant("Two");

    private final int maxPoints = OlympiadConfig.OLYMPIAD_MAX_POINTS;
    private final int divider = OlympiadConfig.OLYMPIAD_DIVIDER_NON_CLASSED;

    @BeforeEach
    void aSideMayLosePoints() {
        OlympiadConfig.OLYMPIAD_MAX_POINTS = 10;
        OlympiadConfig.OLYMPIAD_DIVIDER_NON_CLASSED = 5;
    }

    @AfterEach
    void restore() {
        OlympiadConfig.OLYMPIAD_MAX_POINTS = maxPoints;
        OlympiadConfig.OLYMPIAD_DIVIDER_NON_CLASSED = divider;
    }

    private static Participant participant(String name) {
        final Participant participant = mock(Participant.class);
        final StatSet stats = new StatSet();
        stats.set(AbstractOlympiadGame.POINTS, 30);
        when(participant.getStats()).thenReturn(stats);
        when(participant.getName()).thenReturn(name);
        when(participant.getPlayer()).thenReturn(mock(Player.class));
        return participant;
    }

    @ParameterizedTest(name = "the side {0} is gone")
    @ValueSource(ints = {1, 2})
    void match_shouldBeToldOnce_whenOneSideIsGone(int gone) {
        final Participant loser = gone == 1 ? one : two;
        final Participant winner = gone == 1 ? two : one;
        when(loser.isDisconnected()).thenReturn(true);

        assertThat(toldOfTheMatch())
                .containsExactly(OnOlympiadMatchResult.builder()
                        .winner(winner)
                        .loser(loser)
                        .competitionType(CompetitionType.NON_CLASSED)
                        .build());
    }

    @Test
    void match_shouldBeToldOnceToEach_whenBothAreGone() {
        when(one.isDisconnected()).thenReturn(true);
        when(two.isDisconnected()).thenReturn(true);

        assertThat(toldOfTheMatch())
                .extracting(OnOlympiadMatchResult::winner, OnOlympiadMatchResult::loser)
                .containsExactly(tuple(null, one), tuple(null, two));
    }

    private List<OnOlympiadMatchResult> toldOfTheMatch() {
        final EventDispatcher dispatcher = mock(EventDispatcher.class);
        when(dispatcher.hasListener(any(), any(ListenersContainer.class))).thenReturn(true);
        final Olympiad olympiad = mock(Olympiad.class);
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<EventDispatcher> dispatchers = mockStatic(EventDispatcher.class);
                    MockedStatic<Olympiad> olympiads = mockStatic(Olympiad.class)) {
                dispatchers.when(EventDispatcher::getInstance).thenReturn(dispatcher);
                olympiads.when(Olympiad::getInstance).thenReturn(olympiad);
                new OlympiadGameNonClassed(1, new Participant[] {one, two})
                        .validateWinner(mock(OlympiadStadiumZone.class));
            }
        });

        final ArgumentCaptor<IBaseEvent> told = ArgumentCaptor.forClass(IBaseEvent.class);
        verify(dispatcher, atLeast(1)).notifyEventAsync(told.capture(), any(ListenersContainer.class));
        return told.getAllValues().stream()
                .map(OnOlympiadMatchResult.class::cast)
                .toList();
    }
}
