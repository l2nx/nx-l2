/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.olympiad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.event.DomainEvent;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.OlympiadStadiumZone;
import app.l2nx.highfive.olympiad.OlympiadMatchFought;
import app.l2nx.highfive.olympiad.OlympiadSettings;
import app.l2nx.highfive.partition.DomainEvents;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

/** The scripts hear of each match once, with everybody who is still in the game. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.OLYMPIAD")
class OlympiadMatchFoughtTest {
    private final Participant one = participant("One");
    private final Participant two = participant("Two");

    private final ChangedSetting<OlympiadSettings> olympiadSettings =
            ChangedSetting.of(GameSettings.OLYMPIAD, new String[0]);

    @AfterEach
    void restore() {
        olympiadSettings.close();
    }

    private static Participant participant(String name) {
        final Participant participant = mock(Participant.class);
        final StatSet stats = new StatSet();
        stats.set(AbstractOlympiadGame.POINTS, 30);
        when(participant.getStats()).thenReturn(stats);
        when(participant.getName()).thenReturn(name);
        final Player player = mock(Player.class);
        when(player.isOnline()).thenReturn(true);
        when(player.getCurrentHp()).thenReturn(100.0);
        when(participant.getPlayer()).thenReturn(player);
        return participant;
    }

    private static void leaveTheGame(Participant participant) {
        when(participant.isDisconnected()).thenReturn(true);
        when(participant.getPlayer().isOnline()).thenReturn(false);
    }

    @ParameterizedTest(name = "the side {0} is gone")
    @ValueSource(ints = {1, 2})
    void match_shouldHaveAWinner_whenTheOtherSideIsGone(int gone) {
        leaveTheGame(gone == 1 ? one : two);

        assertThat(factsOf(() -> new OlympiadGameNonClassed(1, new Participant[] {one, two})))
                .containsExactly(OlympiadMatchFought.builder()
                        .type(CompetitionType.NON_CLASSED)
                        .winners(List.of((gone == 1 ? two : one).getPlayer()))
                        .losers(List.of())
                        .tied(List.of())
                        .build());
    }

    @ParameterizedTest(name = "the side {0} is dead")
    @ValueSource(ints = {1, 2})
    void match_shouldNameWinnerAndLoser(int dead) {
        final Participant loser = dead == 1 ? one : two;
        when(loser.getPlayer().isDead()).thenReturn(true);

        assertThat(factsOf(() -> new OlympiadGameNonClassed(1, new Participant[] {one, two})))
                .containsExactly(OlympiadMatchFought.builder()
                        .type(CompetitionType.NON_CLASSED)
                        .winners(List.of((dead == 1 ? two : one).getPlayer()))
                        .losers(List.of(loser.getPlayer()))
                        .tied(List.of())
                        .build());
    }

    @Test
    void match_shouldBeATie_whenNobodyIsBetter() {
        assertThat(factsOf(() -> new OlympiadGameNonClassed(1, new Participant[] {one, two})))
                .containsExactly(OlympiadMatchFought.builder()
                        .type(CompetitionType.NON_CLASSED)
                        .winners(List.of())
                        .losers(List.of())
                        .tied(List.of(one.getPlayer(), two.getPlayer()))
                        .build());
    }

    @Test
    void match_shouldNameNobody_whenBothAreGone() {
        leaveTheGame(one);
        leaveTheGame(two);

        assertThat(factsOf(() -> new OlympiadGameNonClassed(1, new Participant[] {one, two})))
                .hasSize(1)
                .allSatisfy(match -> assertThat(match.fighters()).isEmpty());
    }

    @Test
    void match_shouldBeNone_whenASideDidNotCome() {
        when(two.isDefaulted()).thenReturn(true);

        assertThat(factsOf(() -> new OlympiadGameNonClassed(1, new Participant[] {one, two})))
                .isEmpty();
    }

    @Test
    void matchOfTeams_shouldNameEveryMember() {
        final Participant[] first = {one, participant("One.1"), participant("One.2")};
        final Participant[] second = {two, participant("Two.1"), participant("Two.2")};
        for (Participant loser : second) {
            when(loser.getPlayer().isDead()).thenReturn(true);
        }

        assertThat(factsOf(() -> new OlympiadGameTeams(1, first, second)))
                .containsExactly(OlympiadMatchFought.builder()
                        .type(CompetitionType.TEAMS)
                        .winners(playersOf(first))
                        .losers(playersOf(second))
                        .tied(List.of())
                        .build());
    }

    @Test
    void matchOfTeams_shouldBeToldOnce_whenOneTeamIsGone() {
        final Participant[] first = {one, participant("One.1"), participant("One.2")};
        final Participant[] second = {two, participant("Two.1"), participant("Two.2")};
        for (Participant loser : second) {
            leaveTheGame(loser);
        }

        assertThat(factsOf(() -> new OlympiadGameTeams(1, first, second)))
                .hasSize(1)
                .allSatisfy(match -> assertThat(match.winners()).isEqualTo(playersOf(first)));
    }

    private static List<Player> playersOf(Participant[] team) {
        return List.of(team).stream().map(Participant::getPlayer).toList();
    }

    private static List<OlympiadMatchFought> factsOf(Supplier<AbstractOlympiadGame> game) {
        final List<OlympiadMatchFought> told = new ArrayList<>();
        final Olympiad olympiad = mock(Olympiad.class);
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<DomainEvents> events = mockStatic(DomainEvents.class);
                    MockedStatic<Olympiad> olympiads = mockStatic(Olympiad.class)) {
                olympiads.when(Olympiad::getInstance).thenReturn(olympiad);
                events.when(() -> DomainEvents.publish(any(DomainEvent.class))).thenAnswer(call -> {
                    told.add(call.getArgument(0));
                    return null;
                });
                game.get().validateWinner(mock(OlympiadStadiumZone.class));
            }
        });
        return told;
    }
}
