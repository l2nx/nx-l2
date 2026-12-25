/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00120_PavelsLastResearch;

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

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.casting.Casting;
import java.util.List;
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
class Q00120_PavelsLastResearchTest {
    private static final String NAME = "Q00120_PavelsLastResearch";
    private static final String QUEST_BEFORE = "Q00114_ResurrectionOfAnOldManager";
    private static final int YUMI = 32041;
    private static final int NORTH = 32042;
    private static final int EAST = 32043;
    private static final int WEST = 32044;
    private static final int BOOKSHELF = 32045;
    private static final int ATLANTA = 32046;
    private static final int WENDY = 32047;
    private static final int EARRING = 6324;
    private static final int LOCKED_REPORT = 8058;
    private static final int REPORT = 8059;
    private static final int KEY = 8060;
    private static final int FLOWER = 8290;
    private static final int HEART = 8291;
    private static final int NECKLACE = 8292;
    private static final int ADENA = 57;

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final Casting casting = mock(Casting.class);
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        doNothing().when(bag).reward(any(), anyInt(), anyLong());
        play = new ScriptPlay(new Q00120_PavelsLastResearch(quests, bag, casting));
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance().addNewQuest(new Quest(114, QUEST_BEFORE)));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"69, 32046-07.htm, false", "70, 32046-08.htm, true"})
    void atlanta_shouldSendWhoHasWokenHim_fromLevel70(int level, String answer, boolean started) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, ATLANTA);
        play.click(player, ATLANTA, "quest_accept");
        play.finishQuest(player, QUEST_BEFORE);
        play.talk(player, ATLANTA);
        play.click(player, ATLANTA, "quest_accept");

        assertThat(play.pagesOf(player)).containsExactly("32046-02.htm", "32046-02.htm", "32046-01.htm", answer);
        assertThat(WorldLoopExtension.<Boolean>callInPass(
                        () -> quests.of(player, Q00120_PavelsLastResearch.class).isStarted()))
                .isEqualTo(started);
    }

    @Test
    void flower_shouldWakeTheMemoryOfWendy() {
        startedAt(5);

        clickTwice(ATLANTA, "32046-15.html");
        assertThat(bag.content()).isEqualTo(Map.of(FLOWER, 1L));
        bag.takeAll(player, FLOWER);
        play.click(player, WENDY, "32047-10.html");
        assertThat(step()).isEqualTo(6);
        talkTwice(ATLANTA);
        assertThat(bag.content()).isEqualTo(Map.of(FLOWER, 1L));
        clickTwice(WENDY, "32047-10.html");

        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(7);
        assertThat(play.pagesOf(player))
                .containsExactly("32046-15.html", "noquest.htm", "32046-16.html", "32046-16.html", "32047-10.html");
    }

    @ParameterizedTest(name = "the answer {0}")
    @CsvSource({"32041-03.html, 3", "32041-05.html, 4"})
    void yumi_shouldRememberWhoHasToldHerOfAtlanta(String answer, int step) {
        startedAt(2);

        clickTwice(YUMI, answer);
        assertThat(step()).isEqualTo(step);
        goOnAt(7);
        play.talk(player, YUMI);
        startedAt(7);
        play.talk(player, YUMI);

        assertThat(play.pagesOf(player)).containsExactly(answer, "32041-07.html", "32041-08.html");
    }

    @ParameterizedTest(name = "the Weathermaster {0}, a wrong {4}")
    @CsvSource({
        "32042, 10, 11, wm1_1_a wm1_2_t wm1_3_l, wm1_1_t",
        "32042, 10, 11, wm1_1_a wm1_2_t wm1_3_l, wm1_2_a",
        "32042, 10, 11, wm1_1_a wm1_2_t wm1_3_l, wm1_3_u",
        "32043, 17, 18, wm2_1_w wm2_2_d wm2_3_l, wm2_1_v",
        "32043, 17, 18, wm2_1_w wm2_2_d wm2_3_l, wm2_2_l",
        "32043, 17, 18, wm2_1_w wm2_2_d wm2_3_l, wm2_3_x",
        "32044, 20, 21, wm3_1_n wm3_2_4 wm3_3_5, wm3_1_a",
        "32044, 20, 21, wm3_1_n wm3_2_4 wm3_3_5, wm3_2_10",
        "32044, 20, 21, wm3_1_n wm3_2_4 wm3_3_5, wm3_3_4"
    })
    void password_shouldNeedAllThreeKeys(int weathermaster, int step, int next, String password, String wrong) {
        startedAt(step);
        final String place = wrong.substring(0, 6);

        play.click(player, weathermaster, weathermaster + "-02.html");
        for (String key : password.split(" ")) {
            play.click(player, weathermaster, key.startsWith(place) ? wrong : key);
        }
        assertThat(step()).isEqualTo(step);
        play.click(player, weathermaster, weathermaster + "-02.html");
        for (String key : password.split(" ")) {
            play.click(player, weathermaster, key);
        }

        assertThat(step()).isEqualTo(next);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        weathermaster + "-02.html",
                        weathermaster + "-03.html",
                        weathermaster + "-04.html",
                        weathermaster + "-05.html",
                        weathermaster + "-02.html",
                        weathermaster + "-03.html",
                        weathermaster + "-04.html",
                        weathermaster + "-06.html");
    }

    @ParameterizedTest(name = "without {0}")
    @ValueSource(strings = {"32042-10.html", "32042-11.html", "32042-12.html"})
    void northWing_shouldBeSafe_whenEverythingIsChecked(String missing) {
        startedAt(11);
        play.talk(player, NORTH);
        play.click(player, NORTH, "32042-08.html");

        List.of("32042-10.html", "32042-11.html", "32042-12.html").stream()
                .filter(page -> !page.equals(missing))
                .forEach(page -> play.click(player, NORTH, page));
        play.talk(player, NORTH);
        play.click(player, NORTH, "32042-14.html");
        assertThat(step()).isEqualTo(11);
        play.click(player, NORTH, missing);
        play.click(player, NORTH, "wm1_return");
        clickTwice(NORTH, "32042-14.html");

        assertThat(step()).isEqualTo(12);
        assertThat(play.pagesOf(player))
                .startsWith("32042-06.html", "32042-08.html")
                .endsWith("32042-09.html", "noquest.htm", missing, "32042-13.html", "32042-14.html");
    }

    @ParameterizedTest(name = "without {0}")
    @ValueSource(strings = {"32043-13.html", "32043-17.html", "32043-21.html", "32043-26.html"})
    void eastWing_shouldBeSafe_whenEverythingIsChecked(String missing) {
        startedAt(18);
        play.talk(player, EAST);
        play.click(player, EAST, "32043-09.html");
        play.click(player, EAST, "32043-10.html");

        List.of("32043-13.html", "32043-17.html", "32043-21.html", "32043-26.html").stream()
                .filter(page -> !page.equals(missing))
                .forEach(page -> play.click(player, EAST, page));
        play.click(player, EAST, "wm2_return");
        play.click(player, EAST, "32043-22.html");
        assertThat(step()).isEqualTo(18);
        play.click(player, EAST, missing);
        play.click(player, EAST, "wm2_output");
        play.click(player, EAST, "wm2_return");
        clickTwice(EAST, "32043-22.html");

        assertThat(step()).isEqualTo(19);
        assertThat(play.pagesOf(player))
                .startsWith("32043-06.html", "32043-09.html", "32043-10.html")
                .endsWith("32043-11.html", "noquest.htm", missing, "32043-18.html", "32043-12.html", "32043-22.html");
    }

    @Test
    void lastStudy_shouldEnd_onlyWithItsFireUnderControl() {
        startedAt(21);

        play.click(player, WEST, "wm3_observe");
        play.click(player, WEST, "32044-11.html");
        play.click(player, WEST, "wm3_observe");
        play.click(player, WEST, "wm3_fire_of_paagrio");
        play.click(player, WEST, "wm3_observe");
        play.click(player, WEST, "wm3_control");
        play.click(player, WEST, "32044-20.html");
        assertThat(step()).isEqualTo(21);
        verify(casting, never()).cast(any(), any(), any());
        play.click(player, WEST, "32044-16.html");
        play.click(player, WEST, "wm3_control");
        play.click(player, WEST, "wm3_fire_of_paagrio");
        clickTwice(WEST, "32044-20.html");

        assertThat(step()).isEqualTo(22);
        verify(casting).cast(any(), any(), any());
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32044-09.html",
                        "32044-11.html",
                        "32044-09.html",
                        "32044-12.html",
                        "32044-10.html",
                        "32044-14.html",
                        "noquest.htm",
                        "32044-16.html",
                        "32044-15.html",
                        "32044-13.html",
                        "32044-20.html");
    }

    @Test
    void lockedBook_shouldComeFromTheShelf_andYumiHasTheKey() {
        startedAt(14);

        clickTwice(BOOKSHELF, "32045-02.html");
        verify(casting).cast(any(), any(), any());
        assertThat(bag.content()).isEqualTo(Map.of(LOCKED_REPORT, 1L));
        bag.takeAll(player, LOCKED_REPORT);
        play.click(player, YUMI, "32041-17.html");
        assertThat(step()).isEqualTo(15);
        talkTwice(BOOKSHELF);
        clickTwice(YUMI, "32041-17.html");

        assertThat(bag.content()).isEqualTo(Map.of(LOCKED_REPORT, 1L, KEY, 1L));
        assertThat(step()).isEqualTo(16);
        assertThat(play.pagesOf(player))
                .containsExactly("32045-02.html", "noquest.htm", "32045-03.html", "32045-03.html", "32041-17.html");
    }

    @Test
    void yumi_shouldTakeTheKeyBack_fromWhoHasReadTheBook() {
        startedAt(16);
        bag.with(LOCKED_REPORT, 1);

        talkTwice(YUMI);
        assertThat(bag.content()).isEqualTo(Map.of(LOCKED_REPORT, 1L, KEY, 1L));
        play.click(player, YUMI, "32041-20.html");
        play.click(player, YUMI, "32041-23.html");
        assertThat(step()).isEqualTo(16);
        bag.takeAll(player, LOCKED_REPORT);
        bag.with(REPORT, 1);
        play.talk(player, BOOKSHELF);
        play.talk(player, YUMI);
        play.click(player, YUMI, "32041-20.html");
        play.click(player, YUMI, "pavel");
        play.click(player, YUMI, "e=mc2");
        play.click(player, YUMI, "wdl");
        clickTwice(YUMI, "32041-23.html");

        assertThat(bag.content()).isEqualTo(Map.of(REPORT, 1L));
        assertThat(step()).isEqualTo(17);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32041-18.html",
                        "32041-18.html",
                        "noquest.htm",
                        "noquest.htm",
                        "32045-03.html",
                        "32041-19.html",
                        "32041-20.html",
                        "32041-21.html",
                        "32041-21.html",
                        "32041-22.html",
                        "32041-23.html");
    }

    @Test
    void heart_shouldLetWendySpeakForAtlanta() {
        startedAt(22);

        clickTwice(ATLANTA, "32046-44.html");
        assertThat(bag.content()).isEqualTo(Map.of(HEART, 1L));
        bag.takeAll(player, HEART);
        play.click(player, WENDY, "32047-27.html");
        assertThat(step()).isEqualTo(23);
        talkTwice(ATLANTA);
        assertThat(bag.content()).isEqualTo(Map.of(HEART, 1L));
        clickTwice(WENDY, "32047-27.html");
        assertThat(bag.content()).isEmpty();
        play.talk(player, WENDY);
        play.click(player, WENDY, "32047-30.html");
        play.talk(player, WENDY);
        clickTwice(WENDY, "32047-33.html");

        assertThat(bag.content()).isEqualTo(Map.of(NECKLACE, 1L));
        assertThat(step()).isEqualTo(25);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32046-44.html",
                        "noquest.htm",
                        "32046-45.html",
                        "32046-45.html",
                        "32047-27.html",
                        "32047-27.html",
                        "32047-30.html",
                        "32047-30.html",
                        "32047-33.html");
    }

    @Test
    void necklace_shouldBePaidOnce() {
        startedAt(25);

        play.click(player, YUMI, "32041-34.html");
        verify(bag, never()).reward(any(), anyInt(), anyLong());
        talkTwice(WENDY);
        assertThat(bag.content()).isEqualTo(Map.of(NECKLACE, 1L));
        clickTwice(YUMI, "32041-34.html");

        verify(bag).reward(player, EARRING, 1);
        verify(quests).rewardExperience(player, 3_447_315, 272_615);
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 783_720L));
        assertThat(WorldLoopExtension.<Boolean>callInPass(
                        () -> player.getQuestState(NAME).isCompleted()))
                .isTrue();
        assertThat(play.pagesOf(player))
                .containsExactly("noquest.htm", "32047-34.html", "32047-34.html", "32041-34.html");
    }

    @ParameterizedTest(name = "the Weathermaster {0}")
    @ValueSource(ints = {NORTH, EAST, WEST})
    void weathermaster_shouldAnswerTheSkills_ofWhoHasTheQuest(int weathermaster) {
        final Attackable npc = play.npc(weathermaster);

        play.cast(player, npc, mock(Skill.class));
        verify(casting, never()).cast(any(), any(), any());
        startedAt(1);
        play.cast(player, npc, mock(Skill.class));

        verify(casting, times(2)).cast(any(), any(), any());
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    /** Begins anew: what the quest has noted is forgotten. */
    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    /** With all that the quest has noted before. */
    private void goOnAt(int step) {
        WorldLoopExtension.runInPass(() -> player.getQuestState(NAME).setCond(step));
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
