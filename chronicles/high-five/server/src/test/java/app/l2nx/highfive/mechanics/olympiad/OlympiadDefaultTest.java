/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.olympiad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.OlympiadConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.OlympiadStadiumZone;
import app.l2nx.highfive.olympiad.view.OlympiadMatchDecided;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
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

/** A side that does not come to its match. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("OlympiadConfig")
class OlympiadDefaultTest {
    private static final int GAME = 7;

    private final OlympiadStadiumZone stadium = mock(OlympiadStadiumZone.class);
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

    private static Participant participant(int side, boolean defaulted) {
        final Participant participant = mock(Participant.class);
        final StatSet stats = new StatSet();
        stats.set(AbstractOlympiadGame.POINTS, 30);
        when(participant.getStats()).thenReturn(stats);
        when(participant.getName()).thenReturn("Noble" + side);
        when(participant.isDefaulted()).thenReturn(defaulted);
        when(participant.getPlayer()).thenReturn(mock(Player.class));
        doAnswer(change -> {
                    stats.set(
                            AbstractOlympiadGame.POINTS,
                            stats.getInt(AbstractOlympiadGame.POINTS) + change.<Integer>getArgument(1));
                    return null;
                })
                .when(participant)
                .updateStat(eq(AbstractOlympiadGame.POINTS), anyInt());
        return participant;
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void result_shouldNameTheSideThatCame_withItsPointsAsTheyWere(int absent) {
        WorldLoopExtension.runInPass(() -> new OlympiadGameNonClassed(
                        GAME, new Participant[] {participant(1, absent == 1), participant(2, absent == 2)})
                .validateWinner(stadium));

        assertDecidedAgainst(absent);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2})
    void resultOfTeams_shouldNameTheSideThatCame_withItsPointsAsTheyWere(int absent) {
        WorldLoopExtension.runInPass(() -> {
            final OlympiadGameTeams game = new OlympiadGameTeams(GAME, team(1), team(2));
            game.teamOneDefaulted = absent == 1;
            game.teamTwoDefaulted = absent == 2;
            game.validateWinner(stadium);
        });

        assertDecidedAgainst(absent);
    }

    /** Both teams lose their connection: each member is shown its own loss, and what it is left with. */
    @Test
    void resultOfTeams_shouldShowWhatEachLost_whenNeitherStayed() {
        final Participant[] one = team(1);
        final Participant[] two = team(2);
        Stream.of(one, two)
                .flatMap(Stream::of)
                .forEach(member -> when(member.isDisconnected()).thenReturn(true));
        one[0].getStats().set(AbstractOlympiadGame.POINTS, 5);

        WorldLoopExtension.runInPass(() -> new OlympiadGameTeams(GAME, one, two).validateWinner(stadium));

        final ArgumentCaptor<OlympiadMatchDecided> decided = ArgumentCaptor.forClass(OlympiadMatchDecided.class);
        verify(stadium).tell(decided.capture());
        final OlympiadMatchDecided result = decided.getValue();
        assertThat(Stream.of(result.winners(), result.losers()).flatMap(List::stream))
                .containsExactlyInAnyOrderElementsOf(Stream.of(rows(5, one), rows(30, two))
                        .flatMap(List::stream)
                        .toList());
    }

    @Test
    void result_shouldBeATieOfBoth_whenBothAreGone() {
        WorldLoopExtension.runInPass(() -> new OlympiadGameNonClassed(
                        GAME, new Participant[] {participant(1, false), participant(2, false)})
                .validateWinner(stadium));

        final ArgumentCaptor<OlympiadMatchDecided> decided = ArgumentCaptor.forClass(OlympiadMatchDecided.class);
        verify(stadium).tell(decided.capture());
        final OlympiadMatchDecided result = decided.getValue();
        assertThat(result.tie()).isTrue();
        assertThat(Stream.of(result.winners(), result.losers()).flatMap(List::stream))
                .hasSize(2)
                .allSatisfy(noble -> {
                    assertThat(noble.currentPoints()).isEqualTo(30);
                    assertThat(noble.diffPoints()).isZero();
                });
    }

    private static List<OlympiadInfo> rows(int pointsOfTheFirst, Participant[] team) {
        return IntStream.range(0, team.length)
                .mapToObj(i -> {
                    final int left = team[i].getStats().getInt(AbstractOlympiadGame.POINTS);
                    return OlympiadInfo.builder()
                            .name(team[i].getName())
                            .currentPoints(left)
                            .diffPoints(left - (i == 0 ? pointsOfTheFirst : 30))
                            .build();
                })
                .toList();
    }

    private static Participant[] team(int side) {
        final Participant[] team = {participant(side, false), participant(side, false), participant(side, false)};
        for (int i = 1; i < team.length; i++) {
            when(team[i].getName()).thenReturn("Noble" + side + "." + i);
        }
        return team;
    }

    private void assertDecidedAgainst(int absent) {
        final ArgumentCaptor<OlympiadMatchDecided> decided = ArgumentCaptor.forClass(OlympiadMatchDecided.class);
        verify(stadium).tell(decided.capture());
        final OlympiadMatchDecided result = decided.getValue();
        assertThat(result.tie()).isFalse();
        assertThat(result.winnerSide()).isEqualTo(3 - absent);
        // The client names the team by the first of them.
        assertThat(result.winners().getFirst().name()).isEqualTo("Noble" + (3 - absent));
        assertThat(result.winners()).allSatisfy(winner -> {
            assertThat(winner.currentPoints()).isEqualTo(30);
            assertThat(winner.diffPoints()).isZero();
        });
        assertThat(result.losers()).isNotEmpty().allSatisfy(loser -> {
            assertThat(loser.currentPoints()).isEqualTo(20);
            assertThat(loser.diffPoints()).isEqualTo(-10);
        });
    }
}
