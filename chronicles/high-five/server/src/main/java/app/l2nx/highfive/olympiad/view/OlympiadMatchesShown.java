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
package app.l2nx.highfive.olympiad.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.mechanics.olympiad.AbstractOlympiadGame;
import app.l2nx.highfive.mechanics.olympiad.CompetitionType;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameManager;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameTask;
import java.util.List;
import java.util.stream.IntStream;
import lombok.Builder;

/** The matches that go on now, for one who may watch them. */
public record OlympiadMatchesShown(List<Match> matches) implements ViewEvent {
    public static OlympiadMatchesShown now() {
        final OlympiadGameManager stadiums = OlympiadGameManager.getInstance();
        return new OlympiadMatchesShown(IntStream.range(0, stadiums.getNumberOfStadiums())
                .mapToObj(stadiums::getOlympiadTask)
                .filter(task -> task.isGameStarted() && !task.isBattleFinished())
                .map(Match::of)
                .toList());
    }

    /** @param fighting {@code false} before the fight and after it */
    @Builder(toBuilder = true)
    public record Match(int stadium, CompetitionType type, boolean fighting, String first, String second) {
        private static Match of(OlympiadGameTask task) {
            final AbstractOlympiadGame game = task.getGame();
            return Match.builder()
                    .stadium(game.getStadiumId())
                    .type(game.getType())
                    .fighting(task.isBattleStarted())
                    .first(game.getPlayerNames()[0])
                    .second(game.getPlayerNames()[1])
                    .build();
        }
    }
}
