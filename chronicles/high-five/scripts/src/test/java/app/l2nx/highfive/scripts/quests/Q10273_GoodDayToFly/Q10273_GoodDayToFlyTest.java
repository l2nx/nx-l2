/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10273_GoodDayToFly;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.mechanics.skill.holders.SkillHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.casting.Casting;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q10273_GoodDayToFlyTest {
    private static final String NAME = "Q10273_GoodDayToFly";
    private static final int LEKON = 32557;
    private static final int MARK = 13856;
    private static final int CERTIFICATE = 13857;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Casting casting = mock(Casting.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q10273_GoodDayToFly(quests, bag, casting));
        player = play.player();
        when(player.getLevel()).thenReturn(75);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest
    @CsvSource({"74, 32557-00.html", "75, 32557-01.htm"})
    void lekon_shouldAskForLevel75(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, LEKON);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"32557-09.html, 5982, 13553", "32557-10.html, 5983, 13554"})
    void aurabird_shouldBeWornAndLearned(String choice, int skill, int spellbook) {
        play.click(player, LEKON, "32557-06.htm");
        play.click(player, LEKON, choice);
        play.talk(player, LEKON);
        play.click(player, LEKON, "32557-13.html");
        verify(casting, times(2))
                .strike(eq(player), eq(player), argThat((SkillHolder held) -> held.getSkillId() == skill));

        bag.with(MARK, 3);
        play.kill(player, 22614);
        play.talk(player, LEKON);
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        play.kill(player, 22615);
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
        assertThat(bag.chanceOf(MARK)).isEqualTo(1.0);
        play.talk(player, LEKON);
        play.talk(player, LEKON);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32557-06.htm",
                        choice,
                        "32557-11.html",
                        "32557-13.html",
                        "32557-11.html",
                        "32557-14.html",
                        "32557-0a.html");
        // The end of the quest takes the marks from the real inventory, the bag keeps them.
        assertThat(bag.content()).isEqualTo(Map.of(MARK, 5L, spellbook, 1L, CERTIFICATE, 1L));
        verify(quests, times(1)).rewardExperience(player, 25_160, 2_525);
    }

    /** Without the choice the old quest paid no spellbook. */
    @Test
    void lekon_shouldAskForTheChoice_beforeHePays() {
        play.startQuest(player, NAME, 2);
        bag.with(MARK, 5);

        play.talk(player, LEKON);
        play.click(player, LEKON, "32557-13.html");
        verifyNoInteractions(casting);
        assertThat(bag.content()).isEqualTo(Map.of(MARK, 5L));
        play.click(player, LEKON, "32557-10.html");
        play.talk(player, LEKON);

        assertThat(play.pagesOf(player))
                .containsExactly("32557-07.html", "noquest.htm", "32557-10.html", "32557-14.html");
        assertThat(bag.content()).isEqualTo(Map.of(MARK, 5L, 13554, 1L, CERTIFICATE, 1L));
    }
}
