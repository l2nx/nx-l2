/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.sevensigns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.sevensigns.SevenSignsFestival;
import app.l2nx.highfive.repository.sevensigns.model.SevenSignsPeriod;
import app.l2nx.highfive.sevensigns.view.FestivalsShown.Best;
import app.l2nx.highfive.sevensigns.view.FestivalsShown.Festival;
import app.l2nx.highfive.sevensigns.view.SealForecastShown;
import app.l2nx.highfive.sevensigns.view.SealForecastShown.Reason;
import app.l2nx.highfive.sevensigns.view.SealVotesShown;
import app.l2nx.highfive.sevensigns.view.StandingsShown;
import app.l2nx.highfive.sevensigns.view.StandingsShown.Standing;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

class SevenSignsWindowsTest {
    private static final int VIEWER = 7;

    private final SevenSigns signs = mock(SevenSigns.class);
    private final MockedStatic<SevenSigns> holder = mockStatic(SevenSigns.class);

    @BeforeEach
    void bindTheSigns() {
        holder.when(SevenSigns::getInstance).thenReturn(signs);
        when(signs.getCurrentPeriod()).thenReturn(SevenSigns.PERIOD_COMPETITION);
    }

    @AfterEach
    void closeHolder() {
        holder.close();
    }

    @Test
    void standings_shouldShareTheStones_andThePercent() {
        final Player viewer = mock(Player.class);
        when(viewer.getObjectId()).thenReturn(VIEWER);
        when(signs.getCurrentCycle()).thenReturn(9);
        when(signs.getPlayerCabal(VIEWER)).thenReturn(SevenSigns.CABAL_DAWN);
        when(signs.getPlayerSeal(VIEWER)).thenReturn(SevenSigns.SEAL_GNOSIS);
        when(signs.getPlayerStoneContrib(VIEWER)).thenReturn(11);
        when(signs.getPlayerAdenaCollect(VIEWER)).thenReturn(12);
        when(signs.getCurrentStoneScore(SevenSigns.CABAL_DUSK)).thenReturn(1_000.0);
        when(signs.getCurrentStoneScore(SevenSigns.CABAL_DAWN)).thenReturn(3_000.0);
        when(signs.getCurrentFestivalScore(SevenSigns.CABAL_DUSK)).thenReturn(60);
        when(signs.getCurrentFestivalScore(SevenSigns.CABAL_DAWN)).thenReturn(70);
        when(signs.getCurrentScore(SevenSigns.CABAL_DUSK)).thenReturn(100);
        when(signs.getCurrentScore(SevenSigns.CABAL_DAWN)).thenReturn(200);

        assertThat(SevenSignsWindows.standings(viewer))
                .isEqualTo(StandingsShown.builder()
                        .period(SevenSignsPeriod.COMPETITION)
                        .cycle(9)
                        .side(Cabal.DAWN)
                        .seal(SevenSigns.SEAL_GNOSIS)
                        .stones(11)
                        .ancientAdena(12)
                        .dusk(new Standing(125, 60, 100, 33))
                        .dawn(new Standing(375, 70, 200, 67))
                        .build());
    }

    @Test
    void standings_shouldBeZero_beforeAnybodyGaveAnything() {
        final StandingsShown shown = SevenSignsWindows.standings(mock(Player.class));

        assertThat(shown.dusk()).isEqualTo(new Standing(0, 0, 0, 0)).isEqualTo(shown.dawn());
    }

    @Test
    void festivals_shouldNameTheBestPartyOfEachSide() {
        final StatSet dusk = new StatSet();
        dusk.set("score", 9);
        dusk.set("members", "Al,Bo");
        final StatSet nobody = new StatSet();
        nobody.set("score", 0);
        nobody.set("members", "");
        final SevenSignsFestival festival = mock(SevenSignsFestival.class);
        for (int i = 0; i < SevenSignsFestival.FESTIVAL_LEVEL_SCORES.length; i++) {
            when(festival.getHighestScoreData(SevenSigns.CABAL_DUSK, i)).thenReturn(i == 0 ? dusk : nobody);
            when(festival.getHighestScoreData(SevenSigns.CABAL_DAWN, i)).thenReturn(nobody);
        }

        try (MockedStatic<SevenSignsFestival> festivals = mockStatic(SevenSignsFestival.class)) {
            festivals.when(SevenSignsFestival::getInstance).thenReturn(festival);

            assertThat(SevenSignsWindows.festivals().festivals())
                    .hasSize(5)
                    .startsWith(
                            new Festival(60, new Best(9, List.of("Al", "Bo")), new Best(0, List.of(""))),
                            new Festival(70, new Best(0, List.of("")), new Best(0, List.of(""))));
        }
    }

