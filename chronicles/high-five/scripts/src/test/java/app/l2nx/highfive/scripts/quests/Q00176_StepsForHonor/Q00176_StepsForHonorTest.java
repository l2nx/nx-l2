/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00176_StepsForHonor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.script.QuestSound;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.territory.TerritoryWars;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00176_StepsForHonorTest {
    private static final String NAME = "Q00176_StepsForHonor";
    private static final int RAPIDUS = 36479;
    private static final int CLOAK = 14603;

    private final Bag bag = new Bag();
    private final TerritoryWarManager war = mock(TerritoryWarManager.class);
    private final ScriptPlay play = new ScriptPlay(new Q00176_StepsForHonor(new Quests(), bag, new TerritoryWars(war)));
    private final Player player = play.player();

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}: {1}")
    @CsvSource({"79, 36479-02.html", "80, 36479-03.html"})
    void rapidus_shouldOfferTheQuestFromLevel80On(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, RAPIDUS);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void yes_shouldBeginTheQuest() {
        when(player.getLevel()).thenReturn(80);

        play.click(player, RAPIDUS, "36479-04.html");

        assertThat(play.pagesOf(player)).containsExactly("36479-04.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
    }

    @ParameterizedTest(name = "step {0}: {1}, then step {2}")
    @CsvSource({
        "1, 36479-06.html, 1",
        "2, 36479-07.html, 3",
        "3, 36479-08.html, 3",
        "4, 36479-09.html, 5",
        "5, 36479-10.html, 5",
        "6, 36479-11.html, 7",
        "7, 36479-12.html, 7"
    })
    void rapidus_shouldSetTheNextTask_onlyWhenTheOneBeforeIsDone(int step, String page, int stepAfter) {
        play.startQuest(player, NAME, step);

        play.talk(player, RAPIDUS);

        assertThat(play.pagesOf(player)).containsExactly(page);
        assertThat(play.stepOf(player, NAME)).isEqualTo(stepAfter);
        verify(player, times(stepAfter == step ? 0 : 1)).tell(QuestSound.ITEMSOUND_QUEST_MIDDLE.getEvent());
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void rapidus_shouldGiveOneCloak_andOnlyThanksAfterwards() {
        play.startQuest(player, NAME, 8);

        play.talk(player, RAPIDUS);
        play.talk(player, RAPIDUS);

        assertThat(play.pagesOf(player)).containsExactly("36479-13.html", "36479-01.html");
        assertThat(bag.content()).isEqualTo(Map.of(CLOAK, 1L));
        verify(player).tell(QuestSound.ITEMSOUND_QUEST_FINISH.getEvent());
    }

    @ParameterizedTest(name = "step {0}")
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7, 8})
    void rapidus_shouldSendThePlayerBackToTheBattle_whileAWarIsOn(int step) {
        when(war.isTWInProgress()).thenReturn(true);
        play.startQuest(player, NAME, step);

        play.talk(player, RAPIDUS);

        assertThat(play.pagesOf(player)).containsExactly("36479-05.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
        assertThat(bag.content()).isEmpty();
    }
}
