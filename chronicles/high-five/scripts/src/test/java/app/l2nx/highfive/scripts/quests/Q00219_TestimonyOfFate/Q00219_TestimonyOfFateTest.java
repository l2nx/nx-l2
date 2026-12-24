/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00219_TestimonyOfFate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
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
class Q00219_TestimonyOfFateTest {
    private static final String NAME = "Q00219_TestimonyOfFate";
    private static final int ROA = 30114;
    private static final int NORMAN = 30210;
    private static final int THIFIELL = 30358;
    private static final int ARKENIA = 30419;
    private static final int IXIA = 30463;
    private static final int KAIRA = 30476;
    private static final int SPIRIT = 30613;
    private static final int METHEUS = 30614;
    private static final int PIXY = 31845;
    private static final int TREANT = 31850;
    private static final int HANGMAN_TREE = 20144;
    private static final int LURKER = 27079;
    private static final int[] SKULL_BEARERS = {20554, 20600, 20270, 20582};
    private static final int[] MATERIALS = {3178, 3179, 3180, 3181, 3182};
    private static final int MARK = 3172;
    private static final int KAIRAS_LETTER = 3173;
    private static final int REMAINS = 3175;
    private static final int TEXTBOOK = 3176;
    private static final int LIST = 3177;
    private static final int BELLADONNA = 3183;
    private static final int GARNET = 3193;
    private static final int FAIRY_DUST = 3198;
    private static final int SEED = 3199;
    private static final int LEAF = 3200;
    private static final int SAP = 3201;
    private static final int ARKENIAS_LETTER = 3202;
    private static final int DIAMOND = 7562;
    private static final int ADENA = 57;
    private static final String ASK_FOR_THE_DUST = "31845-02.html";
    private static final String ASK_FOR_THE_SAP = "31850-02.html";

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private ScriptPlay play;
    private Player player;
    private Npc spirit;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            spirit = play.npc(call.getArgument(0));
            return spirit;
        });
        play = new ScriptPlay(new Q00219_TestimonyOfFate(quests, bag, spawns, ScriptPlay.timers()));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "{0}, level {1}, second class: {2}")
    @CsvSource({
        "ELF, 37, true, 30476-01.html",
        "DARK_ELF, 36, true, 30476-02.html",
        "DARK_ELF, 37, false, 30476-01a.html",
        "DARK_ELF, 37, true, 30476-03.htm"
    })
    void kaira_shouldAskForADarkElfOfLevel37WithASecondClass(Race race, int level, boolean second, String page) {
        be(race, level, second);

        play.talk(player, KAIRA);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void yes_shouldGiveTheLetterAndTheDiamonds() {
        be(Race.DARK_ELF, 37, true);

        play.click(player, KAIRA, "ACCEPT");
        play.click(player, KAIRA, "ACCEPT");

        assertThat(bag.content()).isEqualTo(Map.of(KAIRAS_LETTER, 1L, DIAMOND, 98L));
        assertThat(play.pagesOf(player)).containsExactly("30476-05a.htm");
    }

    @Test
    void metheus_shouldTakeTheRemains_andATreeGivesLostOnesAgain() {
        startedAt(1);
        bag.with(KAIRAS_LETTER, 1);
        play.talk(player, METHEUS);
        play.talk(player, METHEUS);
        play.kill(player, HANGMAN_TREE);
        assertThat(bag.content()).isEqualTo(Map.of(REMAINS, 1L));
        assertThat(step()).isEqualTo(3);

        bag.takeAll(player, REMAINS);
        play.talk(player, METHEUS);
        play.kill(player, HANGMAN_TREE);
        play.kill(player, HANGMAN_TREE);
        play.talk(player, METHEUS);

        assertThat(play.pagesOf(player))
                .containsExactly("30614-01.html", "30614-02.html", "noquest.htm", "30614-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(TEXTBOOK, 1L));
        assertThat(step()).isEqualTo(4);
    }

    @ParameterizedTest(name = "at step {0} the NPC {1}")
    @CsvSource({
        "4, 30476, 30476-08.html, 5",
        "4, 30614, 30614-04.html, 5",
        "6, 30476, 30476-08.html, 6",
        "6, 30614, 30614-04.html, 6",
        "7, 30476, 30476-08.html, 7",
        "7, 30614, 30614-04.html, 7",
        "12, 30476, 30476-10.html, 12"
    })
    void talkOnTheWay_shouldNeverSetThePlayerBack(int step, int npc, String page, int next) {
        startedAt(step);

        play.talk(player, npc);

        assertThat(play.pagesOf(player)).containsExactly(page);
        assertThat(step()).isEqualTo(next);
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({
        "20158, 3178",
        "20233, 3179",
        "20202, 3180",
        "20192, 3181",
        "20193, 3181",
        "20157, 3182",
        "20230, 3182",
        "20232, 3182",
        "20234, 3182"
    })
    void lastMaterial_shouldSendBackToIxia(int monster, int material) {
        startedAt(6);
        bag.with(LIST, 1);
        for (int each : MATERIALS) {
            bag.with(each, 10);
        }
        bag.takeAll(player, material);
        bag.with(material, 8);

        play.kill(player, monster);
        play.talk(player, IXIA);
        assertThat(step()).isEqualTo(6);
        play.kill(player, monster);
        play.kill(player, monster);
        assertThat(step()).isEqualTo(7);
        assertThat(bag.count(player, material)).isEqualTo(10);
        assertThat(bag.chanceOf(material)).isEqualTo(1.0);
        play.talk(player, IXIA);
        play.talk(player, IXIA);

        assertThat(play.pagesOf(player)).containsExactly("30463-02.html", "30463-03.html", "30463-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(BELLADONNA, 1L));
    }

    /** Every handover twice: the second time gives nothing. */
    @Test
    void belladonna_shouldLeadToTheNoteOfArkenia() {
        startedAt(8);
        bag.with(BELLADONNA, 1);
        when(player.getLevel()).thenReturn(38);

        talkTwice(METHEUS);
        play.talk(player, KAIRA);
        assertThat(spirit.getId()).isEqualTo(SPIRIT);
        assertThat(step()).isEqualTo(10);
        talkTwice(SPIRIT);
        assertThat(step()).isEqualTo(11);
        clickTwice(ROA, "30114-04.html");
        talkTwice(NORMAN);
        clickTwice(KAIRA, "30476-12.html");
        talkTwice(THIFIELL);
        clickTwice(ARKENIA, "30419-02.html");

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30614-05.html",
                        "30614-06.html",
                        "30476-09.html",
                        "30613-01.html",
                        "30613-01.html",
                        "30114-04.html",
                        "30210-01.html",
                        "30210-02.html",
                        "30476-12.html",
                        "30358-01.html",
                        "30358-02.html",
                        "30419-02.html");
        // The charm of Palus and the note of Arkenia.
        assertThat(bag.content()).isEqualTo(Map.of(3190, 1L, 3192, 1L));
        assertThat(step()).isEqualTo(17);
    }

    @Test
    void kaira_shouldRecommendNobody_belowLevel38() {
        final int manuscript = 3187;
        final int instructions = 3188;
        final int recommendation = 3189;
        startedAt(13);
        bag.with(manuscript, 1);
        when(player.getLevel()).thenReturn(37);

        clickTwice(KAIRA, "30476-12.html");
        play.talk(player, KAIRA);
        assertThat(step()).isEqualTo(14);
        assertThat(bag.content()).isEqualTo(Map.of(instructions, 1L));
        when(player.getLevel()).thenReturn(38);
        talkTwice(KAIRA);

        assertThat(play.pagesOf(player))
                .containsExactly("30476-13.html", "30476-14.html", "30476-15.html", "30476-16.html");
        assertThat(bag.content()).isEqualTo(Map.of(recommendation, 1L));
        assertThat(step()).isEqualTo(15);
    }

    @Test
    void kaira_shouldSendToRoa_whoHasMissedTheSpirit() {
        startedAt(9);
        play.talk(player, METHEUS);
        play.talk(player, KAIRA);
        play.pass(Duration.ofSeconds(199));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(spirit);

        play.talk(player, KAIRA);

        assertThat(play.pagesOf(player)).containsExactly("30614-06.html", "30476-09.html", "30476-10.html");
        assertThat(step()).isEqualTo(11);
    }

    @ParameterizedTest(name = "without the skull {0}")
    @ValueSource(ints = {3194, 3195, 3196, 3197})
    void pixy_shouldWaitForEachSkull(int missing) {
        startedAt(17);
        play.talk(player, PIXY);
        killTheSkullBearers();
        assertThat(bag.content()).isEmpty();
        clickTwice(PIXY, ASK_FOR_THE_DUST);
        killTheSkullBearers();
        killTheSkullBearers();
        assertThat(bag.content()).isEqualTo(Map.of(GARNET, 1L, 3194, 1L, 3195, 1L, 3196, 1L, 3197, 1L));

        bag.takeAll(player, missing);
        play.talk(player, PIXY);
        killTheSkullBearers();
        talkTwice(PIXY);
        play.click(player, PIXY, ASK_FOR_THE_DUST);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31845-01.html",
                        ASK_FOR_THE_DUST,
                        "noquest.htm",
                        "31845-03.html",
                        "31845-04.html",
                        "31845-05.html",
                        "noquest.htm");
        assertThat(bag.content()).isEqualTo(Map.of(FAIRY_DUST, 1L));
    }

    @Test
    void treant_shouldGiveTheSapForOneLeaf() {
        startedAt(17);
        play.talk(player, TREANT);
        play.kill(player, LURKER);
        assertThat(bag.content()).isEmpty();
        clickTwice(TREANT, ASK_FOR_THE_SAP);
        play.talk(player, TREANT);

        play.kill(player, LURKER);
        play.kill(player, LURKER);
        assertThat(bag.content()).isEqualTo(Map.of(SEED, 1L, LEAF, 1L));
        talkTwice(TREANT);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31850-01.html",
                        ASK_FOR_THE_SAP,
                        "noquest.htm",
                        "31850-03.html",
                        "31850-04.html",
                        "31850-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(SAP, 1L));
    }

    @ParameterizedTest(name = "without the item {0}")
    @ValueSource(ints = {FAIRY_DUST, SAP})
    void arkenia_shouldWaitForBothHalvesOfTheInk(int missing) {
        startedAt(17);
        bag.with(FAIRY_DUST, 1).with(SAP, 1).takeAll(player, missing);

        play.talk(player, ARKENIA);
        play.click(player, ARKENIA, "30419-05.html");
        assertThat(step()).isEqualTo(17);
        bag.with(missing, 1);
        play.talk(player, ARKENIA);
        clickTwice(ARKENIA, "30419-05.html");

        assertThat(play.pagesOf(player))
                .containsExactly("30419-03.html", "noquest.htm", "30419-04.html", "30419-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(ARKENIAS_LETTER, 1L));
        assertThat(step()).isEqualTo(18);
    }

    @Test
    void reward_shouldBePaidOnce_forTheLetterOfArkenia() {
        startedAt(18);
        play.talk(player, THIFIELL);
        assertThat(bag.content()).isEmpty();
        play.talk(player, ARKENIA);

        talkTwice(THIFIELL);

        assertThat(play.pagesOf(player))
                .containsExactly("noquest.htm", "30419-06.html", "30358-04.html", "noquest.htm");
        assertThat(bag.content()).isEqualTo(Map.of(ARKENIAS_LETTER, 1L, MARK, 1L, ADENA, 247_708L));
        verify(quests).rewardExperience(player, 1_365_470, 91_124);
    }

    private void killTheSkullBearers() {
        for (int monster : SKULL_BEARERS) {
            play.kill(player, monster);
        }
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private void be(Race race, int level, boolean secondClass) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);
        when(player.isInCategory(CategoryType.DELF_2ND_GROUP)).thenReturn(secondClass);
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
