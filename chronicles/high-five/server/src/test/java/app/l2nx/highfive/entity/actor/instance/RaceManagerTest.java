/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.minigame.MonsterRaceManager;
import app.l2nx.highfive.minigame.MonsterRaceManager.RaceState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.MONSTER_RACE")
class RaceManagerTest {
    private final RaceManager seller = mock(RaceManager.class, CALLS_REAL_METHODS);
    private final MonsterRaceManager races = mock(MonsterRaceManager.class);
    private final Player player = mock(Player.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void openTheTrack() {
        doReturn(30_995).when(seller).getId();
        doReturn("data/html/default/30995-5.htm").when(seller).getHtmlPath(anyInt(), anyInt());
        when(races.getRaceNumber()).thenReturn(7);
        when(races.getOdds()).thenReturn(Collections.nCopies(8, 1.5));
        final Npc[] runners = Stream.generate(() -> mock(Npc.class, RETURNS_DEEP_STUBS))
                .limit(8)
                .toArray(Npc[]::new);
        when(races.getMonsters()).thenReturn(runners);
        final MockedStatic<MonsterRaceManager> raceBridge = mockStatic(MonsterRaceManager.class);
        statics.add(raceBridge);
        raceBridge.when(MonsterRaceManager::getInstance).thenReturn(races);
        final HtmCache pages = mock(HtmCache.class);
        when(pages.getHtm(any(), any())).thenReturn("<html>Race 1race.</html>");
        final MockedStatic<HtmCache> pageBridge = mockStatic(HtmCache.class);
        statics.add(pageBridge);
        pageBridge.when(HtmCache::getInstance).thenReturn(pages);
    }

    @AfterEach
    void close() {
        statics.forEach(MockedStatic::close);
    }

    @Nested
    class ShowOdds {
        /** The odds stay after the finish, while the number is that of the next race already. */
        @ParameterizedTest(name = "{0}: race {1}")
        @CsvSource({"RACE_END, 6", "WAITING, 7", "STARTING_RACE, 7"})
        void showOdds_shouldNameTheRaceOfTheOdds(RaceState state, int expected) {
            when(races.getCurrentRaceState()).thenReturn(state);

            WorldLoopExtension.runInPass(() -> seller.onBypassFeedback(player, "ShowOdds"));

            final ArgumentCaptor<HtmlDialog> shown = ArgumentCaptor.captor();
            verify(player).showHtml(shown.capture());
            assertThat(shown.getValue().getHtml()).contains("Race " + expected + ".");
        }
    }
}
