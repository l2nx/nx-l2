/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10285_MeetingSirra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.movement.Movements;
import app.l2nx.highfive.world.spawn.Spawns;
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

/** How Sirra comes and how the talk in the hideout ends is in {@code JiniaHideoutTest}. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q10285_MeetingSirraTest {
    private static final String NAME = "Q10285_MeetingSirra";
    private static final String SWORD = "Q10284_AcquisitionOfDivineSword";
    private static final int RAFFORTY = 32020;
    private static final int STEWARD = 32029;
    private static final int JINIA = 32760;
    private static final int KEGOR = 32761;
    private static final int SIRRA = 32762;
    private static final int JINIA_AT_THE_CASTLE = 32781;
    private static final int ADENA = 57;

    private final Bag bag = new Bag();
    private final Movements movements = mock(Movements.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Quests quests = spy(new Quests());
    private final ScriptPlay play = new ScriptPlay(new Q10285_MeetingSirra(quests, bag, movements, spawns));
    private final Player player = play.player();

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(player.getLevel()).thenReturn(82);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}, the sword is found: {1}")
    @CsvSource({"81, true, 32020-04.htm", "82, false, 32020-04.htm", "82, true, 32020-01.htm"})
    void rafforty_shouldSendOnlyWhoHasFoundTheSword(int level, boolean found, String page) {
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(10284, SWORD)));
        when(player.getLevel()).thenReturn(level);
        if (found) {
            play.finishQuest(player, SWORD);
        }

        play.talk(player, RAFFORTY);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void sirra_shouldGo_afterHerStory() {
        play.startQuest(player, NAME, 2);
        play.click(player, JINIA, "32760-02.html");
        play.click(player, KEGOR, "32761-02.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(4);
        play.startQuest(player, NAME, 5);
        final Npc sirra = play.npc(SIRRA);

        play.talk(player, sirra);
        play.click(player, sirra, "32762-08.html");

        assertThat(play.stepOf(player, NAME)).isEqualTo(6);
        verify(spawns).despawn(sirra);
    }

    @Test
    void whoClosedTheWindow_shouldStillGetOutOfTheHideout() {
        play.startQuest(player, NAME, 7);

        play.talk(player, JINIA);
        play.click(player, JINIA, "32760-13.html");
        play.click(player, JINIA, "32760-14.html");

        assertThat(play.pagesOf(player)).containsExactly("32760-15.html", "32760-13.html", "32760-14.html");
        verify(movements).teleport(player, new Location(113793, -109342, -845, 0), 0);
    }

    @Test
    void steward_shouldLeadToTheGarden() {
        play.startQuest(player, NAME, 7);

        play.talk(player, STEWARD);
        play.talk(player, STEWARD);
        play.click(player, STEWARD, "TELEPORT");
        play.talk(player, JINIA_AT_THE_CASTLE);

        assertThat(play.pagesOf(player)).containsExactly("32029-01.html", "32029-01.html", "32781-01.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(8);
        verify(movements).teleport(player, new Location(103045, -124361, -2768, 0), 0);
    }

    @Test
    void steward_shouldLeadNobody_belowLevel82() {
        when(player.getLevel()).thenReturn(81);
        play.startQuest(player, NAME, 8);

        play.click(player, STEWARD, "TELEPORT");

        verifyNoInteractions(movements);
        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
    }

    @Test
    void rafforty_shouldPayOnce_afterTheDefeat() {
        play.startQuest(player, NAME, 10);

        play.talk(player, JINIA_AT_THE_CASTLE);
        play.talk(player, RAFFORTY);
        play.talk(player, RAFFORTY);

        assertThat(play.pagesOf(player)).containsExactly("32781-04.html", "32020-08.html", "32020-05.htm");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 283_425L));
        verify(quests).rewardExperience(player, 939_075, 83_855);
    }
}
