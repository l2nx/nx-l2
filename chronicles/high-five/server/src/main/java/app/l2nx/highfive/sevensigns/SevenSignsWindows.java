/*
 * SPDX-FileCopyrightText: L2J Mobius contributors
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 *
 * This file is part of the L2J Mobius project.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package app.l2nx.highfive.sevensigns;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.mechanics.sevensigns.SevenSignsFestival;
import app.l2nx.highfive.repository.sevensigns.model.SevenSignsPeriod;
import app.l2nx.highfive.sevensigns.view.FestivalsShown;
import app.l2nx.highfive.sevensigns.view.FestivalsShown.Best;
import app.l2nx.highfive.sevensigns.view.FestivalsShown.Festival;
import app.l2nx.highfive.sevensigns.view.SealForecastShown;
import app.l2nx.highfive.sevensigns.view.SealVotesShown;
import app.l2nx.highfive.sevensigns.view.StandingsShown;
import app.l2nx.highfive.sevensigns.view.StandingsShown.Standing;
import app.l2nx.highfive.util.StatSet;
import java.util.List;
import java.util.stream.IntStream;

public final class SevenSignsWindows {
    private static final int SEALS = 3;
    /** What the stones of both sides are worth together: as much as all festivals. */
    private static final int WORTH_OF_THE_STONES = 500;

    private SevenSignsWindows() {}

    public static StandingsShown standings(Player viewer) {
        final SevenSigns signs = SevenSigns.getInstance();
        final int handle = viewer.getObjectId();
        return StandingsShown.builder()
                .period(period())
                .cycle(signs.getCurrentCycle())
                .side(cabal(signs.getPlayerCabal(handle)))
                .seal(signs.getPlayerSeal(handle))
                .stones(signs.getPlayerStoneContrib(handle))
                .ancientAdena(signs.getPlayerAdenaCollect(handle))
                .dusk(standing(Cabal.DUSK))
                .dawn(standing(Cabal.DAWN))
                .build();
    }

    private static Standing standing(Cabal side) {
        final SevenSigns signs = SevenSigns.getInstance();
        final double stones =
                signs.getCurrentStoneScore(SevenSigns.CABAL_DUSK) + signs.getCurrentStoneScore(SevenSigns.CABAL_DAWN);
        final int total = signs.getCurrentScore(SevenSigns.CABAL_DUSK) + signs.getCurrentScore(SevenSigns.CABAL_DAWN);
        return Standing.builder()
                .stones(share(signs.getCurrentStoneScore(side.ordinal()), stones, WORTH_OF_THE_STONES))
                .festivals(signs.getCurrentFestivalScore(side.ordinal()))
                .total(signs.getCurrentScore(side.ordinal()))
                .percent(share(signs.getCurrentScore(side.ordinal()), total, 100))
                .build();
    }

    private static int share(double part, double whole, int of) {
        return whole == 0 ? 0 : Math.round(((float) part / (float) whole) * of);
    }

    public static FestivalsShown festivals() {
        return new FestivalsShown(
                period(),
                IntStream.range(0, SevenSignsFestival.FESTIVAL_LEVEL_SCORES.length)
                        .mapToObj(festival -> new Festival(
                                SevenSignsFestival.FESTIVAL_LEVEL_SCORES[festival],
                                best(Cabal.DUSK, festival),
                                best(Cabal.DAWN, festival)))
                        .toList());
    }

    private static Best best(Cabal side, int festival) {
        final StatSet data = SevenSignsFestival.getInstance().getHighestScoreData(side.ordinal(), festival);
        return new Best(data.getInt("score"), List.of(data.getString("members").split(",")));
    }

    public static SealVotesShown seals() {
        final SevenSigns signs = SevenSigns.getInstance();
        final int dusk = signs.getTotalMembers(SevenSigns.CABAL_DUSK);
        final int dawn = signs.getTotalMembers(SevenSigns.CABAL_DAWN);
        return new SealVotesShown(
                period(),
                IntStream.rangeClosed(1, SEALS)
                        .mapToObj(seal -> new SealVotesShown.Seal(
                                seal,
                                cabal(signs.getSealOwner(seal)),
                                votes(seal, Cabal.DUSK, dusk),
                                votes(seal, Cabal.DAWN, dawn)))
                        .toList());
    }

    /** @return in percent of the members of the side */
    private static int votes(int seal, Cabal side, int members) {
        return share(SevenSigns.getInstance().getSealProportion(seal, side.ordinal()), members, 100);
    }

    public static SealForecastShown forecast() {
        final SevenSigns signs = SevenSigns.getInstance();
        final Cabal winner = cabal(signs.getCabalHighestScore());
        // The votes of a deleted character stay, so a side may have some without a member. The award counts them too.
        final int dusk = Math.max(1, signs.getTotalMembers(SevenSigns.CABAL_DUSK));
        final int dawn = Math.max(1, signs.getTotalMembers(SevenSigns.CABAL_DAWN));
        return new SealForecastShown(
                period(),
                winner,
                IntStream.rangeClosed(1, SEALS)
                        .mapToObj(seal -> SealRule.next(
                                seal,
                                cabal(signs.getSealOwner(seal)),
                                winner,
                                votes(seal, Cabal.DUSK, dusk),
                                votes(seal, Cabal.DAWN, dawn)))
                        .toList());
    }

    private static SevenSignsPeriod period() {
        return SevenSignsPeriod.values()[SevenSigns.getInstance().getCurrentPeriod()];
    }

    private static Cabal cabal(int number) {
        return Cabal.values()[number];
    }
}
