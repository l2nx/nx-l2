/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00414_PathOfTheOrcRaider;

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
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00414_PathOfTheOrcRaiderTest {
    private static final String NAME = "Q00414_PathOfTheOrcRaider";
    private static final int KASMAN = 30501;
    private static final int KARUKIA = 30570;
    private static final int TAZEER = 31978;
    private static final int GOBLIN = 20320;
    private static final int RATMAN = 27045;
    private static final int UMBAR_ORC = 27054;
    private static final int TIMORA_ORC = 27320;
    private static final int BLOOD = 1578;
    private static final int MAP = 1579;
    private static final int TOOTH = 1580;
    private static final int UMBAR_REPORT = 1589;
    private static final int ZAKAN_REPORT = 1590;
    private static final int HEAD = 1591;
    private static final int TIMORA_HEAD = 8544;
    private static final int MARK = 1592;
    private static final int ADENA = 57;

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final List<Attackable> called = new ArrayList<>();
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        when(spawns.summonNear(anyInt(), any())).thenAnswer(call -> {
            called.add(play.npc(call.getArgument(0)));
            return called.getLast();
        });
        play = new ScriptPlay(new Q00414_PathOfTheOrcRaider(quests, bag, spawns, ScriptPlay.timers(), ai));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({
        "ORC_RAIDER, 20, 30570-02a.htm",
        "ORC_MAGE, 18, 30570-03.htm",
        "ORC_FIGHTER, 17, 30570-02.htm",
        "ORC_FIGHTER, 18, 30570-05.htm"
    })
    void karukia_shouldTestOrcFightersOfLevel18(PlayerClass type, int level, String page) {
        when(player.getPlayerClass()).thenReturn(type);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, KARUKIA);
        clickTwice(KARUKIA, "ACCEPT");

        assertThat(play.pagesOf(player)).startsWith("30570-01.htm", page);
        assertThat(bag.content()).isEqualTo(page.equals("30570-05.htm") ? Map.of(MAP, 1L) : Map.of());
    }

    @ParameterizedTest(name = "with {0} bloods a draw of {1}")
    @CsvSource({"0, 0, false", "1, 4, true", "1, 5, false", "19, 94, true", "19, 95, false", "20, 99, true"})
    void ratman_shouldComeTheSooner_theMoreBloodThereIs(int bloods, int draw, boolean comes) {
        startedAt(1);
        if (bloods > 0) {
            bag.with(BLOOD, bloods);
        }
        when(random.nextInt(100)).thenReturn(draw);

        play.kill(player, GOBLIN);

        assertThat(called).hasSize(comes ? 1 : 0);
        assertThat(bag.count(player, BLOOD)).isEqualTo(comes ? 0 : bloods + 1);
    }

    /** A rate of quest items may carry the blood past the twenty that are enough. */
    @Test
    void karukia_shouldSendAway_whoHasTheMark() {
        when(player.getPlayerClass()).thenReturn(PlayerClass.ORC_FIGHTER);
        when(player.getLevel()).thenReturn(18);
        bag.with(MARK, 1);

        play.talk(player, KARUKIA);
        play.click(player, KARUKIA, "ACCEPT");

        assertThat(play.pagesOf(player)).containsExactly("30570-01.htm", "30570-04.htm");
        assertThat(bag.content()).isEqualTo(Map.of(MARK, 1L));
    }

    @Test
    void ratman_shouldCome_alsoWithMoreBloodThanEnough() {
        startedAt(1);
        bag.with(BLOOD, 21);
        when(random.nextInt(100)).thenReturn(99);

        play.kill(player, GOBLIN);

        assertThat(called).extracting(Npc::getId).containsExactly(RATMAN);
        verify(ai).attack(called.getFirst(), player);
    }

    @Test
    void teeth_shouldBeTen_andSendBackToKarukia() {
        startedAt(1);
        for (int ratman = 0; ratman < 9; ratman++) {
            drawARatman();
            bag.with(BLOOD, 3);
            play.kill(player, called.getLast());
        }
        assertThat(bag.content()).isEqualTo(Map.of(TOOTH, 9L));
        play.talk(player, KARUKIA);
        assertThat(step()).isEqualTo(1);

        drawARatman();
        play.kill(player, called.getLast());
        play.kill(player, GOBLIN);
        play.talk(player, KARUKIA);

        assertThat(step()).isEqualTo(2);
        assertThat(bag.content()).isEqualTo(Map.of(TOOTH, 10L, MAP, 1L));
        assertThat(play.pagesOf(player)).containsExactly("30570-06.html", "30570-07.html");
    }

    @Test
    void ratman_shouldLeaveAfterTenMinutes_andComeAgain() {
        startedAt(1);
        drawARatman();

        play.pass(Duration.ofMinutes(10).minusSeconds(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(called.getFirst());
        drawARatman();
        play.kill(player, called.getLast());

        assertThat(called).hasSize(2);
        assertThat(bag.content()).isEqualTo(Map.of(TOOTH, 1L));
    }

    @Test
    void ratman_shouldStillCount_whenHeDiesInHisLastSeconds() {
        startedAt(1);
        drawARatman();
        when(called.getFirst().isDead()).thenReturn(true);

        play.pass(Duration.ofMinutes(10));
        verify(spawns, never()).despawn(any());
        play.kill(player, called.getFirst());

        assertThat(bag.content()).isEqualTo(Map.of(TOOTH, 1L));
    }

    @Test
    void ratman_shouldBelongToWhoHasDrawnHim_whoeverOfThePartyKills() {
        startedAt(1);
        final Player other = player(12);
        play.startQuest(other, NAME, 1);
        drawARatman();

        play.kill(other, called.getFirst());
        assertThat(bag.content()).isEmpty();
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(other, player)))
                .when(party)
                .collectMembers(any());
        when(other.getParty()).thenReturn(party);
        play.kill(other, called.getFirst());

        assertThat(bag.content()).isEqualTo(Map.of(TOOTH, 1L));
    }

    @ParameterizedTest(name = "the choice {0}")
    @CsvSource({"30570-07a.html", "30570-07b.html"})
    void karukia_shouldTakeTheTeeth_whenAllAreThere(String choice) {
        startedAt(2);
        bag.with(TOOTH, 9);

        play.click(player, KARUKIA, choice);
        assertThat(step()).isEqualTo(2);
        assertThat(bag.content()).isEqualTo(Map.of(TOOTH, 9L));
        drawARatman();
        play.kill(player, called.getLast());
        clickTwice(KARUKIA, choice);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", choice);
        assertThat(bag.content()).doesNotContainKey(TOOTH);
    }

    @Test
    void lostMap_shouldBeGivenAgainOnce() {
        startedAt(1);

        play.talk(player, KARUKIA);
        play.talk(player, KARUKIA);

        assertThat(bag.content()).isEqualTo(Map.of(MAP, 1L));
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"18, 591724, 34708", "19, 456128, 28010", "20, 320534, 21312", "30, 320534, 21312"})
    void kasman_shouldPayOnce_forBothHeads(int level, long experience, int sp) {
        when(player.getPlayerClass()).thenReturn(PlayerClass.ORC_FIGHTER);
        when(player.getLevel()).thenReturn(level);
        startedAt(2);
        bag.with(TOOTH, 10).with(MAP, 1);

        play.click(player, KARUKIA, "30570-07a.html");
        assertThat(bag.content()).isEqualTo(Map.of(UMBAR_REPORT, 1L, ZAKAN_REPORT, 1L));
        play.talk(player, KASMAN);
        play.kill(player, UMBAR_ORC);
        assertThat(bag.content()).isEqualTo(Map.of(UMBAR_REPORT, 1L, HEAD, 1L));
        assertThat(bag.chanceOf(HEAD)).isEqualTo(0.2);
        play.talk(player, KASMAN);
        assertThat(step()).isEqualTo(3);
        play.talk(player, KARUKIA);
        play.kill(player, UMBAR_ORC);
        assertThat(bag.content()).isEqualTo(Map.of(HEAD, 2L));
        assertThat(step()).isEqualTo(4);
        play.talk(player, KASMAN);
        // The end of the quest takes its items, which the bag of the test does not know.
        bag.takeAll(player, HEAD);
        play.talk(player, KASMAN);
        play.talk(player, KARUKIA);

        assertThat(bag.content()).isEqualTo(Map.of(MARK, 1L, ADENA, 163_800L));
        verify(quests).rewardExperience(player, experience, sp);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30570-07a.html",
                        "30501-01.html",
                        "30501-02.html",
                        "30570-08.html",
                        "30501-03.html",
                        "noquest.htm",
                        "30570-04.htm");
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"18, 295862, 17354", "19, 228064, 14005", "20, 160267, 10656", "30, 160267, 10656"})
    void tazeer_shouldPayOnce_forTheHeadOfTimora(int level, long experience, int sp) {
        when(player.getLevel()).thenReturn(level);
        startedAt(2);
        bag.with(TOOTH, 10).with(MAP, 1);

        play.click(player, KARUKIA, "30570-07b.html");
        assertThat(bag.content()).isEmpty();
        play.talk(player, KARUKIA);
        play.talk(player, TAZEER);
        play.click(player, TAZEER, "31978-04.html");
        clickTwice(TAZEER, "31978-02.html");
        play.talk(player, TAZEER);
        assertThat(step()).isEqualTo(6);
        play.kill(player, TIMORA_ORC);
        play.kill(player, TIMORA_ORC);
        assertThat(bag.content()).isEqualTo(Map.of(TIMORA_HEAD, 1L));
        assertThat(bag.chanceOf(TIMORA_HEAD)).isEqualTo(0.6);
        assertThat(step()).isEqualTo(7);
        play.talk(player, TAZEER);
        bag.takeAll(player, TIMORA_HEAD);
        play.talk(player, TAZEER);

        assertThat(bag.content()).isEqualTo(Map.of(MARK, 1L, ADENA, 81_900L));
        verify(quests).rewardExperience(player, experience, sp);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30570-07b.html",
                        "30570-07b.html",
                        "31978-01.html",
                        "31978-04.html",
                        "31978-02.html",
                        "31978-03.html",
                        "31978-05.html",
                        "noquest.htm");
    }

    @ParameterizedTest(name = "at step {0}")
    @CsvSource({"4, 30501, 30501-01.html, 27054, 1591", "7, 31978, 31978-03.html, 27320, 8544"})
    void lostHead_shouldBeTakenAgain(int step, int judge, String page, int orc, int head) {
        startedAt(step);

        play.talk(player, judge);
        play.kill(player, orc);

        assertThat(play.pagesOf(player)).containsExactly(page);
        assertThat(bag.content()).isEqualTo(Map.of(head, 1L));
        assertThat(step()).isEqualTo(step);
    }

    /** Twenty bloods bring him for certain. */
    private void drawARatman() {
        bag.with(BLOOD, 20);
        play.kill(player, GOBLIN);
    }

    private Player player(int handle) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        return made;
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
