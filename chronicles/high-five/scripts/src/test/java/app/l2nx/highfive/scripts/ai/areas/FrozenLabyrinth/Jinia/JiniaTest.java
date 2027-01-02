/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.FrozenLabyrinth.Jinia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class JiniaTest {
    private static final int JINIA = 32781;
    private static final String REUNION = "Q10286_ReunionWithSirra";
    private static final int COMPLETED = 99;

    private final Bag bag = new Bag();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Jinia(new Quests(), bag));
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(10286, REUNION)));
        player = play.player();
    }

    @AfterEach
    void close() {
        play.close();
    }

    private void bring(Integer step) {
        if (step == null) {
            return;
        }
        if (step == COMPLETED) {
            play.finishQuest(player, REUNION);
        } else {
            play.startQuest(player, REUNION, step);
        }
    }

    /** Empty is a quest that has not begun, 99 one that is completed. */
    @ParameterizedTest(name = "at level {0}, Reunion with Sirra at {1}: {2}")
    @CsvSource({
        "82, , 32781-02.html",
        "82, 4, 32781-02.html",
        "82, 5, 32781-09.html",
        "82, 6, 32781-09.html",
        "82, 7, 32781-01.html",
        "82, 99, 32781-02.html",
        "81, 5, 32781-02.html",
        "81, 7, 32781-02.html"
    })
    void jinia_shouldSpeakOfTheReunion_toWhoIsOnIt(int level, Integer step, String page) {
        when(player.getLevel()).thenReturn(level);
        bring(step);

        play.firstTalk(player, play.npc(JINIA));

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "Reunion with Sirra at {0}: {1}")
    @CsvSource({", 15470", "7, 15470", "99, 15469"})
    void jinia_shouldGiveOneCore_theFrozenOneAfterTheReunion(Integer step, int core) {
        bring(step);

        play.click(player, JINIA, "check");
        play.click(player, JINIA, "check");

        assertThat(play.pagesOf(player)).containsExactly("32781-04.html", "32781-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(core, 1L));
    }
}
