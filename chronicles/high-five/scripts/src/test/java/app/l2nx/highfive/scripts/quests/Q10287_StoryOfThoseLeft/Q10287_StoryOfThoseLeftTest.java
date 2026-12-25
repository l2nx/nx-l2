/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10287_StoryOfThoseLeft;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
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
import org.junit.jupiter.params.provider.ValueSource;

/** How the talk in the hideout ends is in {@code JiniaHideoutTest}. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q10287_StoryOfThoseLeftTest {
    private static final String NAME = "Q10287_StoryOfThoseLeft";
    private static final String REUNION = "Q10286_ReunionWithSirra";
    private static final int RAFFORTY = 32020;
    private static final int JINIA = 32760;
    private static final int KEGOR = 32761;

    private final Bag bag = spy(new Bag());
    private final Movements movements = mock(Movements.class);
    private final ScriptPlay play = new ScriptPlay(new Q10287_StoryOfThoseLeft(new Quests(), bag, movements));
    private final Player player = play.player();

    @BeforeEach
    void setUp() {
        doAnswer(reward -> bag.with(reward.getArgument(1), reward.<Long>getArgument(2)))
                .when(bag)
                .reward(any(), anyInt(), anyLong());
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}, the reunion is over: {1}")
    @CsvSource({"81, true, 32020-03.htm", "82, false, 32020-03.htm", "82, true, 32020-01.htm"})
    void rafforty_shouldSendOnlyWhoHasDoneTheReunion(int level, boolean over, String page) {
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(10286, REUNION)));
        when(player.getLevel()).thenReturn(level);
        if (over) {
            play.finishQuest(player, REUNION);
        }

        play.talk(player, RAFFORTY);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void kegor_shouldWaitForJinia_andJiniaForKegor() {
        play.startQuest(player, NAME, 2);

        play.talk(player, KEGOR);
        play.click(player, KEGOR, "32761-03.html");
        play.talk(player, JINIA);
        play.click(player, JINIA, "32760-03.html");
        play.talk(player, JINIA);
        play.talk(player, KEGOR);
        play.click(player, KEGOR, "32761-03.html");
        play.talk(player, KEGOR);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32761-04.html",
                        "32760-01.html",
                        "32760-03.html",
                        "32760-04.html",
                        "32761-01.html",
                        "32761-03.html",
                        "32761-05.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(4);
    }

    @Test
    void whoClosedTheWindow_shouldStillGetOutOfTheHideout() {
        play.startQuest(player, NAME, 5);

        play.talk(player, JINIA);
        play.click(player, JINIA, "32760-06.html");

        assertThat(play.pagesOf(player)).containsExactly("32760-05.html", "32760-06.html");
        verify(movements).teleport(player, new Location(113793, -109342, -845, 0), 0);
    }

    @ParameterizedTest
    @ValueSource(ints = {10549, 10550, 10551, 10552, 10553, 14219})
    void rafforty_shouldGiveOneScroll_ofTheChoice(int scroll) {
        play.startQuest(player, NAME, 4);
        play.click(player, RAFFORTY, String.valueOf(scroll));
        assertThat(bag.content()).isEmpty();
        play.startQuest(player, NAME, 5);

        play.click(player, RAFFORTY, String.valueOf(scroll));
        play.click(player, RAFFORTY, "10549");
        play.talk(player, RAFFORTY);

        assertThat(play.pagesOf(player)).containsExactly("32020-09.html", "32020-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(scroll, 1L));
    }
}
