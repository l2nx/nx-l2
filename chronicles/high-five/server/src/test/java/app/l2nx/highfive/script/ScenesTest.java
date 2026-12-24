/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.MovieHolder;
import app.l2nx.highfive.network.enums.Movie;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ScenesTest {
    @Test
    void movie_shouldBeOneForAllWhoSeeIt() {
        final Player first = mock(Player.class);
        final Player second = mock(Player.class);

        new Scenes().forPlayers(List.of(first, second)).movie(Movie.SC_BOSS_FREYA_FORCED_DEFEAT);

        final ArgumentCaptor<MovieHolder> shown = ArgumentCaptor.forClass(MovieHolder.class);
        verify(first).playMovie(shown.capture());
        verify(second).playMovie(shown.getValue());
        assertThat(shown.getValue().getMovie()).isEqualTo(Movie.SC_BOSS_FREYA_FORCED_DEFEAT);
        assertThat(shown.getValue().getPlayers()).containsExactly(first, second);
    }
}
