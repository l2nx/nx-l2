/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00133_ThatsBloodyHot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00131_BirdInACage.Q00131_BirdInACage;
import app.l2nx.highfive.world.movement.Movements;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
class Q00133_ThatsBloodyHotTest {
    private static final String NAME = "Q00133_ThatsBloodyHot";
    private static final int KANIS = 32264;
    private static final int GALATE = 32292;
    private static final int SAMPLE = 9785;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Hellbound hellbound = mock(Hellbound.class);
    private final ScriptPlay play = new ScriptPlay(new Q00133_ThatsBloodyHot(quests, bag, hellbound));
    private final Player player = play.player();

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(player.getLevel()).thenReturn(78);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}, the bird is free: {1}")
    @CsvSource({"78, false, 32264-03.html", "77, true, 32264-02.html", "78, true, 32264-01.htm"})
    void kanis_shouldAskWhoHasFreedTheBird(int level, boolean free, String page) {
        when(player.getLevel()).thenReturn(level);
        WorldLoopExtension.runInPass(
                () -> ScriptPlay.register(new Q00131_BirdInACage(new Quests(), bag, mock(Movements.class))));
        if (free) {
            play.finishQuest(player, "Q00131_BirdInACage");
        }

        play.talk(player, KANIS);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the island is locked: {0}")
    @CsvSource({"true, 325881, 32292-07.html", "false, 331457, 32292-06.html"})
    void sample_shouldOpenTheWay_andTheFirstOneTheIsland(boolean locked, long exp, String page) {
        when(hellbound.isLocked()).thenReturn(locked);
        play.startQuest(player, NAME, 1);

        play.talk(player, KANIS);
        play.click(player, KANIS, "32264-08.html");
        play.talk(player, KANIS);
        play.click(player, KANIS, "32264-12.html");
        play.click(player, KANIS, "32264-12.html");
        assertThat(bag.content()).isEqualTo(Map.of(SAMPLE, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
        play.click(player, GALATE, "32292-06.html");
        play.talk(player, GALATE);
        play.click(player, GALATE, "32292-05.html");
        play.click(player, GALATE, "32292-05.html");
        play.talk(player, GALATE);
        play.click(player, GALATE, "32292-06.html");
        play.click(player, GALATE, "32292-06.html");

        assertThat(play.pagesOf(player))
                .startsWith(
                        "32264-05.html",
                        "32264-08.html",
                        "32264-09.html",
                        "32264-12.html",
                        "noquest.htm",
                        "noquest.htm",
                        "32292-02.html",
                        "32292-05.html",
                        "noquest.htm",
                        "32292-04.html",
                        page);
        assertThat(bag.content()).isEqualTo(Map.of(Inventory.ADENA_ID, 254_247L));
        verify(quests).rewardExperience(player, exp, 32_524);
        if (locked) {
            verify(hellbound).setLevel(1);
        } else {
            verify(hellbound, never()).setLevel(anyInt());
        }
    }

    /** The old quest had two more steps than the journal. */
    @ParameterizedTest(name = "at the step {0}")
    @ValueSource(ints = {2, 3, 4})
    void lostSample_shouldComeBackFromKanis_onceAtATime(int step) {
        play.startQuest(player, NAME, step);

        play.click(player, GALATE, "32292-05.html");
        play.talk(player, KANIS);
        play.talk(player, KANIS);
        assertThat(bag.count(player, SAMPLE)).isEqualTo(1);
        play.click(player, GALATE, "32292-03.html");
        play.click(player, GALATE, "32292-05.html");
        play.talk(player, KANIS);

        assertThat(bag.count(player, SAMPLE)).as("it was handed over").isZero();
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "noquest.htm",
                        "32264-13.html",
                        "32264-13.html",
                        "32292-03.html",
                        "32292-05.html",
                        "32264-13.html");
    }
}
