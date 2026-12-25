/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00130_PathToHellbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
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
class Q00130_PathToHellboundTest {
    private static final String NAME = "Q00130_PathToHellbound";
    private static final int CASIAN = 30612;
    private static final int GALATE = 32292;
    private static final int CRYSTAL = 12823;

    private final Bag bag = new Bag();
    private final Hellbound hellbound = mock(Hellbound.class);
    private final ScriptPlay play = new ScriptPlay(new Q00130_PathToHellbound(new Quests(), bag, hellbound));
    private final Player player = play.player();

    @BeforeEach
    void setUp() {
        when(player.getLevel()).thenReturn(78);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}, the island is locked: {1}")
    @CsvSource({"78, true, 30612-03.html", "77, false, 30612-02.html", "78, false, 30612-01.htm"})
    void casian_shouldSpeakOfTheWay_onceTheIslandIsOpen(int level, boolean locked, String page) {
        when(player.getLevel()).thenReturn(level);
        when(hellbound.isLocked()).thenReturn(locked);

        play.talk(player, CASIAN);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    /** Each link twice: the second time gives nothing. */
    @Test
    void crystal_shouldOpenTheWay() {
        play.click(player, CASIAN, "30612-05.html");
        play.click(player, GALATE, "32292-02.html");
        play.click(player, GALATE, "32292-03.html");
        play.click(player, GALATE, "32292-03.html");
        play.click(player, CASIAN, "30612-08.html");
        play.click(player, CASIAN, "30612-08.html");
        assertThat(bag.count(player, CRYSTAL)).isEqualTo(1);
        play.click(player, GALATE, "32292-06.html");
        play.click(player, GALATE, "32292-07.html");
        play.talk(player, CASIAN);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30612-05.html",
                        "32292-02.html",
                        "32292-03.html",
                        "noquest.htm",
                        "30612-08.html",
                        "noquest.htm",
                        "32292-06.html",
                        "32292-07.html",
                        "alreadycompleted.htm");
    }

    @Test
    void lostCrystal_shouldComeBackFromCasian() {
        play.startQuest(player, NAME, 3);

        play.click(player, GALATE, "32292-07.html");
        play.talk(player, CASIAN);
        play.talk(player, CASIAN);
        assertThat(bag.count(player, CRYSTAL)).isEqualTo(1);
        play.click(player, GALATE, "32292-07.html");

        assertThat(play.pagesOf(player))
                .containsExactly("noquest.htm", "30612-09.html", "30612-09.html", "32292-07.html");
    }
}
