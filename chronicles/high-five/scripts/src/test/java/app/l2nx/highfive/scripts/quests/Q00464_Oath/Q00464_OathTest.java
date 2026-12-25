/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00464_Oath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.loot.Drops;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
class Q00464_OathTest {
    private static final String NAME = "Q00464_Oath";
    private static final int SOPHIA = 32596;
    private static final int SERESIN = 30657;
    private static final int HOLLY = 30839;
    private static final int STRONGBOX = 15537;
    private static final int BOOK = 15538;
    private static final int BOOK_WITH_AN_OWNER = 15539;
    private static final int ADENA = 57;

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Drops drops = mock(Drops.class);
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        play = new ScriptPlay(new Q00464_Oath(quests, bag, drops));
        player = play.player();
        when(player.getLevel()).thenReturn(82);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "the monk {0} leaves it with {1} of 1000")
    @CsvSource({
        "22789, 5",
        "22790, 5",
        "22791, 4",
        "22792, 4",
        "22793, 5",
        "22794, 6",
        "22795, 8",
        "22796, 9",
        "22797, 7",
        "22798, 9",
        "22799, 9",
        "22800, 10"
    })
    void monk_shouldLeaveAStrongbox_withItsChance(int monk, int permille) {
        when(random.nextInt(1000)).thenReturn(permille, permille - 1);

        play.kill(player, monk);
        verify(drops, never()).drop(any(), any(), anyInt(), anyLong());
        play.kill(player, monk);

        verify(drops).drop(any(), eq(player), eq(STRONGBOX), eq(1L));
    }

    @Test
    void strongbox_shouldStayClosed_belowLevel82() {
        when(player.getLevel()).thenReturn(81);
        bag.with(STRONGBOX, 1);

        play.open(player, STRONGBOX);

        assertThat(play.pagesOf(player)).containsExactly("strongbox-00.htm");
        assertThat(bag.content()).isEqualTo(Map.of(STRONGBOX, 1L));
        assertThat(play.stepOf(player, NAME)).isZero();
    }

    @Test
    void book_shouldFindItsWayFromTheStrongboxToItsOwner() {
        bag.with(STRONGBOX, 2);

        play.open(player, STRONGBOX);
        play.open(player, STRONGBOX);
        assertThat(bag.content()).isEqualTo(Map.of(STRONGBOX, 1L, BOOK, 1L));
        play.talk(player, SOPHIA);
        play.click(player, SOPHIA, "32596-02.html");
        play.click(player, SOPHIA, "32596-03.html");
        play.click(player, SOPHIA, "32596-04.html");
        play.click(player, SOPHIA, "32596-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(STRONGBOX, 1L, BOOK_WITH_AN_OWNER, 1L));
        play.talk(player, SOPHIA);
        play.talk(player, HOLLY);
        play.click(player, HOLLY, "end_quest");
        play.talk(player, SERESIN);
        play.click(player, SERESIN, "end_quest");
        play.click(player, SERESIN, "end_quest");
        play.open(player, STRONGBOX);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "strongbox-01.htm",
                        "strongbox-02.html",
                        "32596-01.html",
                        "32596-02.html",
                        "32596-03.html",
                        "32596-04.html",
                        "32596-05.html",
                        "noquest.htm",
                        "30657-01.html",
                        "30657-02.html",
                        "strongbox-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(STRONGBOX, 1L, ADENA, 42_910L));
        verify(quests, times(1)).rewardExperience(any(), anyLong(), anyInt());
    }

    @ParameterizedTest(name = "the draw {0} names the owner {1}")
    @CsvSource({
        "0, 30657, '', 15449, 17696, 42910",
        "1, 30839, a, 189377, 21692, 52599",
        "2, 30899, b, 249180, 28542, 69210",
        "3, 31350, c, 249180, 28542, 69210",
        "4, 30539, d, 19408, 47062, 169442",
        "5, 30297, e, 24146, 58551, 210806",
        "6, 31960, f, 15449, 17696, 42910",
        "7, 31588, g, 15449, 17696, 42910"
    })
    void owner_shouldPayForTheBook(int draw, int owner, String letter, long experience, int skillPoints, long adena) {
        play.startQuest(player, NAME, 1);
        bag.with(BOOK, 1);
        when(random.nextInt(8)).thenReturn(draw);

        play.click(player, SOPHIA, "32596-04.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(draw + 2);
        play.talk(player, SOPHIA);
        play.talk(player, owner);
        play.click(player, owner, "end_quest");

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32596-04" + letter + ".html",
                        "32596-05" + letter + ".html",
                        owner + "-01.html",
                        owner + "-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, adena));
        verify(quests).rewardExperience(player, experience, skillPoints);
    }

    @Test
    void owner_shouldPayNothing_withoutTheBook_whichSophiaGivesAgain() {
        play.startQuest(player, NAME, 2);

        play.click(player, SERESIN, "end_quest");
        assertThat(bag.content()).isEmpty();
        play.talk(player, SOPHIA);
        play.talk(player, SOPHIA);

        assertThat(bag.content()).isEqualTo(Map.of(BOOK_WITH_AN_OWNER, 1L));
        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "32596-05.html", "32596-05.html");
    }

    @Test
    void lostBook_shouldBeGivenAgain() {
        play.startQuest(player, NAME, 1);

        play.click(player, SOPHIA, "32596-04.html");
        assertThat(bag.content()).isEmpty();
        play.talk(player, SOPHIA);

        assertThat(bag.content()).isEqualTo(Map.of(BOOK, 1L));
        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "32596-01.html");
    }

    @Test
    void end_shouldTakeEveryItemOfTheQuest() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken).containsExactlyInAnyOrder(BOOK, BOOK_WITH_AN_OWNER);
    }
}
