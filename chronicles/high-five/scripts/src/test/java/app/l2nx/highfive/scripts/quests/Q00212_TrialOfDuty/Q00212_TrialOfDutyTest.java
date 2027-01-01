/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00212_TrialOfDuty;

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
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00212_TrialOfDutyTest {
    private static final String NAME = "Q00212_TrialOfDuty";
    private static final QuestCounter SKELETONS = QuestCounter.named("skeletons");
    private static final QuestCounter TREES = QuestCounter.named("trees");
    private static final int HANNAVALT = 30109;
    private static final int DUSTIN = 30116;
    private static final int WINDAWOOD = 30311;
    private static final int TANFORD = 30653;
    private static final int NIGHTHAWK = 30654;
    private static final int SILVERSHADOW = 30655;
    private static final int TALIANUS = 30656;
    private static final int HANGMAN_TREE = 20144;
    private static final int SKELETON_RAIDER = 20191;
    private static final int GHOUL = 20201;
    private static final int BREKA_OVERLORD = 20270;
    private static final int LETO_LIZARDMAN = 20577;
    private static final int HEROD = 27119;
    private static final int MARK = 2633;
    private static final int LETTER_OF_DUSTIN = 2634;
    private static final int KNIGHTS_TEAR = 2635;
    private static final int MIRROR = 2636;
    private static final int CONFESSION = 2637;
    private static final int PIECE = 2638;
    private static final int REPORT = 2639;
    private static final int LOYALTY = 2640;
    private static final int ARTICLE = 2641;
    private static final int URN = 2642;
    private static final int SKULL = 2643;
    private static final int RIBS = 2644;
    private static final int SHIN = 2645;
    private static final int SWORD = 3027;
    private static final int DIAMOND = 7562;
    private static final int ADENA = 57;

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;
    /** {@code null} until one has come. */
    private Attackable spirit;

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
            spirit = play.npc(call.getArgument(0));
            return spirit;
        });
        play = new ScriptPlay(new Q00212_TrialOfDuty(quests, bag, spawns, ScriptPlay.timers()));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "a knight: {0}, level {1}")
    @CsvSource({"false, 35, 30109-02.html", "true, 34, 30109-01.html", "true, 35, 30109-03.htm"})
    void hannavalt_shouldAskForAKnightOfLevel35(boolean knight, int level, String page) {
        when(player.isInCategory(CategoryType.KNIGHT_GROUP)).thenReturn(knight);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, HANNAVALT);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest
    @CsvSource({"KNIGHT, 45", "ELVEN_KNIGHT, 61"})
    void diamonds_shouldDependOnTheClass(PlayerClass playerClass, long diamonds) {
        when(player.isInCategory(CategoryType.KNIGHT_GROUP)).thenReturn(true);
        when(player.getLevel()).thenReturn(35);
        when(player.getPlayerClass()).thenReturn(playerClass);

        play.click(player, HANNAVALT, "quest_accept");

        assertThat(bag.content()).isEqualTo(Map.of(DIAMOND, diamonds));
        verify(bag).give(player, DIAMOND, diamonds);
        assertThat(play.pagesOf(player)).containsExactly("30109-04a.htm");
    }

    @ParameterizedTest(name = "{0} slain in vain, a draw of {1}")
    @CsvSource({"0, 0, false", "1, 9, true", "1, 10, false", "9, 89, true", "9, 90, false", "10, 99, true"})
    void herod_shouldBeLikelierWithEachSkeleton(int inVain, int draw, boolean comes) {
        startedAt(2);
        count(SKELETONS, inVain);
        when(random.nextInt(100)).thenReturn(draw);

        play.kill(player, SKELETON_RAIDER);

        assertThat(spirit != null).isEqualTo(comes);
        assertThat(counted(SKELETONS)).isEqualTo(comes ? 0 : inVain + 1);
    }

    @Test
    void herod_shouldGiveHisTear_onlyForABlowWithTheSword_andOnlyOne() {
        startedAt(2);
        callHerod();

        when(spirit.getKillingBlowWeapon()).thenReturn(1);
        play.kill(player, spirit);
        assertThat(bag.content()).isEmpty();
        when(spirit.getKillingBlowWeapon()).thenReturn(SWORD);
        play.kill(player, spirit);
        play.kill(player, spirit);

        assertThat(bag.content()).isEqualTo(Map.of(KNIGHTS_TEAR, 1L));
        assertThat(step()).isEqualTo(3);
    }

    @Test
    void herod_shouldBelongToWhoHasCalledHim_whoeverOfThePartyKills() {
        startedAt(2);
        final Player other = player(12);
        play.startQuest(other, NAME, 2);
        callHerod();
        when(spirit.getKillingBlowWeapon()).thenReturn(SWORD);

        play.kill(other, spirit);
        assertThat(bag.content()).isEmpty();

        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(other, player)))
                .when(party)
                .collectMembers(any());
        when(other.getParty()).thenReturn(party);
        play.kill(other, spirit);

        assertThat(bag.content()).isEqualTo(Map.of(KNIGHTS_TEAR, 1L));
        assertThat(step()).isEqualTo(3);
        assertThat(play.stepOf(other, NAME)).isEqualTo(2);
    }

    @Test
    void herod_shouldLeaveAfterTenMinutes() {
        startedAt(2);
        callHerod();

        play.pass(Duration.ofMinutes(10).minusSeconds(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(spirit);
    }

    @Test
    void herod_shouldStillCount_whenHeDiesInHisLastSeconds() {
        startedAt(2);
        callHerod();
        when(spirit.getKillingBlowWeapon()).thenReturn(SWORD);
        when(spirit.isDead()).thenReturn(true);

        play.pass(Duration.ofMinutes(10));
        verify(spawns, never()).despawn(any());
        play.kill(player, spirit);

        assertThat(step()).isEqualTo(3);
    }

    @Test
    void lostTearAndSword_shouldBeFoundAgain() {
        startedAt(3);

        play.talk(player, TANFORD);
        play.talk(player, TANFORD);
        assertThat(bag.content()).isEqualTo(Map.of(SWORD, 1L));
        callHerod();
        when(spirit.getKillingBlowWeapon()).thenReturn(SWORD);
        play.kill(player, spirit);
        play.talk(player, TANFORD);

        assertThat(play.pagesOf(player)).containsExactly("30653-02.html", "30653-02.html", "30653-03.html");
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(4);
    }

    @ParameterizedTest(name = "{0} slain in vain, a draw of {1}")
    @CsvSource({"3, 0, false", "4, 32, true", "4, 33, false", "6, 98, true", "6, 99, false", "7, 99, true"})
    void talianus_shouldBeLikelierWithEachTree(int inVain, int draw, boolean comes) {
        startedAt(7);
        count(TREES, inVain);
        when(random.nextInt(100)).thenReturn(draw);

        play.kill(player, HANGMAN_TREE);

        assertThat(spirit != null).isEqualTo(comes);
        assertThat(counted(TREES)).isEqualTo(comes ? 0 : inVain + 1);
        assertThat(step()).isEqualTo(comes ? 8 : 7);
    }

    @Test
    void talianus_shouldTalkOnlyToWhoHasCalledHim_andLeave() {
        startedAt(7);
        final Player other = player(12);
        play.startQuest(other, NAME, 8);
        bag.with(MIRROR, 1).with(REPORT, 1);
        callTalianus();

        play.talk(other, spirit);
        verify(spawns, never()).despawn(any());
        play.talk(player, spirit);

        assertThat(play.pagesOf(other)).containsExactly("noquest.htm");
        assertThat(play.pagesOf(player)).containsExactly("30656-01.html");
        assertThat(bag.content()).isEqualTo(Map.of(CONFESSION, 1L));
        assertThat(step()).isEqualTo(9);
        verify(spawns).despawn(spirit);
    }

    @ParameterizedTest(name = "without the item {0}")
    @ValueSource(ints = {MIRROR, REPORT})
    void talianus_shouldWaitForTheMirrorAndTheReport(int missing) {
        startedAt(7);
        bag.with(MIRROR, 1).with(REPORT, 1).takeAll(player, missing);
        callTalianus();

        play.talk(player, spirit);

        assertThat(bag.content()).hasSize(1).doesNotContainKey(CONFESSION);
        assertThat(step()).isEqualTo(8);
        verify(spawns, never()).despawn(any());
    }

    @Test
    void lostConfession_shouldBeHeardAgain_butOnlyOnce() {
        startedAt(9);
        callTalianus();
        assertThat(step()).isEqualTo(9);

        play.talk(player, spirit);
        play.talk(player, spirit);

        assertThat(play.pagesOf(player)).containsExactly("30656-01.html", "noquest.htm");
        assertThat(bag.content()).isEqualTo(Map.of(CONFESSION, 1L));
        play.talk(player, NIGHTHAWK);
        assertThat(step()).isEqualTo(10);
    }

    @Test
    void tenPieces_shouldBecomeTheReport_andTheReportTheMirror() {
        startedAt(4);
        play.talk(player, NIGHTHAWK);
        kill(GHOUL, 9);
        assertThat(bag.content()).isEqualTo(Map.of(PIECE, 9L));
        play.talk(player, NIGHTHAWK);
        assertThat(step()).isEqualTo(5);

        kill(GHOUL, 2);
        assertThat(bag.content()).isEqualTo(Map.of(REPORT, 1L));
        assertThat(step()).isEqualTo(6);
        play.talk(player, NIGHTHAWK);
        play.talk(player, NIGHTHAWK);

        assertThat(play.pagesOf(player))
                .containsExactly("30654-01.html", "30654-02.html", "30654-03.html", "30654-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(REPORT, 1L, MIRROR, 1L));
    }

    @ParameterizedTest(name = "step {0}: the monster {1}")
    @CsvSource({
        "5, 20200, 2638",
        "5, 20201, 2638",
        "11, 20577, 2641",
        "11, 20578, 2641",
        "11, 20579, 2641",
        "11, 20580, 2641",
        "11, 20581, 2641",
        "11, 20582, 2641"
    })
    void monster_shouldAlwaysGiveItsTrophy(int step, int monster, int trophy) {
        startedAt(step);

        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(trophy, 1L));
        assertThat(bag.chanceOf(trophy)).isEqualTo(1.0);
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"34, 30655-01.html, 10", "35, 30655-02.html, 11"})
    void silvershadow_shouldAskForLevel35(int level, String page, int next) {
        startedAt(10);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, SILVERSHADOW);

        assertThat(play.pagesOf(player)).containsExactly(page);
        assertThat(step()).isEqualTo(next);
    }

    @Test
    void twentyArticles_shouldBecomeTheTearOfLoyalty() {
        startedAt(11);
        kill(LETO_LIZARDMAN, 19);
        play.talk(player, SILVERSHADOW);
        assertThat(step()).isEqualTo(11);

        kill(LETO_LIZARDMAN, 2);
        assertThat(bag.content()).isEqualTo(Map.of(ARTICLE, 20L));
        assertThat(step()).isEqualTo(12);
        play.talk(player, SILVERSHADOW);
        play.talk(player, SILVERSHADOW);

        assertThat(play.pagesOf(player)).containsExactly("30655-03.html", "30655-04.html", "30655-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(LOYALTY, 1L));
    }

    @ParameterizedTest(name = "without the item {0}")
    @ValueSource(ints = {SKULL, RIBS, SHIN})
    void dustin_shouldWaitForEachOfTheBones(int missing) {
        startedAt(15);
        bag.with(SKULL, 1).with(RIBS, 1).with(SHIN, 1).takeAll(player, missing);

        play.talk(player, DUSTIN);
        assertThat(bag.content()).hasSize(2);
        play.kill(player, BREKA_OVERLORD);
        play.talk(player, DUSTIN);

        assertThat(play.pagesOf(player)).containsExactly("30116-06.html", "30116-07.html");
        assertThat(bag.content()).isEqualTo(Map.of(URN, 1L));
    }

    @Test
    void bones_shouldLeadToTheLetterForHannavalt() {
        startedAt(13);
        bag.with(LOYALTY, 1);
        play.click(player, DUSTIN, "30116-05.html");
        play.click(player, DUSTIN, "30116-05.html");
        kill(BREKA_OVERLORD, 2);
        assertThat(bag.content()).isEqualTo(Map.of(SKULL, 1L, RIBS, 1L));
        assertThat(step()).isEqualTo(14);
        kill(BREKA_OVERLORD, 2);
        assertThat(step()).isEqualTo(15);

        for (int npc : new int[] {DUSTIN, WINDAWOOD, DUSTIN}) {
            play.talk(player, npc);
            play.talk(player, npc);
        }

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30116-05.html",
                        "30116-07.html",
                        "30116-09.html",
                        "30311-01.html",
                        "30311-02.html",
                        "30116-08.html",
                        "30116-10.html");
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_DUSTIN, 1L));
        assertThat(step()).isEqualTo(18);
    }

    @Test
    void reward_shouldBePaidOnce() {
        startedAt(18);
        play.talk(player, HANNAVALT);
        assertThat(bag.content()).isEmpty();
        bag.with(LETTER_OF_DUSTIN, 1);

        play.talk(player, HANNAVALT);
        play.talk(player, HANNAVALT);

        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_DUSTIN, 1L, MARK, 1L, ADENA, 138_968L));
        verify(quests).rewardExperience(player, 762_576, 49_458);
        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "30109-05.html", "alreadycompleted.htm");
    }

    private void callHerod() {
        count(SKELETONS, 10);
        play.kill(player, SKELETON_RAIDER);
        assertThat(spirit.getId()).isEqualTo(HEROD);
    }

    private void callTalianus() {
        count(TREES, 7);
        play.kill(player, HANGMAN_TREE);
        assertThat(spirit.getId()).isEqualTo(TALIANUS);
    }

    private Player player(int handle) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        return made;
    }

    private void kill(int monster, int times) {
        for (int kill = 0; kill < times; kill++) {
            play.kill(player, monster);
        }
    }

    private void count(QuestCounter counter, int value) {
        WorldLoopExtension.runInPass(
                () -> quests.of(player, Q00212_TrialOfDuty.class).set(counter, value));
    }

    private int counted(QuestCounter counter) {
        return WorldLoopExtension.callInPass(
                () -> quests.of(player, Q00212_TrialOfDuty.class).get(counter));
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
