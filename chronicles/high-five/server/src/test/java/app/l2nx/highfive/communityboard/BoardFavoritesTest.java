/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.communityboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.engine.core.persistence.query.OwnerQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.communityboard.repository.BoardFavoriteRepository;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class BoardFavoritesTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);

    private final BoardFavoriteRepository rows = DATA.repository(BoardFavoriteRepository.class);
    private final BoardFavorites favorites = new BoardFavorites(
            rows, new BoardQueries(new OwnerQueries(new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)))));
    private final Player character = player();
    private final Player stranger = player();

    @Test
    void add_shouldRenameThePageAndMoveItUp_whenTheCharacterHasIt() {
        rows.save(character.getCharacterId(), "Home", "_bbshome", NOW.minusSeconds(20), 50);
        rows.save(character.getCharacterId(), "Clan", "_bbsclan", NOW.minusSeconds(10), 50);

        rows.save(character.getCharacterId(), "Start", "_bbshome", NOW, 50);

        assertThat(list(character)).extracting(BoardFavorite::title).containsExactly("Start", "Clan");
    }

    @Test
    void add_shouldRefuseAnotherPageOnly_whenTheCharacterHasAllItsPages() {
        for (int i = 0; i < BoardFavorites.MAX_PER_CHARACTER; i++) {
            assertThat(add("_bbsclan_clanhome;" + i)).isTrue();
        }

        assertThat(add("_bbshome")).isFalse();
        assertThat(add("_bbsclan_clanhome;0")).isTrue();

        assertThat(BoardFavoritesTest.<Integer>ask(answer -> favorites.count(character, answer)))
                .isEqualTo(BoardFavorites.MAX_PER_CHARACTER);
    }

    @Test
    void delete_shouldRemoveThePageOfTheCharacterOnly() {
        add("_bbshome");
        final int id = list(character).getFirst().id();

        BoardFavoritesTest.<List<BoardFavorite>>ask(answer -> favorites.delete(stranger, id, answer));
        assertThat(list(character)).hasSize(1);

        assertThat(BoardFavoritesTest.<List<BoardFavorite>>ask(answer -> favorites.delete(character, id, answer)))
                .isEmpty();
    }

    private static Player player() {
        final UUID characterId = insertCharacter();
        final Player player = mock(Player.class);
        when(player.getCharacterId()).thenReturn(characterId);
        return player;
    }

    private boolean add(String bypass) {
        return ask(answer -> favorites.add(character, "Page", bypass, answer));
    }

    private List<BoardFavorite> list(Player owner) {
        return ask(answer -> favorites.list(owner, answer));
    }

    private static <T> T ask(Consumer<Consumer<T>> question) {
        final List<T> answers = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> question.accept(answers::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
        assertThat(answers).hasSize(1);
        return answers.getFirst();
    }
}
