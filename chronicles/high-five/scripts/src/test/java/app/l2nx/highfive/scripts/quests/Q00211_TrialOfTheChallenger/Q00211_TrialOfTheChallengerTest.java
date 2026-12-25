/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00211_TrialOfTheChallenger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00211_TrialOfTheChallengerTest {
    private static final String NAME = "Q00211_TrialOfTheChallenger";
    private static final int FILAUR = 30535;
    private static final int KASH = 30644;
    private static final int MARTIAN = 30645;
    private static final int RALDO = 30646;
    private static final int CHEST = 30647;
    private static final int SHYSLASSYS = 27110;
    private static final int GORR = 27112;
    private static final int BARAHAM = 27113;
    private static final int QUEEN = 27114;
    private static final int LETTER = 2628;
    private static final int SECOND_EYE = 2630;
    private static final int SCROLL = 2631;
    private static final int KEY = 2632;
    private static final int MARK = 2627;
    private static final int DIAMOND = 7562;
    private static final int ADENA = 57;
    private static final String YES = "30644-06.htm";
    private static final String USE_THE_KEY = "30647-02.html";

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final List<Npc> called = new ArrayList<>();
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        doAnswer(call -> {
                    bag.with(call.<Integer>getArgument(1), call.<Long>getArgument(2));
                    return null;
                })
                .when(bag)
                .reward(any(), anyInt(), anyLong());
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Npc npc = play.npc(call.getArgument(0));
            called.add(npc);
            return npc;
        });
        play = new ScriptPlay(new Q00211_TrialOfTheChallenger(quests, bag, spawns, ScriptPlay.timers()));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "a warrior: {0}, level {1}")
    @CsvSource({"false, 35, 30644-02.html", "true, 34, 30644-01.html", "true, 35, 30644-03.htm"})
    void kash_shouldAskForAWarriorOfLevel35(boolean warrior, int level, String page) {
        when(player.isInCategory(CategoryType.WARRIOR_GROUP)).thenReturn(warrior);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, KASH);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void diamonds_shouldBeGivenOnce_inTheLifeOfACharacter() {
        when(player.isInCategory(CategoryType.WARRIOR_GROUP)).thenReturn(true);
        when(player.getLevel()).thenReturn(35);

        play.click(player, KASH, YES);
        play.click(player, KASH, YES);
        WorldLoopExtension.runInPass(
                () -> quests.of(player, Q00211_TrialOfTheChallenger.class).drop());
        play.click(player, KASH, YES);

        assertThat(play.pagesOf(player)).containsExactly(YES, "30644-05.htm");
        assertThat(bag.content()).isEqualTo(Map.of(DIAMOND, 61L));
    }

    @Test
    void shyslassys_shouldLeaveTheScrollTheKeyAndAChest_whichGoesAfter200Seconds() {
        startedAt(1);

        play.kill(player, SHYSLASSYS);

        assertThat(bag.content()).isEqualTo(Map.of(SCROLL, 1L, KEY, 1L));
        assertThat(step()).isEqualTo(2);
        assertThat(called).extracting(Npc::getId).containsExactly(CHEST);
        play.pass(Duration.ofSeconds(199));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(called.getFirst());
    }

    static List<Arguments> chest_shouldGiveTheTreasureOfTheDraw_onlyOnce() {
        final Map<Integer, Long> materials = Map.of(2918, 1L, 2927, 1L, 1943, 1L, 1946, 1L, 1940, 1L);
        final Map<Integer, Long> beads = Map.of(2030, 1L, 1904, 1L);
        final Map<Integer, Long> tunic = Map.of(1936, 1L);
        final Map<Integer, Long> boots = Map.of(1940, 1L);
        return List.of(
                Arguments.of(99, materials),
                Arguments.of(90, materials),
                Arguments.of(89, beads),
                Arguments.of(70, beads),
                Arguments.of(69, tunic),
                Arguments.of(40, tunic),
                Arguments.of(39, boots),
                Arguments.of(0, boots));
    }

    @ParameterizedTest(name = "a draw of {0}")
    @MethodSource
    void chest_shouldGiveTheTreasureOfTheDraw_onlyOnce(int draw, Map<Integer, Long> treasure) {
        startedAt(2);
        bag.with(KEY, 1);
        when(random.nextInt(10)).thenReturn(1);
        when(random.nextInt(100)).thenReturn(draw);

        play.click(player, CHEST, USE_THE_KEY);
        play.click(player, CHEST, USE_THE_KEY);

        assertThat(bag.content()).isEqualTo(treasure);
        assertThat(play.pagesOf(player)).containsExactly("30647-03.html", "30647-04.html");
    }

    @Test
    void chest_shouldHoldAdena_inEightOfTenCases() {
        startedAt(2);
        bag.with(KEY, 1);
        when(random.nextInt(10)).thenReturn(2);
        when(random.nextInt(1000)).thenReturn(999);

        play.click(player, CHEST, USE_THE_KEY);

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 1000L));
        assertThat(play.pagesOf(player)).containsExactly(USE_THE_KEY);
    }

    @Test
    void chest_shouldStayClosed_onceTheScrollIsHandedIn() {
        startedAt(3);
        bag.with(KEY, 1);

        play.click(player, CHEST, USE_THE_KEY);

        assertThat(bag.content()).isEqualTo(Map.of(KEY, 1L));
        assertThat(play.pagesOf(player)).containsExactly("30647-04.html");
    }

    @Test
    void trophies_shouldLeadFromKashToMartianAndToBaraham() {
        startedAt(2);
        bag.with(SCROLL, 1);

        play.talk(player, KASH);
        play.talk(player, KASH);
        assertThat(bag.content()).isEqualTo(Map.of(LETTER, 1L));
        play.click(player, MARTIAN, "30645-02.html");
        play.click(player, MARTIAN, "30645-02.html");
        assertThat(step()).isEqualTo(4);
        play.kill(player, GORR);
        assertThat(step()).isEqualTo(5);
        play.talk(player, MARTIAN);
        play.talk(player, MARTIAN);

        assertThat(step()).isEqualTo(6);
        assertThat(bag.content()).isEqualTo(Map.of(LETTER, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly("30644-08.html", "30644-09.html", "30645-02.html", "30645-04.html", "30645-05.html");
    }

    @ParameterizedTest(name = "step {0}: the monster {1} loses the item {2}")
    @CsvSource({"2, 27110, 2631", "5, 27112, 2629", "7, 27113, 2630"})
    void monster_shouldReplaceALostTrophy_butOnlyOne(int step, int monster, int trophy) {
        startedAt(step);

        play.kill(player, monster);
        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(trophy, 1L));
        assertThat(step()).isEqualTo(step);
    }

    @Test
    void raldo_shouldComeWithTheNextBaraham_toWhoHasMissedHim() {
        startedAt(6);
        play.kill(player, BARAHAM);
        play.pass(Duration.ofSeconds(99));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(called.getFirst());

        play.kill(player, BARAHAM);
        assertThat(called).extracting(Npc::getId).containsExactly(RALDO, RALDO);
        assertThat(bag.content()).isEqualTo(Map.of(SECOND_EYE, 1L));
        play.talk(player, called.getLast());
        play.click(player, called.getLast(), "30646-04.html");
        play.click(player, called.getLast(), "30646-04.html");

        assertThat(play.pagesOf(player)).containsExactly("30646-01.html", "30646-04.html");
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(8);
    }

    @Test
    void raldo_shouldComeWithTheNextQueen_andFilaurSendsThere() {
        startedAt(8);
        play.talk(player, FILAUR);
        play.talk(player, FILAUR);
        play.kill(player, QUEEN);
        play.talk(player, FILAUR);

        play.kill(player, QUEEN);

        assertThat(play.pagesOf(player)).containsExactly("30535-01.html", "30535-02.html", "30535-04.html");
        assertThat(called).extracting(Npc::getId).containsExactly(RALDO, RALDO);
        assertThat(step()).isEqualTo(10);
    }

    @Test
    void reward_shouldBePaidOnce() {
        startedAt(10);

        play.talk(player, RALDO);
        play.talk(player, RALDO);

        assertThat(bag.content()).isEqualTo(Map.of(MARK, 1L, ADENA, 194_556L));
        verify(quests).rewardExperience(player, 1_067_606, 69_242);
        assertThat(play.pagesOf(player)).containsExactly("30646-07.html", "noquest.htm");
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
