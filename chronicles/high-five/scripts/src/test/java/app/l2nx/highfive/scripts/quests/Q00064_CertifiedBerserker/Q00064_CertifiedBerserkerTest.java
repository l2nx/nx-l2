/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00064_CertifiedBerserker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.Radar;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00064_CertifiedBerserkerTest {
    private static final String NAME = "Q00064_CertifiedBerserker";
    private static final int ENTIENS = 32200;
    private static final int ORKURUS = 32207;
    private static final int TENAIN = 32215;
    private static final int GORT = 32252;
    private static final int HARKILGAMED = 32253;
    private static final int SEEKER = 20202;
    private static final int DRONE = 20234;
    private static final int BREKA_ORC = 20267;
    private static final int SCAVENGER = 20551;
    private static final int EMISSARY = 27323;
    private static final int HEAD = 9754;
    private static final int PLATE = 9755;
    private static final int REPORT_EAST = 9756;
    private static final int REPORT_NORTH = 9757;
    private static final int LETTER = 9758;
    private static final int RECOMMENDATION = 9759;
    private static final int MARK = 9760;
    private static final int DIAMOND = 7562;
    private static final int ADENA = 57;
    private static final int LAST_DRAW_OF_A_RESCUE = 19;
    private static final int FIRST_DRAW_IN_VAIN = 20;

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final List<Attackable> called = new ArrayList<>();
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> {
            called.add(play.npc(call.getArgument(0)));
            return called.getLast();
        });
        play = new ScriptPlay(new Q00064_CertifiedBerserker(quests, bag, spawns, ScriptPlay.timers(), speech));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "{0} {1} of level {2}")
    @CsvSource({
        "ORC, TROOPER, 39, 32207-04.html",
        "KAMAEL, WARDER, 39, 32207-03.html",
        "KAMAEL, TROOPER, 38, 32207-02.html",
        "KAMAEL, TROOPER, 39, 32207-01.htm"
    })
    void orkurus_shouldAskTroopersOfLevel39(Race race, PlayerClass type, int level, String page) {
        be(race, type, level);

        play.talk(player, ORKURUS);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void diamonds_shouldNotBeGivenAgain_toWhoGivesUpAndBeginsAnew() {
        be(Race.KAMAEL, PlayerClass.TROOPER, 39);
        play.click(player, ORKURUS, "ACCEPT");
        WorldLoopExtension.runInPass(() -> player.getQuestState(NAME).exitQuest(true));

        play.click(player, ORKURUS, "ACCEPT");

        assertThat(play.pagesOf(player)).endsWith("32207-06a.htm");
        assertThat(bag.content()).isEqualTo(Map.of(DIAMOND, 48L));
    }

    @Test
    void yes_shouldGiveTheDiamondsOnce() {
        be(Race.KAMAEL, PlayerClass.TROOPER, 39);

        clickTwice(ORKURUS, "ACCEPT");

        assertThat(bag.content()).isEqualTo(Map.of(DIAMOND, 48L));
        assertThat(play.pagesOf(player)).containsExactly("32207-06.htm");
        assertThat(step()).isEqualTo(1);
    }

    /** Each link and each handover twice: the second time gives nothing. */
    @Test
    void mission_shouldLeadToHarkilgamed_andBack() {
        startedAt(1);

        play.talk(player, TENAIN);
        clickTwice(TENAIN, "32215-02.html");
        kill(BREKA_ORC, 19);
        play.talk(player, TENAIN);
        assertThat(step()).isEqualTo(2);
        kill(BREKA_ORC, 2);
        assertThat(bag.content()).isEqualTo(Map.of(HEAD, 20L));
        assertThat(step()).isEqualTo(3);
        talkTwice(TENAIN);
        assertThat(bag.content()).isEmpty();
        play.talk(player, GORT);
        clickTwice(GORT, "32252-02.html");
        play.talk(player, GORT);
        kill(SCAVENGER, 2);
        assertHeldAt(6, PLATE);
        talkTwice(GORT);
        play.talk(player, TENAIN);
        play.click(player, TENAIN, "32215-07.html");
        play.click(player, TENAIN, "32215-08.html");
        play.click(player, TENAIN, "32215-09.html");
        clickTwice(TENAIN, "32215-10.html");
        assertThat(bag.content()).isEmpty();
        talkTwice(ENTIENS);
        kill(SEEKER, 2);
        assertHeldAt(9, REPORT_EAST);
        play.talk(player, ENTIENS);
        kill(DRONE, 2);
        assertThat(step()).isEqualTo(10);
        assertThat(bag.content()).isEqualTo(Map.of(REPORT_EAST, 1L, REPORT_NORTH, 1L));
        talkTwice(ENTIENS);
        assertThat(bag.content()).isEmpty();
        talkTwice(TENAIN);
        play.kill(player, EMISSARY);
        final Npc harkilgamed = called.getFirst();
        play.talk(player, harkilgamed);
        play.click(player, harkilgamed, "32253-02.html");
        play.click(player, harkilgamed, "32253-02.html");
        play.talk(player, harkilgamed);
        assertHeldAt(13, LETTER);
        play.talk(player, TENAIN);
        clickTwice(TENAIN, "32215-15.html");
        assertHeldAt(14, RECOMMENDATION);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32215-01.html",
                        "32215-02.html",
                        "32215-03.html",
                        "32215-04.html",
                        "32215-05.html",
                        "32252-01.html",
                        "32252-02.html",
                        "32252-03.html",
                        "32252-04.html",
                        "32252-05.html",
                        "32215-06.html",
                        "32215-07.html",
                        "32215-08.html",
                        "32215-09.html",
                        "32215-10.html",
                        "32200-01.html",
                        "32200-02.html",
                        "32200-02.html",
                        "32200-03.html",
                        "32200-04.html",
                        "32215-12.html",
                        "32215-13.html",
                        "32253-01.html",
                        "32253-02.html",
                        "32253-03.html",
                        "32215-14.html",
                        "32215-15.html");
    }

    @ParameterizedTest(name = "the monster {1} at step {0}")
    @CsvSource({
        "2, 20267, 9754, 1.0",
        "2, 20268, 9754, 1.0",
        "2, 20269, 9754, 1.0",
        "2, 20270, 9754, 1.0",
        "2, 20271, 9754, 1.0",
        "5, 20551, 9755, 0.2",
        "9, 20202, 9756, 0.2",
        "9, 20234, 9757, 0.2"
    })
    void monster_shouldGiveItsTrophy_withItsChance(int step, int monster, int trophy, double chance) {
        startedAt(step);

        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(trophy, 1L));
        assertThat(bag.chanceOf(trophy)).isEqualTo(chance);
    }

    @ParameterizedTest(name = "without {2}")
    @CsvSource({"3, 20267, 9754", "6, 20551, 9755", "10, 20202, 9756", "10, 20234, 9757"})
    void lostTrophy_shouldBeFoundAgain(int step, int monster, int trophy) {
        startedAt(step);

        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(trophy, 1L));
        assertThat(step()).isEqualTo(step);
    }

    @ParameterizedTest(name = "without {0}")
    @CsvSource({"9756, 20202", "9757, 20234"})
    void entiens_shouldWaitForBothReports(int missing, int monster) {
        startedAt(10);
        bag.with(REPORT_EAST, 1).with(REPORT_NORTH, 1).takeAll(player, missing);

        play.talk(player, ENTIENS);
        play.kill(player, monster);
        play.talk(player, ENTIENS);

        assertThat(play.pagesOf(player)).containsExactly("32200-02.html", "32200-03.html");
        assertThat(step()).isEqualTo(11);
    }

    @Test
    void entiens_shouldMarkBothHuntingGrounds() {
        startedAt(8);

        try (MockedStatic<Radar> radar = mockStatic(Radar.class)) {
            play.talk(player, ENTIENS);

            radar.verify(() -> Radar.mark(player, 27_956, 106_003, -3_831));
            radar.verify(() -> Radar.mark(player, 50_568, 152_408, -2_656));
        }
    }

    @ParameterizedTest(name = "a draw of {0}")
    @CsvSource({LAST_DRAW_OF_A_RESCUE + ", 1", FIRST_DRAW_IN_VAIN + ", 0"})
    void emissary_shouldHoldHarkilgamed_inAFifthOfTheCases(int draw, int expected) {
        startedAt(12);
        when(random.nextInt(100)).thenReturn(draw);

        play.kill(player, EMISSARY);

        assertThat(called).hasSize(expected);
    }

    @Test
    void harkilgamed_shouldThankForAMinute_andTheHuntGoesOn() {
        startedAt(12);
        play.kill(player, EMISSARY);
        final Npc harkilgamed = called.getFirst();

        assertThat(harkilgamed.getId()).isEqualTo(HARKILGAMED);
        verify(speech).say(harkilgamed, NpcStringId.S1_DID_YOU_COME_TO_HELP_ME, "Visible");
        verify(quests).playMilestone(player);
        play.pass(Duration.ofSeconds(59));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(harkilgamed);
        play.kill(player, EMISSARY);
        play.click(player, called.getLast(), "32253-02.html");

        assertThat(called).hasSize(2);
        assertHeldAt(13, LETTER);
    }

    @Test
    void harkilgamed_shouldTalkOnlyToWhoHasSavedHim() {
        startedAt(12);
        play.kill(player, EMISSARY);
        final Player other = player(12);
        play.startQuest(other, NAME, 12);
        final Player back = player(11);
        play.startQuest(back, NAME, 12);

        play.talk(other, called.getFirst());
        play.click(other, called.getFirst(), "32253-02.html");
        assertThat(bag.content()).isEmpty();
        play.talk(back, called.getFirst());

        assertThat(play.pagesOf(other)).containsExactly("noquest.htm", "noquest.htm");
        assertThat(play.stepOf(other, NAME)).isEqualTo(12);
        assertThat(play.pagesOf(back)).containsExactly("32253-01.html");
    }

    @Test
    void orkurus_shouldPayOnce() {
        startedAt(14);

        talkTwice(TENAIN);
        assertHeldAt(14, RECOMMENDATION);
        play.talk(player, ORKURUS);
        play.click(player, ORKURUS, "32207-10.html");
        // The end of the quest takes its items, which the bag of the test does not know.
        bag.takeAll(player, RECOMMENDATION);
        clickTwice(ORKURUS, "32207-11.html");
        play.talk(player, ORKURUS);

        assertThat(bag.content()).isEqualTo(Map.of(MARK, 1L, ADENA, 63_104L));
        verify(quests).rewardExperience(player, 349_006, 23_948);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32215-16.html",
                        "32215-16.html",
                        "32207-09.html",
                        "32207-10.html",
                        "32207-11.html",
                        "32207-05.html");
    }

    private void assertHeldAt(int step, int item) {
        assertThat(bag.content()).isEqualTo(Map.of(item, 1L));
        assertThat(step()).isEqualTo(step);
    }

    private void be(Race race, PlayerClass type, int level) {
        when(player.getRace()).thenReturn(race);
        when(player.getPlayerClass()).thenReturn(type);
        when(player.getLevel()).thenReturn(level);
    }

    private Player player(int handle) {
        final Player made = play.player();
        final PlayerAppearance appearance = mock(PlayerAppearance.class);
        when(appearance.getVisibleName()).thenReturn("Visible");
        when(made.getObjectId()).thenReturn(handle);
        when(made.getAppearance()).thenReturn(appearance);
        WorldLoopExtension.runInPass(() -> Lives.begin(made));
        return made;
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private void kill(int monster, int times) {
        for (int kill = 0; kill < times; kill++) {
            play.kill(player, monster);
        }
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
