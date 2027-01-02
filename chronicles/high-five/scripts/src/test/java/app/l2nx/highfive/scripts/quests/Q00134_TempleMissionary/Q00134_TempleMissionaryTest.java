/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00134_TempleMissionary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00134_TempleMissionaryTest {
    private static final String NAME = "Q00134_TempleMissionary";
    private static final int GLYVKA = 30067;
    private static final int ROUKE = 31418;
    private static final int MARSH_STAKATO = 20157;
    private static final int TRAITOR = 27339;
    private static final int FRAGMENT = 10335;
    private static final int TOOL = 10336;
    private static final int RESEARCH = 10337;
    private static final int ROUKES_REPORT = 10338;
    private static final int BADGE = 10339;
    private static final int ADENA = 57;

    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final List<Attackable> traitors = new ArrayList<>();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Attackable traitor = play.npc(call.getArgument(0));
            Lives.begin(traitor);
            traitors.add(traitor);
            return traitor;
        });
        play = new ScriptPlay(new Q00134_TempleMissionary(quests, bag, spawns, ScriptPlay.timers()));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"34, 30067-02.htm", "35, 30067-01.htm"})
    void glyvka_shouldAsk_fromLevel35(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, GLYVKA);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void mission_shouldBeReadPageByPage_untilTheHunt() {
        when(player.getLevel()).thenReturn(35);

        play.click(player, GLYVKA, "30067-03.htm");
        play.talk(player, GLYVKA);
        play.click(player, GLYVKA, "30067-05.html");
        play.click(player, GLYVKA, "30067-06.html");
        play.talk(player, GLYVKA);
        play.talk(player, ROUKE);
        clickTwice(ROUKE, "31418-03.html");
        play.talk(player, ROUKE);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30067-03.htm",
                        "30067-04.html",
                        "30067-05.html",
                        "30067-06.html",
                        "30067-07.html",
                        "31418-02.html",
                        "31418-03.html",
                        "31418-04.html");
        assertThat(step()).isEqualTo(3);
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({"20157, 0.78", "20229, 0.75", "20230, 0.86", "20231, 0.83", "20232, 0.81", "20233, 0.95", "20234, 0.96"
    })
    void monster_shouldGiveAFragment_withItsChance(int monster, double chance) {
        startedAt(3);

        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(FRAGMENT, 1L));
        assertThat(bag.chanceOf(FRAGMENT)).isEqualTo(chance);
        verify(spawns, never()).spawn(anyInt(), any());
    }

    @Test
    void monster_shouldGiveNothing_toAStranger_norAfterTheQuest() {
        play.kill(player, MARSH_STAKATO);
        play.finishQuest(player, NAME);
        play.kill(player, MARSH_STAKATO);

        assertThat(bag.content()).isEmpty();
    }

    @ParameterizedTest(name = "{0} fragments at the step {4}")
    @CsvSource({
        "9, 0, 9, 31418-04.html, 3",
        "10, 1, 0, 31418-05.html, 3",
        "25, 2, 5, 31418-05.html, 3",
        "25, 2, 5, 31418-05.html, 4"
    })
    void rouke_shouldAssembleTools_ofTenFragmentsEach(int fragments, long tools, long rest, String page, int step) {
        startedAt(step);
        bag.with(FRAGMENT, fragments);

        play.talk(player, ROUKE);
        play.talk(player, ROUKE);

        assertThat(bag.count(player, TOOL)).isEqualTo(tools);
        assertThat(bag.count(player, FRAGMENT)).isEqualTo(rest);
        assertThat(play.pagesOf(player)).containsExactly(page, "31418-04.html");
    }

    @ParameterizedTest(name = "a draw of {0}")
    @CsvSource({"0, 0", "1, 1", "99, 1"})
    void tool_shouldBreak_andLureATraitor_inAllButOneOfAHundred(int draw, int lured) {
        startedAt(3);
        bag.with(TOOL, 2);
        final Attackable stakato = play.npc(MARSH_STAKATO);
        when(stakato.getX()).thenReturn(100);
        when(stakato.getY()).thenReturn(200);
        when(stakato.getZ()).thenReturn(300);
        when(stakato.getHeading()).thenReturn(400);

        whenDrawn(draw, () -> play.kill(player, stakato));

        assertThat(bag.content()).isEqualTo(Map.of(TOOL, 1L));
        verify(spawns, times(lured)).spawn(TRAITOR, new Location(120, 220, 300, 400));
    }

    @Test
    void thirdReport_shouldEndTheHunt() {
        startedAt(3);
        bag.with(RESEARCH, 1);

        play.kill(player, lureATraitor());
        assertThat(step()).isEqualTo(3);
        play.kill(player, lureATraitor());

        assertThat(bag.content()).isEqualTo(Map.of(RESEARCH, 3L));
        assertThat(bag.chanceOf(RESEARCH)).isEqualTo(1);
        assertThat(step()).isEqualTo(4);
    }

    @Test
    void traitor_shouldBelongToWhoLuredIt_whoeverOfThePartyKills() {
        final Player other = player(12);
        startedAt(3);
        play.startQuest(other, NAME, 3);
        final Attackable traitor = lureATraitor();

        play.kill(other, traitor);
        assertThat(bag.content()).isEmpty();
        gather(other, player);
        play.kill(other, traitor);

        assertThat(bag.content()).isEqualTo(Map.of(RESEARCH, 1L));
        verify(bag).collect(player, traitor, RESEARCH, 1, 3);
        verify(bag, never()).collect(other, traitor, RESEARCH, 1, 3);
    }

    @Test
    void traitor_shouldLeave_afterAMinute() {
        startedAt(3);
        final Attackable traitor = lureATraitor();

        play.pass(Duration.ofMinutes(1).minusSeconds(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(traitor);
    }

    @Test
    void traitor_shouldStillCount_whenItDiesInItsLastSeconds() {
        startedAt(3);
        final Attackable traitor = lureATraitor();
        when(traitor.isDead()).thenReturn(true);

        play.pass(Duration.ofMinutes(1));
        play.kill(player, traitor);

        verify(spawns, never()).despawn(any());
        assertThat(bag.content()).isEqualTo(Map.of(RESEARCH, 1L));
    }

    @Test
    void trophies_shouldGoToThePartyMember_whoStillNeedsReports() {
        final Player killer = player(12);
        play.startQuest(killer, NAME, 3);
        startedAt(3);
        gather(killer, player);
        doReturn(3L).when(bag).count(killer, RESEARCH);

        for (int kill = 0; kill < 20; kill++) {
            play.kill(killer, MARSH_STAKATO);
        }

        assertThat(bag.content()).isEqualTo(Map.of(FRAGMENT, 20L));
        verify(bag, never()).take(killer, TOOL, 1);
        verify(bag, times(20)).take(player, TOOL, 1);
    }

    @Test
    void lostReport_shouldBeWonAgain_untilTheResearchIsHandedIn() {
        startedAt(4);
        bag.with(RESEARCH, 2).with(TOOL, 1).with(FRAGMENT, 4);

        play.talk(player, ROUKE);
        play.click(player, ROUKE, "31418-08.html");
        assertThat(step()).isEqualTo(4);
        play.kill(player, lureATraitor());
        assertThat(bag.count(player, RESEARCH)).isEqualTo(3);
        play.talk(player, ROUKE);
        play.talk(player, ROUKE);
        play.kill(player, MARSH_STAKATO);
        play.kill(player, traitors.getFirst());

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player))
                .containsExactly("31418-04.html", "noquest.htm", "31418-06.html", "31418-07.html");
    }

    @Test
    void roukesReport_shouldReachGlyvkaOnce_andBeGivenAgainWhenLost() {
        startedAt(4);
        bag.with(RESEARCH, 3);

        play.talk(player, ROUKE);
        play.click(player, ROUKE, "31418-07.html");
        clickTwice(ROUKE, "31418-08.html");
        assertThat(bag.content()).isEqualTo(Map.of(ROUKES_REPORT, 1L));
        assertThat(step()).isEqualTo(5);
        bag.takeAll(player, ROUKES_REPORT);
        play.talk(player, GLYVKA);
        play.click(player, GLYVKA, "30067-10.html");
        assertThat(bag.content()).isEmpty();
        play.talk(player, ROUKE);
        play.talk(player, ROUKE);
        assertThat(bag.content()).isEqualTo(Map.of(ROUKES_REPORT, 1L));
        play.talk(player, GLYVKA);
        play.talk(player, GLYVKA);
        play.talk(player, ROUKE);

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "31418-06.html",
                        "31418-07.html",
                        "31418-08.html",
                        "30067-07.html",
                        "noquest.htm",
                        "31418-09.html",
                        "31418-09.html",
                        "30067-08.html",
                        "30067-09.html",
                        "31418-09.html");
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"40, 1", "41, 0", "60, 0"})
    void glyvka_shouldPayOnce_withExperienceUpToLevel40(int level, int experience) {
        when(player.getLevel()).thenReturn(level);
        startedAt(5);
        bag.with(ROUKES_REPORT, 1);

        play.talk(player, GLYVKA);
        play.click(player, GLYVKA, "30067-09.html");
        clickTwice(GLYVKA, "30067-10.html");
        play.talk(player, GLYVKA);

        assertThat(bag.content()).isEqualTo(Map.of(BADGE, 1L, ADENA, 15_100L));
        verify(quests, times(experience)).rewardExperience(player, 30_000, 2_000);
        verify(quests, times(experience)).rewardExperience(any(), anyLong(), anyInt());
        assertThat(play.pagesOf(player))
                .containsExactly("30067-08.html", "30067-09.html", "30067-10.html", "alreadycompleted.htm");
    }

    @Test
    void givingUp_shouldLeaveTheOfferOpen_andForgetWhatWasHandedIn() {
        when(player.getLevel()).thenReturn(35);
        startedAt(4);
        bag.with(RESEARCH, 3);
        play.talk(player, ROUKE);
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).drop());

        play.talk(player, GLYVKA);
        play.click(player, GLYVKA, "30067-03.htm");
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).advanceQuietlyTo(4));
        play.talk(player, ROUKE);

        assertThat(play.pagesOf(player))
                .containsExactly("31418-06.html", "30067-01.htm", "30067-03.htm", "31418-04.html");
    }

    /** Leaves the bag as it was. */
    private Attackable lureATraitor() {
        bag.with(TOOL, 1);
        whenDrawn(99, () -> play.kill(player, MARSH_STAKATO));
        return traitors.getLast();
    }

    private void whenDrawn(int draw, Runnable action) {
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(100)).thenReturn(draw);
        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            action.run();
        }
    }

    private static void gather(Player killer, Player member) {
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, member)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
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
