/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00126_TheNameOfEvil2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00126_TheNameOfEvil2Test {
    private static final String NAME = "Q00126_TheNameOfEvil2";
    private static final String QUEST_BEFORE = "Q00125_TheNameOfEvil1";
    private static final int SEAL_STONE = 32_109;
    private static final int MUSHIKA = 32_114;
    private static final int ASAMAH = 32_115;
    private static final int CHUTA_KAIMU = 32_121;
    private static final int WARRIORS_GRAVE = 32_122;
    private static final int ENCHANT_WEAPON_A = 729;
    private static final int FRAGMENT = 8_782;
    private static final int BONE_POWDER = 8_783;
    private static final int ADENA = 57;
    private static final int SONG_IS_SUNG = 17;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private MockedStatic<Replication> replication;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        replication = mockStatic(Replication.class);
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        play = new ScriptPlay(new Q00126_TheNameOfEvil2(quests, bag));
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(125, QUEST_BEFORE)));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        replication.close();
    }

    @ParameterizedTest(name = "level {0}, the quest before completed: {1}")
    @CsvSource({"76, true, 32115-0.htm", "77, false, 32115-0b.htm", "77, true, 32115-0a.htm"})
    void asamah_shouldAskWhoHasBroughtTheEpitaph_fromLevel77(int level, boolean completed, String page) {
        when(player.getLevel()).thenReturn(level);
        if (completed) {
            play.finishQuest(player, QUEST_BEFORE);
        }

        play.talk(player, ASAMAH);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the pillar {0}")
    @CsvSource({
        "32119, 2, EtcSound.elcroki_song_1st",
        "32120, 5, EtcSound.elcroki_song_2nd",
        "32121, 8, EtcSound.elcroki_song_3rd"
    })
    void pillar_shouldAnswerInThreeSteps_andSingItsVerse(int pillar, int step, String verse) {
        startedAt(step);

        play.talk(player, pillar);
        assertThat(step()).isEqualTo(step);
        play.click(player, pillar, pillar + "-3.html");
        assertThat(step()).isEqualTo(step + 1);
        play.click(player, pillar, pillar + "-4.html");
        assertThat(step()).isEqualTo(step + 2);
        play.click(player, pillar, pillar + "-4a.html");
        play.click(player, pillar, pillar + "-5.html");
        assertThat(step()).isEqualTo(step + 3);
        play.talk(player, pillar);
        play.click(player, pillar, pillar + "-5b.html");

        assertThat(play.pagesOf(player))
                .containsExactly(Stream.of("2", "3", "4", "4a", "5", "5a", "5b")
                        .map(page -> pillar + "-" + page + ".html")
                        .toArray(String[]::new));
        verify(player, times(2)).tell(new SoundPlayed(verse));
    }

    @Test
    void fragment_shouldBeShownAtTheGrave() {
        startedAt(10);

        clickTwice(CHUTA_KAIMU, "32121-5.html");
        assertThat(bag.content()).isEqualTo(Map.of(FRAGMENT, 1L));
        play.talk(player, WARRIORS_GRAVE);
        assertThat(step()).isEqualTo(12);
        clickTwice(WARRIORS_GRAVE, "32122-2d.html");
        clickTwice(WARRIORS_GRAVE, "32122-3.html");

        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(13);
    }

    @ParameterizedTest(name = "step {0}, a wrong note leads to {2}")
    @CsvSource({
        "14, DO_One MI_One FA_One SOL_One FA2_One, 32122-4d.html, 0, 32122-4m.html, 32122-4n.html",
        "14, DO_One MI_One FA_One SOL_One FA2_One, 32122-4f.html, 1, 32122-4m.html, 32122-4n.html",
        "14, DO_One MI_One FA_One SOL_One FA2_One, 32122-4h.html, 2, 32122-4m.html, 32122-4n.html",
        "14, DO_One MI_One FA_One SOL_One FA2_One, 32122-4j.html, 3, 32122-4m.html, 32122-4n.html",
        "14, DO_One MI_One FA_One SOL_One FA2_One, 32122-4l.html, 4, 32122-4l.html, 32122-4n.html",
        "15, FA_Two SOL_Two TI_Two SOL2_Two FA2_Two, 32122-5a.html, 0, 32122-5i.html, 32122-5j.html",
        "15, FA_Two SOL_Two TI_Two SOL2_Two FA2_Two, 32122-5c.html, 1, 32122-5i.html, 32122-5j.html",
        "15, FA_Two SOL_Two TI_Two SOL2_Two FA2_Two, 32122-5e.html, 2, 32122-5i.html, 32122-5j.html",
        "15, FA_Two SOL_Two TI_Two SOL2_Two FA2_Two, 32122-5g.html, 3, 32122-5i.html, 32122-5j.html",
        "15, FA_Two SOL_Two TI_Two SOL2_Two FA2_Two, 32122-5i.html, 4, 32122-5i.html, 32122-5j.html",
        "16, SOL_Three FA_Three MI_Three FA2_Three MI2_Three, 32122-6a.html, 0, 32122-6i.html, 32122-6j.html",
        "16, SOL_Three FA_Three MI_Three FA2_Three MI2_Three, 32122-6c.html, 1, 32122-6i.html, 32122-6j.html",
        "16, SOL_Three FA_Three MI_Three FA2_Three MI2_Three, 32122-6e.html, 2, 32122-6i.html, 32122-6j.html",
        "16, SOL_Three FA_Three MI_Three FA2_Three MI2_Three, 32122-6g.html, 3, 32122-6i.html, 32122-6j.html",
        "16, SOL_Three FA_Three MI_Three FA2_Three MI2_Three, 32122-6i.html, 4, 32122-6i.html, 32122-6j.html"
    })
    void verse_shouldNeedAllItsNotes(
            int step, String verse, String wrong, int wrongPlace, String failure, String success) {
        startedAt(step);
        final String[] notes = verse.split(" ");

        for (int place = 0; place < notes.length; place++) {
            play.click(player, WARRIORS_GRAVE, place == wrongPlace ? wrong : notes[place]);
        }
        assertThat(play.pagesOf(player)).hasSize(5).endsWith(failure);
        assertThat(step()).isEqualTo(step);
        for (String note : notes) {
            play.click(player, WARRIORS_GRAVE, note);
        }

        assertThat(play.pagesOf(player)).hasSize(10).endsWith(success);
        assertThat(step()).isEqualTo(step + 1);
    }

    /** The player has closed the page after the song, whose link gives the ashes. */
    @Test
    void grave_shouldGiveTheAshesOnce_whenThePlayerComesBackWithoutThem() {
        startedAt(SONG_IS_SUNG);

        play.talk(player, WARRIORS_GRAVE);
        assertThat(bag.content()).isEqualTo(Map.of(BONE_POWDER, 1L));
        play.talk(player, WARRIORS_GRAVE);

        assertThat(bag.content()).isEqualTo(Map.of(BONE_POWDER, 1L));
        assertThat(play.pagesOf(player)).containsExactly("32122-7.html", "32122-7b.html");
    }

    @Test
    void ashes_shouldMakeAnElrokianWarrior() {
        startedAt(SONG_IS_SUNG);

        clickTwice(WARRIORS_GRAVE, "32122-7.html");
        play.click(player, WARRIORS_GRAVE, "32122-8.html");
        assertThat(bag.content()).isEqualTo(Map.of(BONE_POWDER, 1L));
        bag.takeAll(player, BONE_POWDER);
        play.talk(player, SEAL_STONE);
        play.talk(player, WARRIORS_GRAVE);
        play.talk(player, WARRIORS_GRAVE);
        assertThat(bag.content()).isEqualTo(Map.of(BONE_POWDER, 1L));
        play.talk(player, SEAL_STONE);
        play.click(player, SEAL_STONE, "32109-2.html");
        bag.takeAll(player, BONE_POWDER);
        play.click(player, SEAL_STONE, "32109-3.html");
        assertThat(step()).isEqualTo(19);
        play.talk(player, WARRIORS_GRAVE);
        clickTwice(SEAL_STONE, "32109-3.html");

        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(20);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32122-7.html",
                        "32122-7b.html",
                        "32122-8.html",
                        "noquest.htm",
                        "32122-8.html",
                        "32122-8.html",
                        "32109-1.html",
                        "32109-2.html",
                        "noquest.htm",
                        "32122-9.html",
                        "32109-3.html");
    }

    @Test
    void mushika_shouldPayOnce_afterThePassword() {
        startedAt(22);

        play.click(player, MUSHIKA, "32114-3.html");
        assertThat(bag.content()).isEmpty();
        clickTwice(MUSHIKA, "32114-2.html");
        assertThat(step()).isEqualTo(23);
        clickTwice(MUSHIKA, "32114-3.html");

        assertThat(bag.content()).isEqualTo(Map.of(ENCHANT_WEAPON_A, 1L, ADENA, 460_483L));
        verify(quests).rewardExperience(player, 1_015_973, 102_802);
        assertThat(WorldLoopExtension.<Boolean>callInPass(
                        () -> player.getQuestState(NAME).isCompleted()))
                .isTrue();
        assertThat(play.pagesOf(player)).containsExactly("32114-2.html", "32114-2.html", "32114-3.html");
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
