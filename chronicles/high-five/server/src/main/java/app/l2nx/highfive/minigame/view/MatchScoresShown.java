/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame.view;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.entity.actor.Player;
import java.util.List;
import java.util.Map;

/** The points of those who fight each for itself, in the order given. */
public record MatchScoresShown(MatchPhase phase, List<Score> scores) implements ViewEvent {
    /** The client has no room for more. */
    private static final int MOST_SHOWN = 25;

    public record Score(String name, int points) {}

    public static MatchScoresShown of(MatchPhase phase, Map<Player, Integer> scores) {
        return new MatchScoresShown(
                phase,
                scores.entrySet().stream()
                        .limit(MOST_SHOWN)
                        .map(score -> new Score(score.getKey().getName(), score.getValue()))
                        .toList());
    }
}
