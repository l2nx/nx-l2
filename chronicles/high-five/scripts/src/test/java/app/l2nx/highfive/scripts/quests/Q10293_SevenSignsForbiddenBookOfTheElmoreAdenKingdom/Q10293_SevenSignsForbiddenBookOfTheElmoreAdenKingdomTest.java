/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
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
class Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdomTest {
    private static final String NAME = "Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom";
    private static final int ELCADIA = 32784;
    private static final int ELCADIA_IN_THE_LIBRARY = 32785;
    private static final int SOLINAS_BOOK = 32809;
    private static final int SOPHIA = 32861;
    private static final int SOPHIA_UNDERGROUND = 32863;
    private static final int SOLINAS_BIOGRAPHY = 17213;
    private static final int GO_TO_THE_LIBRARY = 1;
    private static final int SEARCH_UNDERGROUND = 6;
    private static final int BRING_THE_BOOK = 7;
    private static final int RETURN_TO_THE_TENT = 8;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q10293_SevenSignsForbiddenBookOfTheElmoreAdenKingdom(quests, bag));
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        player = play.player();
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 0));
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void search_shouldLeadBackAndForth_toTheUndergroundLibrary() {
        play.startQuest(player, NAME, GO_TO_THE_LIBRARY);

        play.click(player, SOPHIA, "32861-04.html");
        play.talk(player, ELCADIA_IN_THE_LIBRARY);
        play.click(player, SOPHIA, "32861-08.html");
        play.click(player, ELCADIA_IN_THE_LIBRARY, "32785-07.html");
        play.click(player, SOPHIA, "32861-11.html");
        play.talk(player, SOPHIA);

        assertThat(play.stepOf(player, NAME)).isEqualTo(SEARCH_UNDERGROUND);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32861-04.html",
                        "32785-04.html",
                        "32861-08.html",
                        "32785-07.html",
                        "32861-11.html",
                        "32861-12.html");
    }

    @Test
    void solinasBook_shouldGiveTheBiographyOnce() {
        play.startQuest(player, NAME, SEARCH_UNDERGROUND);

        play.click(player, SOLINAS_BOOK, "32809-02.html");
        play.click(player, SOLINAS_BOOK, "32809-02.html");

        assertThat(bag.content()).isEqualTo(Map.of(SOLINAS_BIOGRAPHY, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(BRING_THE_BOOK);
        play.talk(player, ELCADIA_IN_THE_LIBRARY);
        assertThat(play.stepOf(player, NAME)).isEqualTo(RETURN_TO_THE_TENT);
        assertThat(play.pagesOf(player)).containsExactly("32809-02.html", "32785-11.html");
    }

    @ParameterizedTest
    @CsvSource({"1, 32863-01.html", "7, 32863-01.html", "8, 32863-04.html"})
    void sophiaUnderground_shouldKnow_whoStillSearches(int step, String page) {
        play.startQuest(player, NAME, step);

        play.firstTalk(player, play.npc(SOPHIA_UNDERGROUND));

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void sophiaUnderground_shouldLetOut_whoIsNotAtTheQuest() {
        play.firstTalk(player, play.npc(SOPHIA_UNDERGROUND));
        play.click(player, SOPHIA_UNDERGROUND, "32863-03.html");

        assertThat(play.pagesOf(player)).containsExactly("32863-04.html", "32863-03.html");
    }

    @Test
    void elcadia_shouldRewardOnce_andNoSubclass() {
        play.startQuest(player, NAME, RETURN_TO_THE_TENT);

        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 1));
        play.click(player, ELCADIA, "REWARD");
        verify(quests, never()).rewardExperience(any(), anyLong(), anyInt());
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 0));
        play.click(player, ELCADIA, "REWARD");
        play.click(player, ELCADIA, "REWARD");
        play.talk(player, ELCADIA);

        assertThat(play.pagesOf(player)).containsExactly("32784-10.html", "32784-09.html", "32784-02.html");
        verify(quests).rewardExperience(player, 15_000_000, 1_500_000);
    }
}
