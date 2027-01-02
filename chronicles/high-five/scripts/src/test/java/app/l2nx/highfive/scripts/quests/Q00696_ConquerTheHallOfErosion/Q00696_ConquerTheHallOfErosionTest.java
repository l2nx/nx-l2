/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00696_ConquerTheHallOfErosion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestCounter;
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
class Q00696_ConquerTheHallOfErosionTest {
    private static final String NAME = "Q00696_ConquerTheHallOfErosion";
    private static final int TEPIOS = 32603;
    private static final int MARK_1 = 13691;
    private static final int MARK_2 = 13692;

    private final Bag bag = new Bag();
    private final Quests quests = new Quests();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q00696_ConquerTheHallOfErosion(quests, bag));
        player = play.player();
        when(player.getLevel()).thenReturn(75);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0} with the mark {1}")
    @CsvSource({"74, 13691, 32603-00.html", "75, 0, 32603-05.html", "75, 13691, 32603-01.htm", "75, 13692, 32603-01.htm"
    })
    void tepios_shouldOfferTheAttack_fromLevel75_forAMark(int level, int mark, String page) {
        when(player.getLevel()).thenReturn(level);
        if (mark != 0) {
            bag.with(mark, 1);
        }

        play.talk(player, TEPIOS);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void tepios_shouldPayNothing_beforeCohemenesIsDead() {
        bag.with(MARK_1, 1);

        play.click(player, TEPIOS, "32603-02.html");
        play.talk(player, TEPIOS);

        assertThat(play.pagesOf(player)).containsExactly("32603-02.html", "32603-01a.html");
        assertThat(bag.content()).isEqualTo(Map.of(MARK_1, 1L));
    }

    @Test
    void victory_shouldTurnTheFirstMarkIntoTheSecond_once() {
        bag.with(MARK_1, 1);
        win();

        play.talk(player, TEPIOS);
        play.talk(player, TEPIOS);

        assertThat(bag.content()).isEqualTo(Map.of(MARK_2, 1L));
        assertThat(play.pagesOf(player)).containsExactly("32603-04.html", "32603-01.htm");
    }

    @Test
    void victory_shouldLeaveTheMarks_ofWhoHasTheSecond() {
        bag.with(MARK_1, 1).with(MARK_2, 1);
        win();

        play.talk(player, TEPIOS);

        assertThat(bag.content()).isEqualTo(Map.of(MARK_1, 1L, MARK_2, 1L));
        assertThat(play.pagesOf(player)).containsExactly("32603-04.html");
    }

    @Test
    void victory_shouldGiveTheSecondMark_alsoToWhoHasLostTheFirst() {
        win();

        play.talk(player, TEPIOS);

        assertThat(bag.content()).isEqualTo(Map.of(MARK_2, 1L));
    }

    /** As HallOfErosionAttack writes it. */
    private void win() {
        play.startQuest(player, NAME, 1);
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).set(QuestCounter.named("cohemenes"), 1));
    }
}
