/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.olympiad.command;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.olympiad.Hero;
import app.l2nx.highfive.mechanics.olympiad.OlympiadGameManager;
import app.l2nx.highfive.mechanics.olympiad.Spectators;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.olympiad.view.OlympiadMatchesShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.rank.Ranks;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class OlympiadHandlersTest {
    private final Player player = mock(Player.class);

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void leave_shouldTakeOutAViewerOnly(boolean watches) {
        try (MockedStatic<Spectators> spectators = mockStatic(Spectators.class)) {
            WorldLoopExtension.runInPass(() -> {
                if (watches) {
                    Observers.begin(player);
                }
                new LeaveOlympiadMatchHandler().handle(player, LeaveOlympiadMatch.INSTANCE);
            });

            spectators.verify(() -> Spectators.leave(player), times(watches ? 1 : 0));
        }
    }

    @Test
    void show_shouldAnswer_alsoWithoutAMatch() {
        try (MockedStatic<OlympiadGameManager> managers = mockStatic(OlympiadGameManager.class)) {
            managers.when(OlympiadGameManager::getInstance).thenReturn(mock(OlympiadGameManager.class));

            new ShowOlympiadMatchesHandler().handle(player, ShowOlympiadMatches.INSTANCE);
        }

        verify(player).tell(new OlympiadMatchesShown(List.of()));
    }

    @ParameterizedTest(name = "hero {0}, {1} characters: {2}")
    @CsvSource({"true, 300, true", "true, 301, false", "false, 5, false"})
    void setHeroWords_shouldTakeWordsOfALimitedLength_fromAHeroOnly(boolean hero, int length, boolean taken) {
        final String words = "a".repeat(length);
        WorldLoopExtension.runInPass(() -> Ranks.keep(player, false, hero));
        final Hero heroes = mock(Hero.class);

        try (MockedStatic<Hero> _ = heroes(heroes)) {
            WorldLoopExtension.runInPass(() -> new SetHeroWordsHandler().handle(player, new SetHeroWords(words)));
        }

        verify(heroes, taken ? times(1) : never()).setHeroMessage(player, words);
    }

    @Test
    void setHeroWords_shouldForgetThem_whenNoneAreLeft() {
        WorldLoopExtension.runInPass(() -> Ranks.keep(player, false, true));
        final Hero heroes = mock(Hero.class);

        try (MockedStatic<Hero> _ = heroes(heroes)) {
            WorldLoopExtension.runInPass(() -> new SetHeroWordsHandler().handle(player, new SetHeroWords(null)));
        }

        verify(heroes).setHeroMessage(player, null);
    }

    private static MockedStatic<Hero> heroes(Hero heroes) {
        final MockedStatic<Hero> holder = mockStatic(Hero.class);
        holder.when(Hero::getInstance).thenReturn(heroes);
        return holder;
    }
}
