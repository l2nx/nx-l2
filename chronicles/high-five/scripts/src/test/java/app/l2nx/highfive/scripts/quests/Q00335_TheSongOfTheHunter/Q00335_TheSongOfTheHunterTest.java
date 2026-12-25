/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00335_TheSongOfTheHunter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.entity.item.Weapon;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.message.view.SoundPlayed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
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
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.stubbing.OngoingStubbing;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00335_TheSongOfTheHunterTest {
    private static final String NAME = "Q00335_TheSongOfTheHunter";
    private static final String LIST = "30745-16.html";
    private static final Pattern LINK =
            Pattern.compile("bypass -h Script Q00335_TheSongOfTheHunter ([^\"]+)\">([^<]*)</a><br>");
    private static final int GREY = 30744;
    private static final int TOR = 30745;
    private static final int CYBELLIN = 30746;

    private static final int ADENA = 57;
    private static final int DAGGER = 3471;
    private static final int LICENSE_1 = 3692;
    private static final int LICENSE_2 = 3693;
    private static final int PIN = 3694;
    private static final int INSTRUCTIONS_1 = 3695;
    private static final int INSTRUCTIONS_2 = 3696;
    private static final int REQUEST_OF_CYBELLIN = 3697;
    private static final int CRYSTAL_1 = 3698;
    private static final int CRYSTAL_10 = 3707;
    private static final int BROKEN_CRYSTAL = 3708;
    private static final int BASILISK_SCALE = 3709;
    private static final int KARUT_WEED = 3710;
    private static final int HAKAS_HEAD = 3711;
    private static final int JAKAS_HEAD = 3712;
    private static final int MARKAS_HEAD = 3713;
    private static final int TEMPEST_REQUEST = 3754;
    private static final int TEMPEST_SHARD = 3796;
    private static final int OKUN_REQUEST = 3760;
    private static final int OKUNS_HEAD = 3802;

    private static final int GUARDIAN_BASILISK = 20550;
    private static final int BREKA_ORC_WARRIOR = 20271;
    private static final int TARLK_BUGBEAR_WARRIOR = 20571;
    private static final int LETO_LIZARDMAN_SOLDIER = 20579;
    private static final int TIMAK_ORC_OVERLORD = 20588;
    private static final int FLINE = 20589;
    private static final int GREMLIN_FILCHER = 27149;

    /** Each does one task of the first test. */
    private static final List<Map<Integer, Integer>> TASKS_OF_TEST_1 = List.of(
            Map.of(BASILISK_SCALE, 40),
            Map.of(KARUT_WEED, 20),
            Map.of(HAKAS_HEAD, 1, JAKAS_HEAD, 1, MARKAS_HEAD, 1),
            Map.of(3714, 1),
            Map.of(3715, 20),
            Map.of(3716, 30));

    private static final List<Map<Integer, Integer>> TASKS_OF_TEST_2 = List.of(
            Map.of(3717, 20),
            Map.of(3718, 20),
            Map.of(3719, 30),
            Map.of(3720, 20),
            Map.of(3721, 20),
            Map.of(3722, 1, 3723, 1, 3724, 1, 3725, 1, 3726, 1));

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = spy(new Bag());
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final List<Attackable> leaders = new ArrayList<>();
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() throws IOException {
        draw(99);
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        when(spawns.spawn(anyInt(), any(), anyInt(), anyBoolean(), anyBoolean()))
                .thenAnswer(call -> {
                    final Attackable leader = play.npc(call.getArgument(0));
                    Lives.begin(leader);
                    leaders.add(leader);
                    return leader;
                });
        play = new ScriptPlay(new Q00335_TheSongOfTheHunter(new Quests(), bag, spawns, speech, ScriptPlay.timers()));
        play.write(LIST, Files.readString(Path.of("data/scripts/quests", NAME, LIST)));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"34, 30744-01.htm, 30744-01.htm, 0", "35, 30744-02.htm, 30744-03.htm, 1"})
    void grey_shouldTestHunters_fromLevel35(int level, String offer, String answer, long instructions) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, GREY);
        clickTwice(GREY, "30744-03.htm");

        assertThat(bag.count(player, INSTRUCTIONS_1)).isEqualTo(instructions);
        assertThat(play.pagesOf(player)).startsWith(offer, answer);
    }

    @ParameterizedTest(name = "at the step {0} the page {2}")
    @CsvSource({
        "1, 30744, 30744-04.html",
        "1, 30744, 30744-04a.html",
        "1, 30744, 30744-04b.html",
        "1, 30744, 30744-04c.html",
        "1, 30744, 30744-04d.html",
        "1, 30744, 30744-04e.html",
        "1, 30744, 30744-04f.html",
        "2, 30744, 30744-07.html",
        "2, 30744, 30744-07a.html",
        "2, 30744, 30744-07b.html",
        "2, 30744, 30744-08.html",
        "2, 30744, 30744-08a.html",
        "2, 30744, 30744-10.html",
        "2, 30744, 30744-10a.html",
        "2, 30744, 30744-10b.html",
        "2, 30744, 30744-10c.html",
        "2, 30744, 30744-10d.html",
        "2, 30744, 30744-10e.html",
        "2, 30744, 30744-10f.html",
        "2, 30744, 30744-15.html",
        "2, 30744, 30744-18.html",
        "3, 30744, 30744-14.html",
        "3, 30744, 30744-14a.html",
        "3, 30744, 30744-15.html",
        "3, 30744, 30744-18.html",
        "2, 30745, 30745-02.html",
        "3, 30745, 30745-04.html",
        "2, 30745, 30745-05a.html",
        "3, 30745, 30745-05a.html",
        "2, 30745, 30745-05c.html",
        "3, 30745, 30745-05c.html",
        "2, 30745, 30745-09.html",
        "3, 30745, 30745-09.html",
        "2, 30746, 30746-03a.html",
        "3, 30746, 30746-03a.html",
        "2, 30746, 30746-07.html",
        "3, 30746, 30746-07.html"
    })
    void link_shouldOpenItsPage(int step, int npc, String page) {
        started(step);

        play.click(player, npc, page);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the trophy {0}")
    @ValueSource(ints = {3709, 3710, 3711, 3712, 3713, 3714, 3715, 3716})
    void grey_shouldLicenseTheFirstCircle_forThreeTasks(int last) {
        started(1);
        bag.with(INSTRUCTIONS_1, 1);
        doThreeTasks(TASKS_OF_TEST_1, last);
        bag.take(player, last, 1);
        final Map<Integer, Long> held = bag.content();

        play.talk(player, GREY);
        assertThat(bag.content()).isEqualTo(held);
        assertThat(step()).isEqualTo(1);
        bag.with(last, 1);
        play.talk(player, GREY);
        play.talk(player, GREY);

        assertThat(bag.content()).isEqualTo(Map.of(LICENSE_1, 1L));
        assertThat(step()).isEqualTo(2);
        assertThat(play.pagesOf(player)).containsExactly("30744-05.html", "30744-06.html", "30744-07.html");
    }

    @ParameterizedTest(name = "the trophy {0}")
    @ValueSource(ints = {3717, 3718, 3719, 3720, 3721, 3722, 3723, 3724, 3725, 3726})
    void grey_shouldLicenseTheSecondCircle_forThreeTasks(int last) {
        started(2);
        when(player.getLevel()).thenReturn(45);
        bag.with(LICENSE_1, 1).with(INSTRUCTIONS_2, 1);
        doThreeTasks(TASKS_OF_TEST_2, last);
        bag.take(player, last, 1);
        final Map<Integer, Long> held = bag.content();

        play.talk(player, GREY);
        assertThat(bag.content()).isEqualTo(held);
        assertThat(step()).isEqualTo(2);
        bag.with(last, 1);
        play.talk(player, GREY);
        play.talk(player, GREY);

        assertThat(bag.content()).isEqualTo(Map.of(LICENSE_2, 1L));
        assertThat(step()).isEqualTo(3);
        assertThat(play.pagesOf(player)).containsExactly("30744-11.html", "30744-12.html", "30744-14.html");
    }

    @Test
    void grey_shouldTakeEverythingOfTheTest_whenMoreWasDone() {
        started(1);
        TASKS_OF_TEST_1.forEach(task -> task.forEach((trophy, count) -> bag.with(trophy, count)));

        play.talk(player, GREY);

        assertThat(bag.content()).isEqualTo(Map.of(LICENSE_1, 1L));
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"44, 30744-07.html, noquest.htm, 0", "45, 30744-08.html, 30744-09.html, 1"})
    void secondTest_shouldBegin_fromLevel45(int level, String page, String answer, long instructions) {
        started(2);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, GREY);
        clickTwice(GREY, "30744-09.html");

        assertThat(bag.count(player, INSTRUCTIONS_2)).isEqualTo(instructions);
        assertThat(play.pagesOf(player)).containsExactly(page, answer, "noquest.htm");
    }

    /** Who still has a request takes no test, and who takes the test gets no request. */
    @Test
    void secondTest_shouldNotGoWithARequest() {
        started(2);
        when(player.getLevel()).thenReturn(45);
        drawTheList(0, 1, 2, 3, 4);
        play.click(player, TOR, "LIST_1");
        play.click(player, TOR, "REQUEST_1");
        play.click(player, GREY, "30744-09.html");
        assertThat(bag.has(player, INSTRUCTIONS_2)).isFalse();
        play.click(player, TOR, "30745-05b.html");
        play.click(player, GREY, "30744-09.html");
        play.talk(player, TOR);
        play.click(player, TOR, "30745-02.html");
        play.click(player, TOR, "LIST_1");
        play.click(player, TOR, "REQUEST_1");

        assertThat(bag.content()).isEqualTo(Map.of(LICENSE_1, 1L, INSTRUCTIONS_2, 1L));
        assertThat(play.pagesOf(player).subList(1, 9))
                .containsExactly(
                        "30745-10a.html",
                        "30744-09a.html",
                        "30745-05b.html",
                        "30744-09.html",
                        "30745-03a.html",
                        "30745-03.html",
                        "30745-03.html",
                        "noquest.htm");
    }

    @ParameterizedTest(name = "the monster {0} with the paper {2}")
    @CsvSource({
        "20269, 2, 3741, 3783, 1, 50, 0.93",
        "20271, 2, 3741, 3783, 1, 50, 1.0",
        "20550, 1, 3695, 3709, 1, 40, 0.9",
        "20550, 2, 3732, 3774, 1, 100, 1.0",
        "20552, 2, 3733, 3775, 1, 50, 1.0",
        "20553, 2, 3734, 3776, 1, 30, 0.63",
        "20554, 2, 3735, 3777, 2, 100, 1.0",
        "20555, 1, 3695, 3716, 1, 30, 0.84",
        "20556, 2, 3730, 3772, 1, 30, 0.6",
        "20557, 2, 3731, 3773, 1, 40, 0.9",
        "20558, 3, 3748, 3790, 1, 40, 0.77",
        "20560, 2, 3696, 3718, 1, 20, 0.6",
        "20560, 3, 3749, 3791, 1, 40, 0.76",
        "20561, 2, 3696, 3718, 1, 20, 0.6",
        "20561, 3, 3749, 3791, 1, 40, 0.85",
        "20562, 2, 3745, 3787, 1, 30, 0.6",
        "20563, 1, 3695, 3715, 1, 20, 0.6",
        "20565, 2, 3729, 3771, 1, 50, 1.0",
        "20565, 1, 3695, 3715, 1, 20, 0.62",
        "20567, 2, 3740, 3782, 1, 50, 0.6",
        "20571, 3, 3759, 3801, 1, 30, 0.73",
        "20578, 2, 3727, 3769, 1, 40, 0.9",
        "20579, 2, 3727, 3769, 1, 40, 0.93",
        "20581, 1, 3695, 3710, 1, 20, 0.6",
        "20582, 1, 3695, 3710, 1, 20, 0.6",
        "20586, 2, 3728, 3770, 1, 50, 0.95",
        "20586, 2, 3696, 3717, 1, 20, 0.6",
        "20588, 2, 3728, 3770, 1, 50, 1.0",
        "20589, 3, 3754, 3796, 1, 40, 0.59",
        "20590, 3, 3755, 3797, 1, 40, 0.61",
        "20591, 2, 3696, 3719, 1, 30, 0.85",
        "20592, 3, 3756, 3798, 1, 40, 0.9",
        "20593, 3, 3764, 3806, 1, 20, 0.78",
        "20594, 3, 3757, 3799, 1, 40, 0.74",
        "20597, 2, 3696, 3719, 1, 30, 0.85",
        "20598, 3, 3756, 3798, 1, 40, 1.0",
        "20599, 3, 3764, 3806, 1, 20, 0.96",
        "20600, 2, 3737, 3779, 1, 30, 0.6",
        "20601, 2, 3738, 3780, 1, 40, 0.72",
        "20602, 2, 3738, 3780, 1, 40, 0.9",
        "20603, 2, 3744, 3786, 1, 30, 0.6",
        "20631, 2, 3736, 3778, 1, 50, 1.0",
        "20632, 2, 3736, 3778, 1, 50, 0.93",
        "20633, 3, 3750, 3792, 1, 50, 0.63",
        "20634, 3, 3750, 3792, 1, 50, 0.99",
        "20639, 3, 3762, 3804, 1, 40, 0.96",
        "20641, 3, 3751, 3793, 1, 40, 0.98",
        "20642, 3, 3751, 3793, 1, 40, 0.98",
        "20643, 3, 3751, 3793, 1, 40, 1.0",
        "20659, 3, 3766, 3808, 1, 20, 0.83",
        "20660, 2, 3696, 3721, 1, 20, 0.6",
        "20661, 3, 3752, 3794, 1, 20, 0.6",
        "20662, 3, 3752, 3794, 1, 20, 0.62",
        "20664, 3, 3763, 3805, 1, 20, 0.87",
        "20667, 3, 3753, 3795, 1, 30, 1.0",
        "20675, 2, 3696, 3720, 1, 20, 0.6",
        "20676, 3, 3768, 3810, 1, 10, 0.74",
        "20682, 3, 3758, 3800, 1, 30, 0.8",
        "20683, 3, 3758, 3800, 1, 30, 0.95",
        "20684, 3, 3758, 3800, 1, 30, 1.0"
    })
    void monster_shouldGiveItsTrophy_withItsChance(
            int monster, int step, int paper, int trophy, int count, int needed, double chance) {
        started(step);
        if (step > 1) {
            play.kill(player, monster);
            assertThat(bag.has(player, trophy)).isFalse();
        }
        bag.with(paper, 1);
        final Map<Integer, Long> held = bag.content();

        play.kill(player, monster);

        assertThat(bag.count(player, trophy)).isEqualTo(count);
        assertThat(bag.content()).hasSize(held.size() + 1);
        assertThat(bag.chanceOf(trophy)).isEqualTo(chance);
        bag.with(trophy, needed - count - 1);
        play.kill(player, monster);
        play.kill(player, monster);
        assertThat(bag.count(player, trophy)).isEqualTo(needed);
        assertThat(leaders).isEmpty();
    }

    @ParameterizedTest(name = "a draw of {0}")
    @CsvSource({"59, 2", "60, 1"})
    void basilisk_shouldGiveTwoTalonsMoreOftenThanOne(int draw, long talons) {
        started(2);
        bag.with(3732, 1);
        draw(draw);

        play.kill(player, GUARDIAN_BASILISK);

        assertThat(bag.count(player, 3774)).isEqualTo(talons);
    }

    @ParameterizedTest(name = "the monster {0} brings {3} for the paper {2}")
    @CsvSource({
        "20271, 1, 3695, 27140, 20, 3711, 1, 1",
        "20553, 1, 3695, 27143, 20, 3714, 1, 1",
        "20554, 2, 3746, 27160, 20, 3788, 1, 1",
        "20571, 2, 3696, 27144, 20, 3722, 1, 1",
        "20581, 2, 3742, 27156, 20, 3784, 1, 1",
        "20582, 2, 3739, 27157, 20, 3781, 1, 1",
        "20586, 2, 3743, 27158, 20, 3785, 1, 1",
        "20588, 3, 3760, 27159, 10, 3802, 1, 1",
        "20589, 3, 3754, 27149, 10, 3796, 5, 40",
        "20590, 3, 3754, 27149, 10, 3796, 5, 40",
        "20594, 3, 3757, 27149, 10, 3799, 5, 40",
        "20600, 2, 3747, 27164, 20, 3789, 1, 1",
        "20634, 3, 3761, 27161, 20, 3803, 1, 1",
        "20639, 3, 3762, 27149, 10, 3804, 5, 40",
        "20661, 3, 3752, 27149, 10, 3794, 3, 20",
        "20662, 3, 3752, 27149, 10, 3794, 3, 20",
        "20662, 3, 3767, 27162, 20, 3809, 1, 1",
        "20686, 3, 3765, 27163, 20, 3807, 1, 1",
        "20590, 3, 3755, 27149, 10, 3797, 5, 40"
    })
    void leader_shouldComeNowAndThen_andHaveTheTrophy(
            int follower, int step, int paper, int leader, int percent, int trophy, int trophies, int needed) {
        started(step);
        bag.with(paper, 1);

        draw(percent);
        play.kill(player, follower);
        assertThat(leaders).isEmpty();
        draw(percent - 1);
        play.kill(player, follower);
        assertThat(leaders).extracting(Npc::getId).containsExactly(leader);
        final long before = bag.count(player, trophy);
        play.kill(player, leaders.getFirst());
        assertThat(bag.count(player, trophy)).isEqualTo(before + trophies);
        assertThat(bag.chanceOf(trophy)).isEqualTo(1.0);

        bag.takeAll(player, trophy);
        bag.with(trophy, needed);
        play.kill(player, follower);
        assertThat(leaders.stream().filter(one -> one.getId() == leader)).hasSize(1);
    }

    @ParameterizedTest(name = "the monster {1} at the step {0}")
    @CsvSource({"1, 20271, 3695, 27140 27141 27142, 3711", "2, 20571, 3696, 27144 27145 27146 27147 27148, 3722"})
    void outlaws_shouldComeInTurn_andTheirHeadsBeWonAgain(
            int step, int follower, int paper, String outlaws, int firstHead) {
        started(step);
        bag.with(paper, 1);
        draw(0);
        final String[] ids = outlaws.split(" ");

        for (int place = 0; place < ids.length; place++) {
            play.kill(player, follower);
            assertThat(leaders.getLast().getId()).isEqualTo(Integer.parseInt(ids[place]));
            play.kill(player, leaders.getLast());
            assertThat(bag.count(player, firstHead + place)).isEqualTo(1);
        }
        play.kill(player, follower);
        assertThat(leaders).hasSize(ids.length);

        bag.takeAll(player, firstHead + 1);
        play.kill(player, follower);
        play.kill(player, leaders.getLast());

        assertThat(leaders.getLast().getId()).isEqualTo(Integer.parseInt(ids[1]));
        assertThat(bag.count(player, firstHead + 1)).isEqualTo(1);
    }

    @Test
    void leader_shouldRiseWhereItsFollowerFell() {
        started(3);
        bag.with(OKUN_REQUEST, 1);
        draw(0);
        final Attackable follower = play.npc(TIMAK_ORC_OVERLORD);
        when(follower.getX()).thenReturn(100);
        when(follower.getY()).thenReturn(200);
        when(follower.getZ()).thenReturn(-300);
        when(follower.getHeading()).thenReturn(4_000);

        play.kill(player, follower);

        verify(spawns)
                .spawn(
                        eq(27159),
                        argThat(place -> (place.getX() == 100)
                                && (place.getY() == 200)
                                && (place.getZ() == -280)
                                && (place.getHeading() == 4_000)),
                        eq(0),
                        eq(false),
                        eq(true));
    }

    @Test
    void filcher_shouldSpeak_andStealNothingFromWhoHasEnough() {
        started(3);
        bag.with(TEMPEST_REQUEST, 1).with(TEMPEST_SHARD, 33);
        draw(0);
        final Attackable fline = play.npc(FLINE);

        play.kill(player, fline);
        final Attackable filcher = leaders.getFirst();
        play.kill(player, filcher);
        assertThat(bag.count(player, TEMPEST_SHARD)).isEqualTo(39);
        play.kill(player, FLINE);
        play.kill(player, filcher);

        // The last shard has come from the fline, so that nobody else is there.
        assertThat(leaders).hasSize(1);
        assertThat(bag.count(player, TEMPEST_SHARD)).isEqualTo(40);
        verify(speech).say(fline, NpcStringId.SHOW_ME_THE_PRETTY_SPARKLING_THINGS_THEY_RE_ALL_MINE);
        verify(speech).say(filcher, NpcStringId.PRETTY_GOOD);
    }

    @Test
    void leader_shouldKeepSilent_unlessItIsAFilcher() {
        started(3);

        killTheLeaderOf(TIMAK_ORC_OVERLORD, OKUN_REQUEST);

        assertThat(bag.count(player, OKUNS_HEAD)).isEqualTo(1);
        verifyNoInteractions(speech);
    }

    @Test
    void leader_shouldBelongToWhoBroughtItOn_whoeverOfThePartyKills() {
        started(3);
        final Player other = player(12);
        play.startQuest(other, NAME, 3);
        final Player stranger = player(13);
        final Attackable okun = bringOn(TIMAK_ORC_OVERLORD, OKUN_REQUEST);

        play.kill(stranger, okun);
        play.kill(other, okun);
        assertThat(bag.has(player, OKUNS_HEAD)).isFalse();
        join(stranger, List.of(stranger, other, player));
        play.kill(stranger, okun);

        assertThat(bag.count(player, OKUNS_HEAD)).isEqualTo(1);
        verify(bag, times(1)).collect(player, okun, OKUNS_HEAD, 1, 1);
        verify(bag, never()).collect(eq(other), any(), anyInt(), anyInt(), anyInt());
    }

    @Test
    void leader_shouldLeaveAfterTenMinutes_andComeAgain() {
        started(3);
        final Attackable first = bringOn(TIMAK_ORC_OVERLORD, OKUN_REQUEST);

        play.pass(Duration.ofMinutes(10).minusSeconds(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(first);
        final Attackable second = bringOn(TIMAK_ORC_OVERLORD, OKUN_REQUEST);
        play.kill(player, second);

        assertThat(leaders).hasSize(2);
        assertThat(bag.count(player, OKUNS_HEAD)).isEqualTo(1);
    }

    @Test
    void leader_shouldStillCount_whenItDiesInItsLastSeconds() {
        started(3);
        final Attackable okun = bringOn(TIMAK_ORC_OVERLORD, OKUN_REQUEST);
        when(okun.isDead()).thenReturn(true);

        play.pass(Duration.ofMinutes(10));
        play.kill(player, okun);

        verify(spawns, never()).despawn(any());
        assertThat(bag.count(player, OKUNS_HEAD)).isEqualTo(1);
    }

    @Test
    void leader_shouldHaveNothing_whenTheRequestWasGivenUp() {
        started(3);
        final Attackable okun = bringOn(TIMAK_ORC_OVERLORD, OKUN_REQUEST);
        play.click(player, TOR, "30745-05b.html");

        play.kill(player, okun);

        assertThat(bag.has(player, OKUNS_HEAD)).isFalse();
    }

    @ParameterizedTest(name = "the request {1} for {4} of the item {3}")
    @CsvSource({
        "2, 3727, 2090, 3769, 40",
        "2, 3728, 6340, 3770, 50",
        "2, 3729, 9480, 3771, 50",
        "2, 3730, 9110, 3772, 30",
        "2, 3731, 8690, 3773, 40",
        "2, 3732, 9480, 3774, 100",
        "2, 3733, 11280, 3775, 50",
        "2, 3734, 9640, 3776, 30",
        "2, 3735, 9180, 3777, 100",
        "2, 3736, 5160, 3778, 50",
        "2, 3737, 3140, 3779, 30",
        "2, 3738, 3160, 3780, 40",
        "2, 3739, 6370, 3781, 1",
        "2, 3740, 19080, 3782, 50",
        "2, 3741, 19080, 3783, 50",
        "2, 3742, 5790, 3784, 1",
        "2, 3743, 8560, 3785, 1",
        "2, 3744, 8320, 3786, 30",
        "2, 3745, 30310, 3787, 30",
        "2, 3746, 27540, 3788, 1",
        "2, 3747, 20560, 3789, 1",
        "3, 3748, 6850, 3790, 40",
        "3, 3749, 7250, 3791, 40",
        "3, 3750, 7160, 3792, 50",
        "3, 3751, 6580, 3793, 40",
        "3, 3752, 10100, 3794, 20",
        "3, 3753, 13000, 3795, 30",
        "3, 3754, 7660, 3796, 40",
        "3, 3755, 7660, 3797, 40",
        "3, 3756, 11260, 3798, 40",
        "3, 3757, 7660, 3799, 40",
        "3, 3758, 8810, 3800, 30",
        "3, 3759, 7350, 3801, 30",
        "3, 3760, 8760, 3802, 1",
        "3, 3761, 9380, 3803, 1",
        "3, 3762, 17820, 3804, 40",
        "3, 3763, 17540, 3805, 20",
        "3, 3764, 14160, 3806, 20",
        "3, 3765, 15960, 3807, 1",
        "3, 3766, 39100, 3808, 20",
        "3, 3767, 39550, 3809, 1",
        "3, 3768, 41200, 3810, 10"
    })
    void tor_shouldPayForARequestOnce(int step, int paper, int adena, int trophy, int needed) {
        started(step);
        bag.with(paper, 1);
        if (needed > 1) {
            bag.with(trophy, needed - 1);
        }
        final Map<Integer, Long> held = bag.content();

        play.talk(player, TOR);
        assertThat(bag.content()).isEqualTo(held);
        bag.with(trophy, 1);
        play.talk(player, TOR);
        play.talk(player, TOR);

        assertThat(bag.content()).isEqualTo(Map.of(licenseAt(step), 1L, PIN, 1L, ADENA, (long) adena));
        verify(player.getPort(), times(1)).emit(new SoundPlayed("ItemSound.quest_middle"));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30745-05.html",
                        step == 2 ? "30745-06a.html" : "30745-06b.html",
                        step == 2 ? "30745-01b.html" : "30745-03b.html");
    }

    @ParameterizedTest(name = "the request {4}")
    @CsvSource({
        "2, C, 0, 30745-10a.html, 'C: 40 Totems of Kadesh', 3727",
        "2, C, 1, 30745-10b.html, 'C: 50 Jade Necklaces of Timak', 3728",
        "2, C, 2, 30745-10c.html, 'C: 50 Enchanted Golem Shards', 3729",
        "2, C, 3, 30745-10d.html, 'C: 30 Pieces Monster Eye Meat', 3730",
        "2, C, 4, 30745-10e.html, 'C: 40 Eggs of Dire Wyrm', 3731",
        "2, C, 5, 30745-10f.html, 'C: 100 Claws of Guardian Basilisk', 3732",
        "2, C, 6, 30745-10g.html, 'C: 50 Revenant Chains ', 3733",
        "2, C, 7, 30745-10h.html, 'C: 30 Windsus Tusks', 3734",
        "2, C, 8, 30745-10i.html, 'C: 100 Skulls of Grandis', 3735",
        "2, C, 9, 30745-10j.html, 'C: 50 Taik Obsidian Amulets', 3736",
        "2, C, 10, 30745-10k.html, 'C: 30 Heads of Karul Bugbear', 3737",
        "2, C, 11, 30745-10l.html, 'C: 40 Ivory Charms of Tamlin', 3738",
        "2, B, 0, 30745-11a.html, 'B: Situation Preparation - Leto Chief', 3739",
        "2, B, 1, 30745-11b.html, 'B: 50 Enchanted Gargoyle Horns', 3740",
        "2, B, 2, 30745-11c.html, 'B: 50 Coiled Serpent Totems', 3741",
        "2, B, 3, 30745-11d.html, 'B: Situation Preparation - Sorcerer Catch of Leto', 3742",
        "2, B, 4, 30745-11e.html, 'B: Situation Preparation - Timak Raider Kaikee', 3743",
        "2, B, 5, 30745-11f.html, 'B: 30 Kronbe Venom Sacs', 3744",
        "2, A, 0, 30745-12a.html, 'A: 30 Charms of Eva', 3745",
        "2, A, 1, 30745-12b.html, 'A: Titan''s Tablet', 3746",
        "2, A, 2, 30745-12c.html, 'A: Book of Shunaiman', 3747",
        "3, C, 0, 30745-13a.html, 'C: 40 Rotted Tree Spores', 3748",
        "3, C, 1, 30745-13b.html, 'C: 40 Trisalim Venom Sacs', 3749",
        "3, C, 2, 30745-13c.html, 'C: 50 Totems of Taik Orc', 3750",
        "3, C, 3, 30745-13d.html, 'C: 40 Harit Barbed Necklaces', 3751",
        "3, C, 4, 30745-13e.html, 'C: 20 Coins of Ancient Empire', 3752",
        "3, C, 5, 30745-13f.html, 'C: 30 Skins of Farkran', 3753",
        "3, C, 6, 30745-13g.html, 'C: 40 Tempest Shards', 3754",
        "3, C, 7, 30745-13h.html, 'C: 40 Tsunami Shards', 3755",
        "3, C, 8, 30745-13i.html, 'C: 40 Manes of Pan Ruem', 3756",
        "3, C, 9, 30745-13j.html, 'C: hamadryad shards', 3757",
        "3, C, 10, 30745-13k.html, 'C: 30 Manes of Vanor Silenos', 3758",
        "3, C, 11, 30745-13l.html, 'C: 30 Totems of Talk Bugbears', 3759",
        "3, B, 0, 30745-14a.html, 'B: Situation Preparation - Overlord Okun of Timak', 3760",
        "3, B, 1, 30745-14b.html, 'B: Situation Preparation - Overlord Kakran of Taik', 3761",
        "3, B, 2, 30745-14c.html, 'B: 40 Narcissus Soulstones', 3762",
        "3, B, 3, 30745-14d.html, 'B: 20 Eyes of Deprived', 3763",
        "3, B, 4, 30745-14e.html, 'B: 20 Unicorn Horns', 3764",
        "3, B, 5, 30745-14f.html, 'B: Kerunos''s Gold Mane', 3765",
        "3, A, 0, 30745-15a.html, 'A: 20 Skulls of the Executed', 3766",
        "3, A, 1, 30745-15b.html, 'A: Bust of Travis', 3767",
        "3, A, 2, 30745-15c.html, 'A: 10 Swords of Cadmus', 3768"
    })
    void tor_shouldOfferARequest_andGiveItOnce(int step, String rank, int place, String page, String line, int paper) {
        started(step);
        switch (rank) {
            case "B" -> {
                bag.with(PIN, 1);
                draw(19);
                when(random.nextInt(6)).thenReturn(place, 0, 0);
                when(random.nextInt(12)).thenReturn(2, 3);
            }
            case "A" -> {
                bag.with(PIN, 4);
                when(random.nextInt(20)).thenReturn(0);
                when(random.nextInt(3)).thenReturn(place);
                when(random.nextInt(6)).thenReturn(0, 0);
                when(random.nextInt(12)).thenReturn(2, 3);
            }
            default -> {
                final int[] others =
                        IntStream.of(2, 3, 4).filter(other -> other != place).toArray();
                final int early = place == 0 ? 1 : 0;
                final int late = place == 6 ? 1 : 0;
                if (step == 2) {
                    drawTheList(place, others[0], early, 6 + late, others[1]);
                } else {
                    when(random.nextInt(12)).thenReturn(place, others[0], others[1]);
                    when(random.nextInt(6)).thenReturn(early, late);
                }
            }
        }

        play.click(player, TOR, listAt(step));
        assertThat(theList()).hasSize(5).contains(line);
        clickTwice(TOR, "REQUEST_" + (theList().indexOf(line) + 1));
        play.click(player, TOR, listAt(step));

        assertThat(bag.count(player, paper)).isEqualTo(1);
        assertThat(play.pagesOf(player).subList(1, 4)).containsExactly(page, "noquest.htm", "noquest.htm");
    }

    @ParameterizedTest(name = "at the step {0} with {1} pins, a draw of {2} and of {3}")
    @CsvSource({
        "2, 0, 0, 0, CCCCC, 0",
        "2, 1, 19, 0, BCCCC, 3",
        "2, 1, 20, 0, CCCCC, 0",
        "2, 3, 19, 0, BCCCC, 3",
        "2, 4, 20, 0, CACCC, 2",
        "2, 4, 20, 1, CCCCC, 2",
        "2, 4, 19, 0, BACCC, 3",
        "2, 30, 19, 1, BCCCC, 3",
        "3, 0, 0, 0, CCCCC, 2",
        "3, 1, 19, 0, BCCCC, 3",
        "3, 1, 20, 0, CCCCC, 2",
        "3, 3, 20, 0, CCCCC, 2",
        "3, 4, 20, 0, CACCC, 2",
        "3, 4, 20, 1, CCCCC, 2",
        "3, 4, 19, 0, BACCC, 3",
        "3, 30, 19, 1, BCCCC, 3"
    })
    void list_shouldHoldBetterRequests_theMorePinsThereAre(
            int step, int pins, int draw, int drawForRankA, String ranks, int drawsOfAHalf) {
        started(step);
        if (pins > 0) {
            bag.with(PIN, pins);
        }
        draw(draw);
        when(random.nextInt(20)).thenReturn(drawForRankA);
        when(random.nextInt(3)).thenReturn(1);
        when(random.nextInt(6)).thenReturn(0);
        when(random.nextInt(12)).thenReturn(1, 2, 3, 4, 5);

        play.click(player, TOR, listAt(step));

        final StringBuilder shown = new StringBuilder();
        theList().forEach(line -> shown.append(line.charAt(0)));
        assertThat(shown).hasToString(ranks);
        // In both circles there are six requests of rank B and twice six of rank C.
        verify(random, times(drawsOfAHalf)).nextInt(6);
    }

    @Test
    void list_shouldBeDrawnAnew_whenARequestStandsTwiceOnIt() {
        started(2);
        drawTheList(5, 6, 7, 8, 5, 9, 8, 7, 6, 5);

        play.click(player, TOR, "LIST_1");

        assertThat(theList())
                .containsExactly(
                        "C: 50 Taik Obsidian Amulets",
                        "C: 100 Skulls of Grandis",
                        "C: 30 Windsus Tusks",
                        "C: 50 Revenant Chains ",
                        "C: 100 Claws of Guardian Basilisk");
    }

    @Test
    void list_shouldStay_untilARequestIsDone() {
        started(2);
        drawTheList(0, 1, 2, 3, 4, 7, 8, 9, 10, 11);
        play.click(player, TOR, "LIST_1");
        final List<String> first = theList();

        play.click(player, TOR, "LIST_1");
        assertThat(theList()).isEqualTo(first);
        play.click(player, TOR, "REQUEST_2");
        play.click(player, TOR, "30745-05b.html");
        play.click(player, TOR, "LIST_1");
        assertThat(theList()).isEqualTo(first);
        play.click(player, TOR, "REQUEST_2");
        bag.with(3770, 50);
        play.talk(player, TOR);
        play.click(player, TOR, "REQUEST_1");
        assertThat(play.pagesOf(player)).last().isEqualTo("noquest.htm");
        play.click(player, TOR, "LIST_1");

        assertThat(theList())
                .containsExactly(
                        "C: 30 Windsus Tusks",
                        "C: 100 Skulls of Grandis",
                        "C: 50 Taik Obsidian Amulets",
                        "C: 30 Heads of Karul Bugbear",
                        "C: 40 Ivory Charms of Tamlin");
        assertThat(bag.has(player, 3727)).isFalse();
    }

    @Test
    void list_shouldBeAnotherOne_inTheSecondCircle() {
        started(2);
        when(player.getLevel()).thenReturn(45);
        drawTheList(0, 1, 2, 3, 4);
        play.click(player, TOR, "LIST_1");
        play.click(player, GREY, "30744-09.html");
        doThreeTasks(TASKS_OF_TEST_2, 3717);
        play.talk(player, GREY);
        when(random.nextInt(12)).thenReturn(1, 2, 3);
        when(random.nextInt(6)).thenReturn(0, 5);

        play.click(player, TOR, "REQUEST_1");
        assertThat(play.pagesOf(player)).last().isEqualTo("noquest.htm");
        play.click(player, TOR, "LIST_2");

        assertThat(theList())
                .containsExactly(
                        "C: 40 Trisalim Venom Sacs",
                        "C: 50 Totems of Taik Orc",
                        "C: 40 Rotted Tree Spores",
                        "C: 30 Totems of Talk Bugbears",
                        "C: 40 Harit Barbed Necklaces");
    }

    @ParameterizedTest(name = "at the step {0}")
    @ValueSource(ints = {2, 3})
    void tor_shouldGiveNoRequest_beforeTheListIsDrawn(int step) {
        started(step);
        final Map<Integer, Long> held = bag.content();

        play.click(player, TOR, "REQUEST_1");

        assertThat(bag.content()).isEqualTo(held);
        assertThat(play.pagesOf(player)).last().isEqualTo("noquest.htm");
    }

    @ParameterizedTest(name = "with {0} pins")
    @ValueSource(ints = {0, 1, 7})
    void givingUp_shouldCostAllPins_andWhatWasHunted(int pins) {
        started(3);
        bag.with(TEMPEST_REQUEST, 1).with(TEMPEST_SHARD, 39);
        if (pins > 0) {
            bag.with(PIN, pins);
        }

        play.talk(player, TOR);
        clickTwice(TOR, "30745-05b.html");
        play.talk(player, TOR);

        assertThat(bag.has(player, PIN)).isFalse();
        assertThat(bag.has(player, TEMPEST_REQUEST)).isFalse();
        assertThat(bag.has(player, TEMPEST_SHARD)).isFalse();
        assertThat(play.pagesOf(player))
                .containsExactly("30745-05.html", "30745-05b.html", "noquest.htm", "30745-03b.html");
    }

    @Test
    void trophies_shouldBeWonAgain_whenOneIsLost() {
        started(3);
        bag.with(TEMPEST_REQUEST, 1).with(TEMPEST_SHARD, 40);
        bag.take(player, TEMPEST_SHARD, 1);

        play.talk(player, TOR);
        play.kill(player, FLINE);
        play.talk(player, TOR);

        assertThat(play.pagesOf(player)).containsExactly("30745-05.html", "30745-06b.html");
    }

    @Test
    void trophy_shouldGoToThePartyMemberWhoStillNeedsIt() {
        started(3);
        bag.with(TEMPEST_REQUEST, 1);
        final Player sated = player(12);
        play.startQuest(sated, NAME, 3);
        doReturn(40L).when(bag).count(sated, TEMPEST_SHARD);
        final Player helper = player(13);
        play.startQuest(helper, NAME, 3);
        doReturn(false).when(bag).has(eq(helper), anyInt());
        final Player stranger = player(14);
        join(stranger, List.of(stranger, sated, helper, player));

        for (int kill = 0; kill < 5; kill++) {
            play.kill(stranger, FLINE);
        }

        assertThat(bag.count(player, TEMPEST_SHARD)).isEqualTo(5);
        verify(bag, times(5)).collect(eq(player), any(), eq(TEMPEST_SHARD), eq(1), eq(40), eq(0.59));
        // Only one was left to draw from.
        verify(random, times(5)).nextInt(1);
    }

    @ParameterizedTest(name = "the monster {0}")
    @ValueSource(ints = {GUARDIAN_BASILISK, BREKA_ORC_WARRIOR, TARLK_BUGBEAR_WARRIOR, FLINE, GREMLIN_FILCHER})
    void monster_shouldGiveNothing_toAStranger(int monster) {
        draw(0);
        bag.with(TEMPEST_REQUEST, 1).with(INSTRUCTIONS_1, 1).with(INSTRUCTIONS_2, 1);
        final Map<Integer, Long> held = bag.content();

        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(held);
        assertThat(leaders).isEmpty();
    }

    @ParameterizedTest(name = "a crystal of the purity {0}")
    @CsvSource({
        "1, 3698, 3699, 0",
        "2, 3699, 3700, 0",
        "3, 3700, 3701, 0",
        "4, 3701, 3702, 0",
        "5, 3702, 3703, 0",
        "6, 3703, 3704, 1",
        "7, 3704, 3705, 1",
        "8, 3705, 3706, 1",
        "9, 3706, 3707, 1"
    })
    void crystal_shouldGrowPurer_orBreak(int purity, int crystal, int purer, int fanfares) {
        started(2);
        bag.with(REQUEST_OF_CYBELLIN, 1).with(crystal, 1);
        holdInHand(player, DAGGER);

        draw(59);
        play.kill(player, LETO_LIZARDMAN_SOLDIER);
        assertThat(bag.content()).isEqualTo(Map.of(LICENSE_1, 1L, REQUEST_OF_CYBELLIN, 1L, purer, 1L));
        verify(player, times(fanfares)).tell(new SoundPlayed("ItemSound.quest_jackpot"));
        bag.takeAll(player, purer);
        bag.with(crystal, 1);
        draw(60);
        play.kill(player, LETO_LIZARDMAN_SOLDIER);

        assertThat(bag.content()).isEqualTo(Map.of(LICENSE_1, 1L, REQUEST_OF_CYBELLIN, 1L, BROKEN_CRYSTAL, 1L));
    }

    @ParameterizedTest(name = "the lizardman {0}")
    @ValueSource(ints = {20578, 20579, 20581, 20582, 20641, 20642, 20643})
    void crystal_shouldTakeTheBloodOfLizardmen(int lizardman) {
        started(3);
        bag.with(REQUEST_OF_CYBELLIN, 1).with(CRYSTAL_1, 1);
        holdInHand(player, DAGGER);
        draw(0);

        for (int kill = 0; kill < 12; kill++) {
            play.kill(player, lizardman);
        }

        // The purest one takes no more, and none can break it.
        draw(99);
        play.kill(player, lizardman);
        assertThat(bag.content()).isEqualTo(Map.of(LICENSE_2, 1L, REQUEST_OF_CYBELLIN, 1L, CRYSTAL_10, 1L));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"no weapon", "another weapon", "no request", "another monster", "a broken crystal"})
    void crystal_shouldStayAsItIs(String without) {
        started(2);
        bag.with(REQUEST_OF_CYBELLIN, 1).with(CRYSTAL_1, 1).with(DAGGER, 1);
        holdInHand(player, DAGGER);
        draw(0);
        switch (without) {
            case "no weapon" -> when(player.getActiveWeaponItem()).thenReturn(null);
            case "another weapon" -> holdInHand(player, 1);
            case "no request" -> bag.takeAll(player, REQUEST_OF_CYBELLIN);
            case "a broken crystal" -> {
                bag.takeAll(player, CRYSTAL_1);
                bag.with(BROKEN_CRYSTAL, 1);
            }
            default -> {
                // The monster is another one.
            }
        }
        final Map<Integer, Long> held = bag.content();

        play.kill(player, without.equals("another monster") ? GUARDIAN_BASILISK : LETO_LIZARDMAN_SOLDIER);

        assertThat(bag.content()).isEqualTo(held);
    }

    /** Whoever of the party strikes, the crystal of the member with the dagger in hand takes the blood. */
    @Test
    void crystal_shouldGrowForWhoHoldsTheDagger_whenAnotherMemberKills() {
        started(2);
        bag.with(REQUEST_OF_CYBELLIN, 1).with(CRYSTAL_1, 1);
        final Player killer = player(12);
        play.startQuest(killer, NAME, 2);
        join(killer, List.of(killer, player));

        draw(0);
        play.kill(killer, LETO_LIZARDMAN_SOLDIER);
        assertThat(bag.count(player, CRYSTAL_1)).isEqualTo(1);
        holdInHand(player, DAGGER);
        play.kill(killer, LETO_LIZARDMAN_SOLDIER);

        assertThat(bag.count(player, 3699)).isEqualTo(1);
        verify(bag, never()).give(eq(killer), anyInt(), anyLong());
    }

    @ParameterizedTest(name = "the crystal {0}")
    @CsvSource({
        "3699, 3400",
        "3700, 6800",
        "3701, 13600",
        "3702, 27200",
        "3703, 54400",
        "3704, 108800",
        "3705, 217600",
        "3706, 435200",
        "3707, 870400"
    })
    void cybellin_shouldBuyACrystalOnce(int crystal, long adena) {
        started(2);
        bag.with(REQUEST_OF_CYBELLIN, 1).with(crystal, 1);

        clickTwice(CYBELLIN, "30746-06.html");

        assertThat(bag.content()).isEqualTo(Map.of(LICENSE_1, 1L, REQUEST_OF_CYBELLIN, 1L, ADENA, adena));
        assertThat(play.pagesOf(player)).containsExactly("30746-06.html", "noquest.htm");
    }

    @ParameterizedTest(name = "the crystal {0}")
    @ValueSource(ints = {3699, 3700, 3701, 3702, 3703, 3704, 3705, 3706})
    void cybellin_shouldLeaveTheChoice_belowTheHighestPurity(int crystal) {
        started(3);
        bag.with(REQUEST_OF_CYBELLIN, 1).with(crystal, 1);
        final Map<Integer, Long> held = bag.content();

        play.talk(player, CYBELLIN);
        assertThat(bag.content()).isEqualTo(held);
        // The dagger is lost, and this page sends the hunter off with it.
        clickTwice(CYBELLIN, "30746-07.html");
        play.click(player, CYBELLIN, "30746-10.html");

        assertThat(bag.count(player, DAGGER)).isEqualTo(1);
        assertThat(bag.count(player, crystal)).isEqualTo(1);
        assertThat(play.pagesOf(player))
                .containsExactly("30746-05.html", "30746-07.html", "30746-07.html", "noquest.htm");
    }

    @Test
    void cybellin_shouldBuyThePurestCrystalAtOnce() {
        started(3);
        bag.with(REQUEST_OF_CYBELLIN, 1).with(CRYSTAL_10, 1);

        play.talk(player, CYBELLIN);
        play.talk(player, CYBELLIN);

        assertThat(bag.content()).isEqualTo(Map.of(LICENSE_2, 1L, REQUEST_OF_CYBELLIN, 1L, ADENA, 870_400L));
        assertThat(play.pagesOf(player)).containsExactly("30746-05a.html", "30746-08.html");
    }

    @Test
    void cybellin_shouldGiveOneCrystalAtATime_andAnotherForABrokenOne() {
        started(2);

        play.talk(player, CYBELLIN);
        play.click(player, CYBELLIN, "30746-03.html");
        play.talk(player, CYBELLIN);
        play.click(player, CYBELLIN, "30746-03.html");
        play.click(player, CYBELLIN, "30746-06.html");
        final Map<Integer, Long> equipped = Map.of(LICENSE_1, 1L, REQUEST_OF_CYBELLIN, 1L, DAGGER, 1L, CRYSTAL_1, 1L);
        assertThat(bag.content()).isEqualTo(equipped);
        holdInHand(player, DAGGER);
        play.kill(player, LETO_LIZARDMAN_SOLDIER);
        play.talk(player, CYBELLIN);
        assertThat(bag.content()).isEqualTo(Map.of(LICENSE_1, 1L, REQUEST_OF_CYBELLIN, 1L, DAGGER, 1L));
        play.talk(player, CYBELLIN);
        play.click(player, CYBELLIN, "30746-03.html");
        assertThat(bag.content()).isEqualTo(equipped);
        clickTwice(CYBELLIN, "30746-10.html");
        play.talk(player, CYBELLIN);

        assertThat(bag.content()).isEqualTo(Map.of(LICENSE_1, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30746-02.html",
                        "30746-03.html",
                        "30746-04.html",
                        "30746-03.html",
                        "noquest.htm",
                        "30746-09.html",
                        "30746-08.html",
                        "30746-03.html",
                        "30746-10.html",
                        "noquest.htm",
                        "30746-02.html");
    }

    @Test
    void cybellin_shouldWriteALostRequestAnew_andLeaveTheCrystal() {
        started(2);
        bag.with(3703, 1);

        play.talk(player, CYBELLIN);
        play.click(player, CYBELLIN, "30746-03.html");
        play.talk(player, CYBELLIN);

        assertThat(bag.content()).isEqualTo(Map.of(LICENSE_1, 1L, REQUEST_OF_CYBELLIN, 1L, DAGGER, 1L, 3703, 1L));
        assertThat(play.pagesOf(player)).containsExactly("30746-02.html", "30746-03.html", "30746-05.html");
    }

    @ParameterizedTest(name = "at the step {0} with {1} pins")
    @CsvSource({
        "2, 0, 0, 30744-16.html",
        "2, 19, 0, 30744-16.html",
        "2, 20, 20000, 30744-17.html",
        "3, 21, 20000, 30744-17.html"
    })
    void leaving_shouldBringAGift_forTwentyPins_andTheTestBeginsAnew(int step, int pins, long adena, String page) {
        when(player.getLevel()).thenReturn(45);
        started(step);
        if (pins > 0) {
            bag.with(PIN, pins);
        }

        clickTwice(GREY, "30744-16.html");
        // The end of the quest takes its items, which the bag of the test does not know.
        bag.takeAll(player, PIN, LICENSE_1, LICENSE_2);
        play.talk(player, GREY);
        play.click(player, GREY, "30744-03.htm");

        assertThat(bag.count(player, ADENA)).isEqualTo(adena);
        assertThat(bag.count(player, INSTRUCTIONS_1)).isEqualTo(1);
        assertThat(step()).isEqualTo(1);
        assertThat(play.pagesOf(player)).containsExactly(page, "30744-02.htm", "30744-03.htm");
    }

    @ParameterizedTest(name = "at the step {0} on the level {1} the NPC {2}")
    @CsvSource({
        "1, 40, 30744, 30744-05.html, 3695",
        "1, 40, 30745, 30745-01a.html, 0",
        "1, 40, 30746, 30746-01.html, 0",
        "2, 44, 30744, 30744-07.html, 3692",
        "2, 45, 30744, 30744-08.html, 3692",
        "2, 44, 30745, 30745-01b.html, 0",
        "2, 45, 30745, 30745-03a.html, 0",
        "2, 45, 30746, 30746-02.html, 0",
        "3, 45, 30744, 30744-14.html, 3693",
        "3, 45, 30745, 30745-03b.html, 0",
        "3, 45, 30746, 30746-02.html, 0"
    })
    void npc_shouldHaveAWord_forWhoHasAnEmptyBag(int step, int level, int npc, String page, int given) {
        play.startQuest(player, NAME, step);
        when(player.getLevel()).thenReturn(level);

        play.talk(player, npc);
        play.talk(player, npc);

        assertThat(bag.content()).isEqualTo(given == 0 ? Map.of() : Map.of(given, 1L));
        assertThat(play.pagesOf(player)).containsExactly(page, page);
    }

    /** The old quest could give such a request to a hunter of the second circle. */
    @Test
    void tor_shouldPayARequestOfTheFirstCircle_inTheSecondOneToo() {
        started(3);
        bag.with(3747, 1).with(3789, 1);

        play.talk(player, TOR);

        assertThat(bag.content()).isEqualTo(Map.of(LICENSE_2, 1L, PIN, 1L, ADENA, 20_560L));
    }

    /** What a quest names as its items is taken when it ends: the dagger and all papers and trophies. */
    @Test
    void end_shouldTakeEveryItemOfTheQuest() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken)
                .containsExactlyInAnyOrder(IntStream.concat(IntStream.of(3471), IntStream.rangeClosed(3692, 3810))
                        .toArray());
    }

    /** Three tasks, one of them with this trophy. */
    private void doThreeTasks(List<Map<Integer, Integer>> tasks, int trophy) {
        final Map<Integer, Integer> task = tasks.stream()
                .filter(one -> one.containsKey(trophy))
                .findFirst()
                .orElseThrow();
        task.forEach((item, count) -> bag.with(item, count));
        tasks.stream()
                .filter(other -> other != task)
                .limit(2)
                .forEach(other -> other.forEach((item, count) -> bag.with(item, count)));
    }

    private Attackable bringOn(int follower, int paper) {
        if (!bag.has(player, paper)) {
            bag.with(paper, 1);
        }
        draw(0);
        play.kill(player, follower);
        draw(99);
        return leaders.getLast();
    }

    private void killTheLeaderOf(int follower, int paper) {
        play.kill(player, bringOn(follower, paper));
    }

    /** The number out of 100, for every chance the quest itself asks. */
    private void draw(int number) {
        when(random.nextInt(100)).thenReturn(number);
    }

    /** The places among the twelve requests of rank C. */
    private void drawTheList(Integer... places) {
        OngoingStubbing<Integer> draws = when(random.nextInt(12));
        for (int place : places) {
            draws = draws.thenReturn(place);
        }
    }

    private static String listAt(int step) {
        return step == 2 ? "LIST_1" : "LIST_2";
    }

    private static int licenseAt(int step) {
        return step == 2 ? LICENSE_1 : LICENSE_2;
    }

    /** The words of each request on the page the player saw last with any. */
    private List<String> theList() {
        final ArgumentCaptor<HtmlDialog> dialogs = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(player, atLeast(1)).showHtml(dialogs.capture());
        List<String> last = List.of();
        for (HtmlDialog dialog : dialogs.getAllValues()) {
            final List<String> requests = new ArrayList<>();
            final Matcher link = LINK.matcher(dialog.getHtml());
            while (link.find()) {
                requests.add(link.group(2));
                assertThat(link.group(1)).isEqualTo("REQUEST_" + requests.size());
            }
            if (!requests.isEmpty()) {
                last = requests;
            }
        }
        return last;
    }

    private static void holdInHand(Player player, int item) {
        final Weapon weapon = mock(Weapon.class);
        when(weapon.getId()).thenReturn(item);
        when(player.getActiveWeaponItem()).thenReturn(weapon);
    }

    private static void join(Player killer, List<Player> members) {
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(members))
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

    /** At the step, with the license of its circle. */
    private void started(int step) {
        play.startQuest(player, NAME, step);
        if (step > 1) {
            bag.with(licenseAt(step), 1);
        }
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
