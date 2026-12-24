/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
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

    /** @param fighting {@code false} while the participants still prepare */
    @Builder(toBuilder = true)
    public record Match(int stadium, CompetitionType type, boolean fighting, String first, String second) {
        private static Match of(OlympiadGameTask task) {
            final AbstractOlympiadGame game = task.getGame();
            return Match.builder()
                    .stadium(game.getStadiumId())
                    .type(game.getType())
                    .fighting(task.isRunning())
                    .first(game.getPlayerNames()[0])
                    .second(game.getPlayerNames()[1])
                    .build();
        }
    }
}
