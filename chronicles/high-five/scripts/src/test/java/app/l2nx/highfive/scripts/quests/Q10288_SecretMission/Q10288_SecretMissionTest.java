/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10288_SecretMission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.movement.Movements;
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
class Q10288_SecretMissionTest {
    private static final String NAME = "Q10288_SecretMission";
    private static final int DOMINIC = 31350;
    private static final int AQUILANI = 32780;
    private static final int GREYMORE = 32757;
    private static final int LETTER = 15529;
    private static final int ADENA = 57;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Movements movements = mock(Movements.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q10288_SecretMission(quests, bag, movements));
        player = play.player();
        when(player.getLevel()).thenReturn(82);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest
    @CsvSource({"81, 31350-02b.html, 31350-02b.html", "82, 31350-03.html, 31350-05.htm"})
    void dominic_shouldAskForLevel82(int level, String page, String answer) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, DOMINIC);
        play.click(player, DOMINIC, "31350-03.html");
        play.click(player, DOMINIC, "31350-05.htm");

        assertThat(play.pagesOf(player)).containsExactly("31350-01.htm", page, answer);
    }

    @Test
    void letter_shouldGoOverAquilaniToGreymore_andBePaidOnce() {
        play.click(player, DOMINIC, "31350-05.htm");
        play.talk(player, GREYMORE);
        play.talk(player, AQUILANI);
        play.click(player, AQUILANI, "32780-02.html");
        play.click(player, AQUILANI, "32780-03.html");
        play.click(player, AQUILANI, "32780-03.html");
        play.talk(player, AQUILANI);
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
        play.talk(player, GREYMORE);
        play.click(player, GREYMORE, "32757-02.html");
        play.click(player, GREYMORE, "32757-03.html");
        play.click(player, GREYMORE, "32757-03.html");
        play.talk(player, DOMINIC);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31350-05.htm",
                        "noquest.htm",
                        "32780-01.html",
                        "32780-02.html",
                        "32780-03.html",
                        "32780-04.html",
                        "32757-01.html",
                        "32757-02.html",
                        "32757-03.html",
                        "31350-07.html");
        assertThat(bag.content()).containsEntry(ADENA, 106_583L);
        verify(quests, times(1)).rewardExperience(player, 417_788, 46_320);
    }

    @ParameterizedTest(name = "the link {1} of the NPC {0} at step {2}")
    @CsvSource({"32780, 32780-03.html, 1", "32757, 32757-03.html, 2"})
    void letter_shouldBeShown(int npc, String link, int step) {
        play.startQuest(player, NAME, step);

        play.talk(player, npc);
        play.click(player, npc, link);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "noquest.htm");
        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void aquilani_shouldTeleport_onlyWhoHasDoneTheMission() {
        play.startQuest(player, NAME, 2);
        play.firstTalk(player, play.npc(AQUILANI));
        play.click(player, AQUILANI, "teleport");
        verify(movements, never()).teleport(any(), any());

        play.finishQuest(player, NAME);
        play.firstTalk(player, play.npc(AQUILANI));
        play.click(player, AQUILANI, "32780-06.html");
        play.click(player, AQUILANI, "teleport");

        assertThat(play.pagesOf(player)).containsExactly("32780.html", "noquest.htm", "32780-05.html", "32780-06.html");
        verify(movements).teleport(player, new Location(118833, -80589, -2688));
    }
}
