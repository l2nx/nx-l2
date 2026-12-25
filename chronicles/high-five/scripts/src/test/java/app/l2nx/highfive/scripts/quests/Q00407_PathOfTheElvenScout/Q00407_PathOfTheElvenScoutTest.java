/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00407_PathOfTheElvenScout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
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
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00407_PathOfTheElvenScoutTest {
    private static final String NAME = "Q00407_PathOfTheElvenScout";
    private static final int REORIA = 30328;
    private static final int BABENCO = 30334;
    private static final int MORETTI = 30337;
    private static final int PRIAS = 30426;
    private static final int LETTER_OF_REORIA = 1207;
    private static final int FIRST_PIECE = 1208;
    private static final int LAST_PIECE = 1211;
    private static final int HERB = 1212;
    private static final int LETTER_OF_MORETTI = 1214;
    private static final int LETTER_OF_PRIAS = 1215;
    private static final int CERTIFICATE = 1216;
    private static final int RECOMMENDATION = 1217;
    private static final int KEY = 1293;
    private static final int ADENA = 57;
    private static final int PATROL = 20053;
    private static final int SENTRY = 27031;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        doNothing().when(quests).celebrate(any());
        play = new ScriptPlay(new Q00407_PathOfTheElvenScout(quests, bag));
        player = play.player();
        when(player.getLevel()).thenReturn(18);
        when(player.getPlayerClass()).thenReturn(PlayerClass.ELVEN_FIGHTER);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "{0}, level {1}, recommendations {2}")
    @CsvSource({
        "ELVEN_FIGHTER, 18, 0, 30328-05.htm",
        "ELVEN_FIGHTER, 17, 0, 30328-03.htm",
        "ELVEN_FIGHTER, 18, 1, 30328-04.htm",
        "ELVEN_SCOUT, 40, 0, 30328-02a.htm",
        "FIGHTER, 18, 0, 30328-02.htm"
    })
    void reoria_shouldSendAnElvenFighterFromLevel18(
            PlayerClass classId, int level, int recommendations, String answer) {
        when(player.getPlayerClass()).thenReturn(classId);
        when(player.getLevel()).thenReturn(level);
        if (recommendations > 0) {
            bag.with(RECOMMENDATION, recommendations);
        }

        play.talk(player, REORIA);
        play.click(player, REORIA, "ACCEPT");

        assertThat(play.pagesOf(player)).containsExactly("30328-01.htm", answer);
        assertThat(bag.count(player, LETTER_OF_REORIA)).isEqualTo(answer.equals("30328-05.htm") ? 1 : 0);
    }

    @Test
    void errand_shouldLeadFromMorettiToPriasAndBack() {
        play.startQuest(player, NAME, 1);

        play.click(player, MORETTI, "30337-03.html");
        assertThat(step()).isEqualTo(1);
        talkTwice(REORIA);
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_REORIA, 1L));
        play.talk(player, BABENCO);
        play.talk(player, MORETTI);
        play.click(player, MORETTI, "30337-02.html");
        play.click(player, MORETTI, "30337-03.html");
        play.click(player, MORETTI, "30337-03.html");
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(2);
        play.talk(player, BABENCO);
        play.talk(player, MORETTI);
        for (int piece = FIRST_PIECE; piece <= LAST_PIECE; piece++) {
            assertThat(step()).isEqualTo(2);
            play.kill(player, PATROL);
            assertThat(bag.content()).hasSize(piece - FIRST_PIECE + 1).containsEntry(piece, 1L);
        }
        assertThat(step()).isEqualTo(3);
        play.kill(player, PATROL);
        talkTwice(MORETTI);
        assertThat(bag.content()).isEqualTo(Map.of(HERB, 1L, LETTER_OF_MORETTI, 1L));
        assertThat(step()).isEqualTo(4);
        play.talk(player, REORIA);
        talkTwice(PRIAS);
        assertThat(step()).isEqualTo(5);
        play.kill(player, SENTRY);
        play.kill(player, SENTRY);
        assertThat(bag.count(player, KEY)).isOne();
        assertThat(bag.chanceOf(KEY)).isEqualTo(0.6);
        assertThat(step()).isEqualTo(6);
        talkTwice(PRIAS);
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_PRIAS, 1L));
        assertThat(step()).isEqualTo(7);
        talkTwice(MORETTI);

        assertThat(bag.content()).isEqualTo(Map.of(CERTIFICATE, 1L));
        assertThat(step()).isEqualTo(8);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "noquest.htm",
                        "30328-06.html",
                        "30328-06.html",
                        "noquest.htm",
                        "30337-01.html",
                        "30337-02.html",
                        "30337-03.html",
                        "30334-01.html",
                        "30337-04.html",
                        "30337-06.html",
                        "30337-09.html",
                        "30328-08.html",
                        "30426-01.html",
                        "30426-01.html",
                        "30426-02.html",
                        "30426-04.html",
                        "30337-07.html",
                        "30337-08.html");
    }

    @ParameterizedTest(name = "without the piece {0}")
    @ValueSource(ints = {1208, 1209, 1210, 1211})
    void moretti_shouldWaitForEveryPiece_andALostOneCanBeFoundAgain(int missing) {
        play.startQuest(player, NAME, 3);
        for (int piece = FIRST_PIECE; piece <= LAST_PIECE; piece++) {
            if (piece != missing) {
                bag.with(piece, 1);
            }
        }

        play.talk(player, MORETTI);
        play.kill(player, PATROL);
        assertThat(bag.count(player, missing)).isOne();
        play.talk(player, MORETTI);

        assertThat(play.pagesOf(player)).containsExactly("30337-05.html", "30337-06.html");
        assertThat(step()).isEqualTo(4);
    }

    @ParameterizedTest(name = "without the item {0}")
    @ValueSource(ints = {HERB, LETTER_OF_MORETTI})
    void prias_shouldNotSpeak_withoutTheHerbAndTheLetter(int missing) {
        play.startQuest(player, NAME, 6);
        bag.with(KEY, 1).with(missing == HERB ? LETTER_OF_MORETTI : HERB, 1);

        play.talk(player, PRIAS);
        assertThat(step()).isEqualTo(6);
        play.talk(player, MORETTI);
        play.talk(player, PRIAS);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "30337-09.html", "30426-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_PRIAS, 1L));
    }

    @Test
    void prias_shouldAskForTheKeyAgain_whenItIsLost() {
        play.startQuest(player, NAME, 6);
        bag.with(HERB, 1).with(LETTER_OF_MORETTI, 1);

        play.talk(player, PRIAS);
        assertThat(step()).isEqualTo(6);
        play.kill(player, SENTRY);
        play.talk(player, PRIAS);

        assertThat(play.pagesOf(player)).containsExactly("30426-01.html", "30426-02.html");
        assertThat(step()).isEqualTo(7);
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"18, 591724, 33328", "19, 456128, 26630", "20, 320534, 19932", "30, 320534, 19932"})
    void reoria_shouldPayForTheCertificate_once(int level, long experience, int sp) {
        when(player.getLevel()).thenReturn(level);
        play.startQuest(player, NAME, 8);

        play.talk(player, REORIA);
        assertThat(bag.content()).isEmpty();
        play.talk(player, MORETTI);
        talkTwice(REORIA);

        verify(quests).rewardExperience(player, experience, sp);
        assertThat(bag.content()).containsEntry(ADENA, 163_800L).containsEntry(RECOMMENDATION, 1L);
        assertThat(play.pagesOf(player))
                .containsExactly("30328-08.html", "30337-08.html", "30328-07.html", "30328-04.htm");
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
