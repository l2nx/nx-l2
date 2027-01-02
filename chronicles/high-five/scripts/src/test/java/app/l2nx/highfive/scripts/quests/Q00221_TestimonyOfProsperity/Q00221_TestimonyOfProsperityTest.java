/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00221_TestimonyOfProsperity;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** The record of the quest does not reach the way of the key: its parts come from one another. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00221_TestimonyOfProsperityTest {
    private static final String NAME = "Q00221_TestimonyOfProsperity";
    private static final int NIKOLA = 30621;
    private static final int BOX_OF_TITAN = 30622;
    private static final int MARSH_STAKATO = 20157;
    private static final int TOAD_LORD = 20231;
    private static final int MARSH_SPIDER = 20233;
    private static final int KEY_OF_TITAN = 3030;
    private static final int MAPHR_TABLET_FRAGMENT = 3245;
    private static final int MEET_NIKOLA = 4;
    private static final int HUNT_FOR_THE_KEY = 7;
    private static final int MAKE_THE_KEY = 8;
    private static final int RETURN = 9;

    private final Bag bag = new Bag();
    private final Quests quests = new Quests();

    @Test
    void nikola_shouldLeadFromTheClayToTheFragment() {
        try (ScriptPlay play = new ScriptPlay(new Q00221_TestimonyOfProsperity(quests, bag))) {
            final Player player = play.player();
            play.startQuest(player, NAME, MEET_NIKOLA);

            play.talk(player, NIKOLA);
            play.click(player, NIKOLA, "30621-02.html");
            play.click(player, NIKOLA, "30621-03.html");
            play.click(player, NIKOLA, "30621-04.html");
            play.click(player, BOX_OF_TITAN, "30622-02.html");
            play.talk(player, NIKOLA);
            assertThat(play.stepOf(player, NAME)).isEqualTo(HUNT_FOR_THE_KEY);

            kill(play, player, MARSH_STAKATO, 20);
            kill(play, player, TOAD_LORD, 10);
            kill(play, player, MARSH_SPIDER, 10);
            assertThat(play.stepOf(player, NAME)).isEqualTo(MAKE_THE_KEY);

            // A dwarf has made the key.
            bag.with(KEY_OF_TITAN, 1);
            play.click(player, BOX_OF_TITAN, "30622-04.html");

            assertThat(play.stepOf(player, NAME)).isEqualTo(RETURN);
            assertThat(bag.content()).isEqualTo(Map.of(MAPHR_TABLET_FRAGMENT, 1L));
            assertThat(play.pagesOf(player))
                    .containsExactly(
                            "30621-01.html",
                            "30621-02.html",
                            "30621-03.html",
                            "30621-04.html",
                            "30622-02.html",
                            "30621-06.html",
                            "30622-04.html");
        }
    }

    /** The key goes from player to player, so the box asks for the step as well. */
    @Test
    void box_shouldStayClosed_beforeTheHunt() {
        bag.with(KEY_OF_TITAN, 1);
        try (ScriptPlay play = new ScriptPlay(new Q00221_TestimonyOfProsperity(quests, bag))) {
            final Player player = play.player();
            play.startQuest(player, NAME, MEET_NIKOLA);

            play.click(player, BOX_OF_TITAN, "30622-04.html");

            assertThat(play.stepOf(player, NAME)).isEqualTo(MEET_NIKOLA);
            assertThat(bag.content()).isEqualTo(Map.of(KEY_OF_TITAN, 1L));
        }
    }

    private static void kill(ScriptPlay play, Player player, int monster, int times) {
        for (int kill = 0; kill < times; kill++) {
            play.kill(player, monster);
        }
    }
}
