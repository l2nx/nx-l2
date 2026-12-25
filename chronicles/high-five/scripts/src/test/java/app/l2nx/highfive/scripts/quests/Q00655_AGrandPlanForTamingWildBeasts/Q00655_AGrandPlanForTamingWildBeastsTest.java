/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00655_AGrandPlanForTamingWildBeasts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.CHSiegeManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00655_AGrandPlanForTamingWildBeastsTest {
    private static final String NAME = "Q00655_AGrandPlanForTamingWildBeasts";
    private static final int MESSENGER = 35627;
    private static final int CRYSTAL = 8084;
    private static final int LICENSE = 8293;

    private final Quests quests = new Quests();
    private final Bag bag = new Bag();
    private final ScriptPlay play = new ScriptPlay(new Q00655_AGrandPlanForTamingWildBeasts(quests, bag));
    private final Player player = play.player();

    @AfterEach
    void tearDown() {
        play.close();
    }

    private void tame(Player tamer) {
        WorldLoopExtension.runInPass(() -> Q00655_AGrandPlanForTamingWildBeasts.giveCrystals(tamer, quests, bag));
    }

    @ParameterizedTest(name = "{0} clans are registered")
    @CsvSource({"4, 35627-01.htm, 1", "5, 35627-00.htm, 0"})
    void messenger_shouldSendOff_untilFiveClansAreRegistered(int clans, String page, int started) {
        final CHSiegeManager halls = mock(CHSiegeManager.class, RETURNS_DEEP_STUBS);
        when(halls.getSiegableHall(63).getSiege().getAttackerCount()).thenReturn(clans);
        try (MockedStatic<CHSiegeManager> manager = mockStatic(CHSiegeManager.class)) {
            manager.when(CHSiegeManager::getInstance).thenReturn(halls);

            play.talk(player, MESSENGER);
        }

        assertThat(play.pagesOf(player)).containsExactly(page);
        assertThat(WorldLoopExtension.callInPass(() -> quests.of(player, Q00655_AGrandPlanForTamingWildBeasts.class)
                        .isStarted()))
                .isEqualTo(started == 1);
    }

    @Test
    void tenBeasts_shouldEarnTheLicense() {
        play.startQuest(player, NAME, 1);

        for (int beast = 1; beast <= 9; beast++) {
            tame(player);
        }
        play.talk(player, MESSENGER);
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        tame(player);
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
        tame(player);
        play.talk(player, MESSENGER);

        assertThat(bag.content()).isEqualTo(Map.of(LICENSE, 1L));
        assertThat(play.pagesOf(player)).containsExactly("35627-02.htm", "35627-03.htm");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "of the clan and near, true, 0, 1",
        "of the clan and far away, true, 100000, 0",
        "a stranger, false, 0, 0"
    })
    void beastOfSomebodyElse_shouldCount_whenTheTamerIs(String who, boolean ofTheClan, int distance, int crystals) {
        play.startQuest(player, NAME, 1);
        final Player tamer = play.player();
        if (ofTheClan) {
            final Clan clan = mock(Clan.class);
            when(clan.getOnlineMembers(0)).thenReturn(List.of(tamer, player));
            when(tamer.getClan()).thenReturn(clan);
        }
        when(tamer.getX()).thenReturn(distance);

        tame(tamer);

        assertThat(bag.count(player, CRYSTAL)).isEqualTo(crystals);
    }
}
