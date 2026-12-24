/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00418_PathOfTheArtisan;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00418_PathOfTheArtisanTest {
    private static final String NAME = "Q00418_PathOfTheArtisan";
    private static final int PINTER = 30298;
    private static final int SILVERA = 30527;
    private static final int HITCHI = 31963;
    private static final int BOOGLE_RATMAN = 20389;
    private static final int BOOGLE_RATMAN_LEADER = 20390;
    private static final int ADENA = 57;
    private static final int FIRST_CERTIFICATE = 1633;
    private static final int SECOND_CERTIFICATE = 1634;
    private static final int FINAL_CERTIFICATE = 1635;
    private static final int TOOTH = 1636;
    private static final int LEADERS_TOOTH = 1637;
    private static final int SECRET_BOX = 1641;
    private static final String CHOOSE_GLUDIO = "30527-08b.html";
    private static final String CHOOSE_SCHUTTGART = "30527-08c.html";
    private static final String DELIVER_THE_MESSAGE = "31963-07.html";
    private static final String REFUSE = "31963-09.html";
    private static final String STOP_RIGHT_THERE = "31963-10.html";

    private final Bag bag = new Bag();
    private final ScriptPlay play = new ScriptPlay(new Q00418_PathOfTheArtisan(new Quests(), bag));
    private final Player player = play.player();

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void silvera_shouldTakeTheTeethOnce_forOneOfTheTwoTests() {
        play.startQuest(player, NAME, 1);

        for (int kill = 0; kill < 12; kill++) {
            play.kill(player, BOOGLE_RATMAN);
        }
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        for (int kill = 0; kill < 4; kill++) {
            play.kill(player, BOOGLE_RATMAN_LEADER);
        }

        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
        assertThat(bag.content()).isEqualTo(Map.of(TOOTH, 10L, LEADERS_TOOTH, 2L));

        play.click(player, SILVERA, CHOOSE_GLUDIO);
        play.click(player, SILVERA, CHOOSE_SCHUTTGART);

        assertThat(play.pagesOf(player)).containsExactly(CHOOSE_GLUDIO);
        assertThat(play.stepOf(player, NAME)).isEqualTo(3);
        assertThat(bag.content()).isEqualTo(Map.of(FIRST_CERTIFICATE, 1L));
    }

    @Test
    void hitchi_shouldRewardOnce_whoHasRefused() {
        play.startQuest(player, NAME, 9);

        play.click(player, HITCHI, STOP_RIGHT_THERE);
        assertThat(bag.content()).isEmpty();

        play.click(player, HITCHI, REFUSE);
        play.click(player, HITCHI, DELIVER_THE_MESSAGE);
        play.talk(player, HITCHI);
        play.click(player, HITCHI, STOP_RIGHT_THERE);
        play.click(player, HITCHI, STOP_RIGHT_THERE);

        assertThat(play.pagesOf(player)).containsExactly(REFUSE, "31963-11.html", STOP_RIGHT_THERE);
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 81_900L, FINAL_CERTIFICATE, 1L));
    }

    @Test
    void pinter_shouldGiveTheBoxAndTheCertificateAgain_butOnlyOne() {
        play.startQuest(player, NAME, 7);

        play.talk(player, PINTER);
        play.talk(player, PINTER);

        assertThat(bag.content()).isEqualTo(Map.of(SECOND_CERTIFICATE, 1L, SECRET_BOX, 1L));
    }

    @Test
    void silvera_shouldSendOnWithTheCertificate_whoHasFinished() {
        play.finishQuest(player, NAME);

        play.talk(player, SILVERA);
        bag.with(FINAL_CERTIFICATE, 1);
        play.talk(player, SILVERA);

        assertThat(play.pagesOf(player)).containsExactly("alreadycompleted.htm", "30527-04.htm");
    }
}