    @Test
    void seals_shouldShowThePartOfEachSide() {
        when(signs.getTotalMembers(SevenSigns.CABAL_DUSK)).thenReturn(3);
        when(signs.getSealProportion(1, SevenSigns.CABAL_DUSK)).thenReturn(2);
        when(signs.getSealOwner(1)).thenReturn(SevenSigns.CABAL_DAWN);

        assertThat(SevenSignsWindows.seals().seals())
                .containsExactly(
                        new SealVotesShown.Seal(1, Cabal.DAWN, 67, 0),
                        new SealVotesShown.Seal(2, Cabal.NONE, 0, 0),
                        new SealVotesShown.Seal(3, Cabal.NONE, 0, 0));
    }

    /** The last member of a side deleted its character: its vote is still there, and counts in the award. */
    @Test
    void forecast_shouldCountTheVotesOfASideWithoutMembers() {
        when(signs.getCabalHighestScore()).thenReturn(SevenSigns.CABAL_DAWN);
        when(signs.getSealProportion(1, SevenSigns.CABAL_DAWN)).thenReturn(1);

        assertThat(SevenSignsWindows.forecast().seals())
                .startsWith(new SealForecastShown.Seal(1, Cabal.DAWN, Reason.TAKEN));
        assertThat(SevenSignsWindows.seals().seals()).startsWith(new SealVotesShown.Seal(1, Cabal.NONE, 0, 0));
    }

    @ParameterizedTest(name = "owner {0}, winner {1}, dusk {2} %, dawn {3} %: {4}, {5}")
    @CsvSource({
        "NONE, NONE, 90, 90, NONE, TIE",
        "NONE, DAWN, 90, 35, DAWN, TAKEN",
        "NONE, DAWN, 90, 34, NONE, NOT_TAKEN",
        "NONE, DUSK, 35, 90, DUSK, TAKEN",
        "NONE, DUSK, 34, 90, NONE, NOT_TAKEN",
        "DAWN, NONE, 90, 10, DAWN, KEPT",
        "DAWN, NONE, 90, 9, NONE, TIE",
        "DAWN, DAWN, 90, 10, DAWN, KEPT",
        "DAWN, DAWN, 90, 9, NONE, LOST",
        "DAWN, DUSK, 35, 10, DUSK, TAKEN",
        "DAWN, DUSK, 34, 10, DAWN, KEPT",
        "DAWN, DUSK, 34, 9, NONE, LOST",
        "DUSK, NONE, 10, 90, DUSK, KEPT",
        "DUSK, NONE, 9, 90, NONE, TIE",
        "DUSK, DAWN, 10, 35, DAWN, TAKEN",
        "DUSK, DAWN, 10, 34, DUSK, KEPT",
        "DUSK, DAWN, 9, 34, NONE, LOST",
        "DUSK, DUSK, 10, 90, DUSK, KEPT",
        "DUSK, DUSK, 9, 90, NONE, LOST"
    })
    void forecast_shouldGiveASealByTheVotes(
            Cabal owner, Cabal winner, int dusk, int dawn, Cabal expected, Reason reason) {
        when(signs.getCabalHighestScore()).thenReturn(winner.ordinal());
        when(signs.getSealOwner(1)).thenReturn(owner.ordinal());
        when(signs.getTotalMembers(SevenSigns.CABAL_DUSK)).thenReturn(100);
        when(signs.getTotalMembers(SevenSigns.CABAL_DAWN)).thenReturn(100);
        when(signs.getSealProportion(1, SevenSigns.CABAL_DUSK)).thenReturn(dusk);
        when(signs.getSealProportion(1, SevenSigns.CABAL_DAWN)).thenReturn(dawn);

        final SealForecastShown shown = SevenSignsWindows.forecast();

        assertThat(shown.winner()).isEqualTo(winner);
        assertThat(shown.seals()).hasSize(3).startsWith(new SealForecastShown.Seal(1, expected, reason));
    }
}
