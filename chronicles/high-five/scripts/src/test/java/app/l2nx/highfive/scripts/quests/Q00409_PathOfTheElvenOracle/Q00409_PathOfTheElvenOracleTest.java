/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00409_PathOfTheElvenOracle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** The record of the quest fights alone; here somebody helps. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00409_PathOfTheElvenOracleTest {
    private static final int LIZARDMAN_SCOUT = 27033;
    private static final int LIZARD_CAPTAIN_ORDER = 1234;
    private static final int FIGHT_FOR_ALLANA = 2;
    private static final int RETURN_TO_MANUEL = 7;
    private static final int TRY_AGAIN = 8;
    private static final int MANUEL = 30293;
    private static final int ALLANA = 30424;
    private static final String NAME = "Q00409_PathOfTheElvenOracle";

    private final Bag bag = new Bag();
    private final ScriptPlay play = new ScriptPlay(new Q00409_PathOfTheElvenOracle(
            new Quests(), bag, mock(Spawns.class), mock(NpcAi.class), mock(Speech.class)));
    private final Attackable scout = play.npc(LIZARDMAN_SCOUT);

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void lizardman_shouldLeaveItsOrder_toWhoFightsAlone() {
        final Player player = player(11);

        play.attack(player, scout, false);
        play.kill(player, scout);

        assertThat(bag.count(player, LIZARD_CAPTAIN_ORDER)).isOne();
    }

    @Test
    void lizardman_shouldLeaveNothing_whenSomebodyHasHelped() {
        final Player player = player(11);

        play.attack(player, scout, false);
        play.attack(player(12), scout, false);
        play.kill(player, scout);

        assertThat(bag.count(player, LIZARD_CAPTAIN_ORDER)).isZero();
    }

    /** The lizardmen have come, and the player has no order of theirs to show. */
    @Test
    void allana_shouldSendBackToManuel_whoSendsToHerAgain() {
        final Player player = player(11);
        play.click(player, ALLANA, "replay_1");

        play.talk(player, ALLANA);
        assertThat(play.stepOf(player, NAME)).isEqualTo(RETURN_TO_MANUEL);

        play.talk(player, ALLANA);
        play.talk(player, MANUEL);

        assertThat(play.stepOf(player, NAME)).isEqualTo(TRY_AGAIN);
        assertThat(play.pagesOf(player)).containsExactly("30424-05.html", "30424-05.html", "30293-09.html");
    }

    /** Also who did not talk to her: the fight itself has told enough. */
    @Test
    void manuel_shouldSendToAllanaAgain_rightAfterTheFight() {
        final Player player = player(11);
        play.click(player, ALLANA, "replay_1");

        play.talk(player, MANUEL);

        assertThat(play.stepOf(player, NAME)).isEqualTo(TRY_AGAIN);
    }

    private Player player(int id) {
        final Player player = play.player();
        when(player.getObjectId()).thenReturn(id);
        play.startQuest(player, NAME, FIGHT_FOR_ALLANA);
        return player;
    }
}
