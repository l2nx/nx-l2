/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10286_ReunionWithSirra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** How Sirra comes and how the talk in the hideout ends is in {@code JiniaHideoutTest}. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q10286_ReunionWithSirraTest {
    private static final String NAME = "Q10286_ReunionWithSirra";
    private static final String MEETING = "Q10285_MeetingSirra";
    private static final int RAFFORTY = 32020;
    private static final int JINIA = 32760;
    private static final int SIRRA = 32762;
    private static final int JINIA_AFTER_THE_FIGHT = 32781;
    private static final int CORE = 15470;

    private final Bag bag = new Bag();
    private final Movements movements = mock(Movements.class);
    private final Quests quests = spy(new Quests());
    private final ScriptPlay play =
            new ScriptPlay(new Q10286_ReunionWithSirra(quests, bag, movements, mock(Spawns.class)));
    private final Player player = play.player();

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}, Sirra is met: {1}")
    @CsvSource({"81, true, 32020-04.htm", "82, false, 32020-04.htm", "82, true, 32020-01.htm"})
    void rafforty_shouldSendOnlyWhoHasMetSirra(int level, boolean met, String page) {
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(10285, MEETING)));
        when(player.getLevel()).thenReturn(level);
        if (met) {
            play.finishQuest(player, MEETING);
        }

        play.talk(player, RAFFORTY);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "with {0} already")
    @CsvSource({"0, 5", "2, 2"})
    void sirra_shouldGiveFiveCoresOnce_toWhoHasNone(int held, long count) {
        play.startQuest(player, NAME, 3);
        if (held > 0) {
            bag.with(CORE, held);
        }

        play.click(player, SIRRA, "32762-04.html");
        play.click(player, SIRRA, "32762-04.html");
        play.talk(player, SIRRA);

        assertThat(play.pagesOf(player)).containsExactly("32762-04.html", "32762-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(CORE, count));
        assertThat(play.stepOf(player, NAME)).isEqualTo(4);
    }

    @Test
    void whoClosedTheWindow_shouldStillGetOutOfTheHideout() {
        play.startQuest(player, NAME, 5);

        play.talk(player, JINIA);
        play.click(player, JINIA, "32760-08.html");

        assertThat(play.pagesOf(player)).containsExactly("32760-07.html", "32760-08.html");
        verify(movements).teleport(player, new Location(113793, -109342, -845, 0), 0);
    }

    @Test
    void jinia_shouldRewardOnce_onlyAfterTheVictory() {
        play.startQuest(player, NAME, 6);
        play.talk(player, JINIA_AFTER_THE_FIGHT);
        play.startQuest(player, NAME, 7);

        play.talk(player, JINIA_AFTER_THE_FIGHT);
        play.talk(player, JINIA_AFTER_THE_FIGHT);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "32781-01.html", "noquest.htm");
        verify(quests).rewardExperience(player, 2_152_200, 181_070);
    }
}
