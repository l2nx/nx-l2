/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10270_BirthOfTheSeed;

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
import java.util.Map;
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
class Q10270_BirthOfTheSeedTest {
    private static final String NAME = "Q10270_BirthOfTheSeed";
    private static final String LIGHT_FRAGMENT = "Q10272_LightFragment";
    private static final int ARTIUS = 32559;
    private static final int GINBY = 32566;
    private static final int LELRIKIA = 32567;
    private static final int YEHAN_KLODEKUS = 25665;
    private static final int YEHAN_KLANIKUS = 25666;
    private static final int COHEMENES = 25634;
    private static final int YEHAN_KLODEKUS_BADGE = 13868;
    private static final int ADENA = 57;
    private static final String PAY = "32566-04.html";
    private static final String PAID = "32566-05.html";

    private final Bag bag = new Bag();
    private final Movements movements = mock(Movements.class);
    private final Quests quests = spy(new Quests());
    private final ScriptPlay play = new ScriptPlay(new Q10270_BirthOfTheSeed(quests, bag, movements));
    private final Player player = play.player();

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void ginby_shouldTakeTheMoneyOnce() {
        play.startQuest(player, NAME, 4);

        play.click(player, GINBY, PAY);
        bag.with(ADENA, 20_000);
        play.click(player, GINBY, PAY);
        play.click(player, GINBY, PAY);
        play.talk(player, GINBY);

        assertThat(play.pagesOf(player)).containsExactly(PAY, PAID, "32566-06.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 10_000L));
    }

    @Test
    void lelrikia_shouldNotAnswer_whoHasNotPaidGinby() {
        play.startQuest(player, NAME, 4);

        play.talk(player, LELRIKIA);
        play.click(player, LELRIKIA, "32567-04.html");

        assertThat(play.pagesOf(player)).hasSize(1).doesNotContain("32567-01.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(4);
    }

    @Test
    void whoHasPaidGinby_shouldComeToTheReward() {
        when(player.getLevel()).thenReturn(75);
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        bag.with(ADENA, 10_000);
        play.startQuest(player, NAME, 4);

        play.click(player, GINBY, PAY);
        play.talk(player, LELRIKIA);
        play.talk(player, GINBY);
        play.click(player, LELRIKIA, "32567-04.html");
        play.click(player, LELRIKIA, "32567-05.html");
        play.talk(player, ARTIUS);
        play.talk(player, ARTIUS);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        PAID,
                        "32567-01.html",
                        "32566-08.html",
                        "32567-04.html",
                        "32567-05.html",
                        "32559-11.html",
                        "32559-03.html");
        verify(movements).teleport(player, new Location(-185057, 242821, 1576), 0);
        verify(quests).rewardExperience(player, 625_343, 48_222);
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 133_590L));
    }

    @Test
    void artius_shouldAskForTheRest_onlyOfWhoHasBroughtSome() {
        play.startQuest(player, NAME, 2);

        play.talk(player, ARTIUS);
        play.kill(player, YEHAN_KLODEKUS);
        play.kill(player, YEHAN_KLODEKUS);
        play.talk(player, ARTIUS);

        assertThat(play.pagesOf(player)).containsExactly("32559-06.html", "32559-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(YEHAN_KLODEKUS_BADGE, 1L));
    }

    @Test
    void artius_shouldTakeAllThreeProofs() {
        play.startQuest(player, NAME, 2);
        play.kill(player, YEHAN_KLODEKUS);
        play.kill(player, YEHAN_KLANIKUS);
        play.kill(player, COHEMENES);
        assertThat(bag.content()).isEqualTo(Map.of(YEHAN_KLODEKUS_BADGE, 1L, 13869, 1L, 13870, 1L));

        play.talk(player, ARTIUS);

        assertThat(play.pagesOf(player)).containsExactly("32559-04.html");
        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(3);
    }

    @Test
    void artius_shouldKnow_whoHasFinishedTheFragment() {
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(10272, LIGHT_FRAGMENT)));
        play.finishQuest(player, LIGHT_FRAGMENT);
        play.startQuest(player, NAME, 3);

        play.talk(player, ARTIUS);

        assertThat(play.pagesOf(player)).containsExactly("32559-09.html");
    }

    @ParameterizedTest(name = "step {0} of the fragment: {1}")
    @CsvSource({"3, 32559-07.html", "4, 32559-09.html", "8, 32559-09.html"})
    void artius_shouldKnow_whoHasMetLelrikiaBefore(int step, String page) {
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(10272, LIGHT_FRAGMENT)));
        play.startQuest(player, LIGHT_FRAGMENT, step);
        play.startQuest(player, NAME, 3);

        play.talk(player, ARTIUS);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }
}
