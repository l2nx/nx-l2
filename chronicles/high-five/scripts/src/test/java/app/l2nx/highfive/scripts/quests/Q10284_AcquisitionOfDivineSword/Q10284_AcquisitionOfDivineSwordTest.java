/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q10284_AcquisitionOfDivineSword;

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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The end of the talk with Jinia is in {@code JiniaHideoutTest}, the mine in {@code MithrilMineTest}. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q10284_AcquisitionOfDivineSwordTest {
    private static final String NAME = "Q10284_AcquisitionOfDivineSword";
    private static final String REQUEST = "Q10283_RequestOfIceMerchant";
    private static final int RAFFORTY = 32020;
    private static final int JINIA = 32760;
    private static final int ADENA = 57;
    private static final Map<Character, String> STORIES =
            Map.of('Q', "32760-02c.html", 'G', "32760-03c.html", 'S', "32760-04c.html");

    private final Bag bag = new Bag();
    private final Movements movements = mock(Movements.class);
    private final Quests quests = spy(new Quests());
    private final ScriptPlay play = new ScriptPlay(new Q10284_AcquisitionOfDivineSword(quests, bag, movements));
    private final Player player = play.player();

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}, the request is done: {1}")
    @CsvSource({"81, true, 32020-04.html", "82, false, 32020-04.html", "82, true, 32020-01.htm"})
    void rafforty_shouldSendOnlyWhoHasDoneTheRequest(int level, boolean done, String page) {
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(10283, REQUEST)));
        when(player.getLevel()).thenReturn(level);
        if (done) {
            play.finishQuest(player, REQUEST);
        }

        play.talk(player, RAFFORTY);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    /** Q is the story of the Ice Queen, G that of the guild, S that of the sword. */
    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "Q, 32760-05a.html, 32760-01a.html",
        "G, 32760-05b.html, 32760-01b.html",
        "S, 32760-05c.html, 32760-01c.html",
        "GS, 32760-05d.html, 32760-01d.html",
        "SQ, 32760-05e.html, 32760-01e.html",
        "QG, 32760-05f.html, 32760-01f.html",
        "QQG, 32760-05f.html, 32760-01f.html"
    })
    void jinia_shouldOfferTheOtherStories_andNoMissionYet(String heard, String offer, String greeting) {
        play.startQuest(player, NAME, 2);
        heard.chars().forEach(story -> play.click(player, JINIA, STORIES.get((char) story)));

        play.click(player, JINIA, "another_story");
        play.talk(player, JINIA);
        play.click(player, JINIA, "32760-06.html");
        play.click(player, JINIA, "32760-07.html");

        assertThat(play.pagesOf(player))
                .hasSize(heard.length() + 4)
                .endsWith(offer, greeting, "noquest.htm", "noquest.htm");
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
    }

    @Test
    void jinia_shouldTellTheMission_afterAllThreeStories() {
        play.startQuest(player, NAME, 2);
        play.talk(player, JINIA);
        STORIES.values().forEach(story -> play.click(player, JINIA, story));

        play.click(player, JINIA, "another_story");
        play.talk(player, JINIA);
        play.click(player, JINIA, "32760-06.html");

        assertThat(play.pagesOf(player))
                .startsWith("32760-01.html")
                .endsWith("32760-05g.html", "32760-01g.html", "32760-06.html");
    }

    @Test
    void whoClosedTheWindow_shouldStillGetOutOfTheHideout() {
        play.startQuest(player, NAME, 3);

        play.talk(player, JINIA);
        play.click(player, JINIA, "exit_instance");

        assertThat(play.pagesOf(player)).containsExactly("32760-07.html");
        verify(movements).teleport(player, new Location(113793, -109342, -845, 0), 0);
    }

    @ParameterizedTest
    @CsvSource({"32653, 32654", "32654, 32653"})
    void guards_shouldPayOnce_whenKegorIsSafe(int guard, int other) {
        play.startQuest(player, NAME, 6);

        play.talk(player, guard);
        play.talk(player, other);

        assertThat(play.pagesOf(player)).containsExactly(guard + "-04.html", "noquest.htm");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 296_425L));
        verify(quests).rewardExperience(player, 921_805, 82_230);
    }

    @ParameterizedTest(name = "{0} at level {1}")
    @CsvSource({"32653, 81, -05.html", "32653, 82, -01.html", "32654, 81, -05.html", "32654, 82, -01.html"})
    void guards_shouldLetIn_fromLevel82(int guard, int level, String page) {
        when(player.getLevel()).thenReturn(level);
        play.startQuest(player, NAME, 3);

        play.talk(player, guard);

        assertThat(play.pagesOf(player)).containsExactly(guard + page);
    }
}
