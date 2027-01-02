/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00463_IMustBeaGenius;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.longThat;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import org.junit.jupiter.api.AfterEach;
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
class Q00463_IMustBeaGeniusTest {
    private static final String NAME = "Q00463_IMustBeaGenius";
    private static final int GUTENHAGEN = 32069;
    private static final int CORPSE_LOG = 15510;
    private static final int COLLECTION = 15511;
    private static final int GIVES_THREE = 22811;
    private static final int TAKES_ONE = 22807;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final ScriptPlay play = new ScriptPlay(new Q00463_IMustBeaGenius(quests, bag, mock(Speech.class)));

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "with the choice {0} the golem {1} turns 50 logs into {2}")
    @CsvSource({
        "1, 22801, 55",
        "1, 22802, 55",
        "1, 22803, 55",
        "0, 22804, 48",
        "0, 22805, 48",
        "0, 22806, 48",
        "0, 22807, 49",
        "0, 22809, 52",
        "0, 22810, 47",
        "0, 22811, 53",
        "0, 22812, 51"
    })
    void golem_shouldSendItsNumber(int choice, int golem, int logs) {
        final Player player = searching(600, choice);
        bag.with(CORPSE_LOG, 50);

        play.kill(player, golem);

        assertThat(bag.count(player, CORPSE_LOG)).isEqualTo(logs);
    }

    @ParameterizedTest(name = "with the choice {0} the golem {1} sends what it has drawn")
    @CsvSource({"0, 22801", "0, 22802", "0, 22803", "1, 22804", "1, 22805", "1, 22806", "2, 22809", "3, 22810"})
    void chosenGolem_shouldSendADrawnNumber(int choice, int golem) {
        final Player player = searching(600, choice);
        final long[] least = {Long.MAX_VALUE};
        final long[] most = {0};

        for (int kill = 0; kill < 200; kill++) {
            play.kill(player, golem);
            final long sent = bag.count(player, CORPSE_LOG);
            least[0] = Math.min(least[0], sent);
            most[0] = Math.max(most[0], sent);
            bag.takeAll(player, CORPSE_LOG);
        }

        assertThat(least[0]).isBetween(1L, 30L);
        assertThat(most[0]).isBetween(70L, 100L);
    }

    @Test
    void search_shouldEnd_onlyWithExactlyTheNumberOfTheDay() {
        final Player player = searching(600, 0);
        bag.with(CORPSE_LOG, 599);

        play.kill(player, GIVES_THREE);
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        play.kill(player, TAKES_ONE);
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        play.kill(player, TAKES_ONE);

        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
        assertThat(bag.count(player, CORPSE_LOG)).isZero();
        assertThat(bag.count(player, COLLECTION)).isEqualTo(1);
    }

    @Test
    void golem_shouldNotTakeTheLastLog() {
        final Player player = searching(600, 0);
        bag.with(CORPSE_LOG, 1);

        play.kill(player, TAKES_ONE);

        assertThat(bag.count(player, CORPSE_LOG)).isEqualTo(1);
    }

    @Test
    void gutenhagen_shouldPayOnce_afterHandingOverTheDevice() {
        final Player player = player(70);
        play.startQuest(player, NAME, 2);
        bag.with(COLLECTION, 1);
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());

        play.talk(player, GUTENHAGEN);
        play.talk(player, GUTENHAGEN);
        play.click(player, GUTENHAGEN, "reward");
        play.click(player, GUTENHAGEN, "reward");
        play.talk(player, GUTENHAGEN);

        assertThat(bag.count(player, COLLECTION)).isZero();
        assertThat(play.pagesOf(player))
                .startsWith("32069-06.html", "32069-06a.html")
                .endsWith("32069-07.htm")
                .hasSize(4);
        verify(quests, times(1)).rewardExperience(any(), longThat(exp -> exp >= 198_725), anyInt());
    }

    @Test
    void gutenhagen_shouldDrawANumberFromTheRange_andTellItAgain() {
        play.write("32069-03.htm", "%num%");
        play.write("32069-05.htm", "%num%");
        final Player player = player(70);

        play.talk(player, GUTENHAGEN);
        play.click(player, GUTENHAGEN, "32069-02.htm");
        play.click(player, GUTENHAGEN, "32069-03.htm");
        play.click(player, GUTENHAGEN, "32069-05.htm");

        final String number = play.pagesOf(player).get(2);
        assertThat(Integer.parseInt(number)).isBetween(550, 600);
        assertThat(play.pagesOf(player).get(3)).isEqualTo(number);
    }

    /** As a player who has the step and no number. */
    @Test
    void search_shouldGetANumber_whenNoneIsKept() {
        play.write("32069-05.htm", "%num%");
        final Player player = player(70);
        play.startQuest(player, NAME, 1);

        play.kill(player, 22812);
        play.click(player, GUTENHAGEN, "32069-05.htm");

        assertThat(Integer.parseInt(play.pagesOf(player).getFirst())).isBetween(550, 600);
    }

    private Player searching(int number, int choice) {
        final Player player = player(70);
        play.startQuest(player, NAME, 1);
        WorldLoopExtension.runInPass(() -> {
            quests.byName(player, NAME).set(QuestCounter.named("number"), number);
            quests.byName(player, NAME).set(QuestCounter.named("chance"), choice);
        });
        return player;
    }

    private Player player(int level) {
        final Player player = play.player();
        when(player.getLevel()).thenReturn(level);
        return player;
    }
}
