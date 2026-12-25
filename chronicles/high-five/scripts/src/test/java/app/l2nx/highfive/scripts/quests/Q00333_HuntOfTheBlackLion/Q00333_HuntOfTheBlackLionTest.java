/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00333_HuntOfTheBlackLion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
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
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00333_HuntOfTheBlackLionTest {
    private static final String NAME = "Q00333_HuntOfTheBlackLion";
    private static final int RUPIO = 30471;
    private static final int SOPHYA = 30735;
    private static final int REEDFOOT = 30736;
    private static final int MORGON = 30737;
    private static final int DELU_LIZARDMAN = 20251;
    private static final int MARSH_STAKATO = 20157;
    private static final int MARK = 1369;
    private static final int FIRST_BOX = 3440;
    private static final int UNDEAD_ORDER = 3671;
    private static final int DELU_ORDER = 3673;
    private static final int STAKATO_ORDER = 3674;
    private static final int CLAW = 3675;
    private static final int EYE = 3676;
    private static final int COIN = 3677;
    private static final int ASH = 3848;
    private static final int INSIGNIA = 3849;
    private static final int FANG = 3850;
    private static final int TALON = 3851;
    private static final int ADENA = 57;

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = spy(new Bag());
    private final Spawns spawns = mock(Spawns.class);
    private final List<Attackable> avengers = new ArrayList<>();
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        when(random.nextInt(100)).thenReturn(99);
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> {
            final Attackable avenger = play.npc(call.getArgument(0));
            Lives.begin(avenger);
            avengers.add(avenger);
            return avenger;
        });
        play = new ScriptPlay(new Q00333_HuntOfTheBlackLion(new Quests(), bag, spawns, ScriptPlay.timers()));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "level {0}, with the mark: {1}")
    @CsvSource({
        "24, true, 30735-01.htm, 30735-01.htm",
        "25, false, 30735-02.htm, 30735-02.htm",
        "25, true, 30735-03.htm, 30735-04.htm"
    })
    void sophya_shouldHireBrothersOfTheBlackLion_fromLevel25(
            int level, boolean hasTheMark, String offer, String answer) {
        when(player.getLevel()).thenReturn(level);
        if (hasTheMark) {
            bag.with(MARK, 1);
        }

        play.talk(player, SOPHYA);
        play.click(player, SOPHYA, "30735-04.htm");

        assertThat(play.pagesOf(player)).containsExactly(offer, answer);
    }

    @ParameterizedTest(name = "the NPC {0}: {1}")
    @CsvSource({
        "30735, 30735-05.html",
        "30735, 30735-06.html",
        "30735, 30735-07.html",
        "30735, 30735-08.html",
        "30735, 30735-09.html",
        "30735, 30735-21.html",
        "30735, 30735-24a.html",
        "30735, 30735-25b.html",
        "30736, 30736-06.html",
        "30736, 30736-09.html",
        "30737, 30737-07.html",
        "30130, 30130-05.html",
        "30531, 30531-05.html"
    })
    void link_shouldOpenItsPage(int npc, String page) {
        started();

        play.click(player, npc, page);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the mission {0}")
    @CsvSource({
        "30735-10.html, 3671, 30735-11.html",
        "30735-11.html, 3672, 30735-12.html",
        "30735-12.html, 3673, 30735-13.html",
        "30735-13.html, 3674, 30735-10.html"
    })
    void sophya_shouldGiveOneOrderAtATime(String mission, int order, String other) {
        started();

        play.talk(player, SOPHYA);
        clickTwice(SOPHYA, mission);
        play.click(player, SOPHYA, other);
        assertThat(bag.content()).isEqualTo(Map.of(order, 1L));
        play.talk(player, SOPHYA);
        play.click(player, SOPHYA, "30735-20.html");
        assertThat(bag.content()).isEmpty();
        play.click(player, SOPHYA, mission);

        assertThat(bag.content()).isEqualTo(Map.of(order, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30735-14.html",
                        mission,
                        "noquest.htm",
                        "noquest.htm",
                        "30735-15.html",
                        "30735-20.html",
                        mission);
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({
        "20160, 3671, 3848, 0.5, 3440, 0.11",
        "20171, 3671, 3848, 0.6, 3440, 0.08",
        "20197, 3671, 3848, 0.6, 3440, 0.09",
        "20198, 3671, 3848, 0.5, 3440, 0.12",
        "20200, 3671, 3848, 0.5, 3440, 0.13",
        "20201, 3671, 3848, 0.5, 3440, 0.15",
        "20207, 3672, 3849, 0.5, 3441, 0.09",
        "20208, 3672, 3849, 0.5, 3441, 0.1",
        "20209, 3672, 3849, 0.5, 3441, 0.11",
        "20210, 3672, 3849, 0.5, 3441, 0.12",
        "20211, 3672, 3849, 0.5, 3441, 0.13",
        "20251, 3673, 3850, 0.5, 3442, 0.14",
        "20252, 3673, 3850, 0.5, 3442, 0.14",
        "20253, 3673, 3850, 0.5, 3442, 0.15",
        "20157, 3674, 3851, 0.55, 3443, 0.12",
        "20230, 3674, 3851, 0.6, 3443, 0.13",
        "20232, 3674, 3851, 0.56, 3443, 0.14",
        "20234, 3674, 3851, 0.6, 3443, 0.15"
    })
    void monster_shouldGiveTrophyAndBox_toWhoHasItsOrder(
            int monster, int order, int trophy, double chance, int box, double chanceOfTheBox) {
        started();
        for (int another = 3671; another <= 3674; another++) {
            if (another != order) {
                bag.with(another, 1);
            }
        }
        final Map<Integer, Long> otherOrders = bag.content();

        play.kill(player, monster);
        assertThat(bag.content()).isEqualTo(otherOrders);
        bag.takeAll(player, 3671, 3672, 3673, 3674);
        bag.with(order, 1);
        play.kill(player, monster);
        play.kill(player, monster);

        assertThat(bag.content()).isEqualTo(Map.of(order, 1L, trophy, 2L, box, 2L));
        assertThat(bag.chanceOf(trophy)).isEqualTo(chance);
        assertThat(bag.chanceOf(box)).isEqualTo(chanceOfTheBox);
    }

    @ParameterizedTest(name = "the monster {0} and a draw of {2}")
    @CsvSource({
        "20251, 3673, 2, 27151, 2",
        "20251, 3673, 3, 27151, 0",
        "20252, 3673, 2, 27151, 2",
        "20253, 3673, 2, 27151, 2",
        "20157, 3674, 1, 27152, 1",
        "20157, 3674, 2, 27152, 0",
        "20230, 3674, 1, 27152, 1",
        "20232, 3674, 1, 27152, 1",
        "20234, 3674, 1, 27152, 1",
        "20160, 3671, 0, 0, 0",
        "20207, 3672, 0, 0, 0"
    })
    void avengers_shouldComeNowAndThen(int monster, int order, int draw, int avenger, int number) {
        started();
        bag.with(order, 1);
        when(random.nextInt(100)).thenReturn(draw);

        play.kill(player, monster);

        assertThat(avengers).extracting(Npc::getId).hasSize(number).allMatch(id -> id == avenger);
    }

    @ParameterizedTest(name = "the monster {0}")
    @ValueSource(ints = {20160, 20207, 20251, 20157, 27151, 27152})
    void monster_shouldGiveNothing_toAStranger(int monster) {
        when(random.nextInt(100)).thenReturn(0);

        play.kill(player, monster);

        assertThat(bag.content()).isEmpty();
        assertThat(avengers).isEmpty();
    }

    @ParameterizedTest(name = "{4} trophies of the avenger {2}")
    @CsvSource({"20251, 3673, 27151, 3850, 4", "20157, 3674, 27152, 3851, 8"})
    void avenger_shouldBelongToWhoBroughtIt_whoeverOfThePartyKills(
            int monster, int order, int id, int trophy, long number) {
        final Player other = player(12);
        started();
        play.startQuest(other, NAME, 1);
        final Attackable avenger = bringAnAvenger(monster, order);
        assertThat(avenger.getId()).isEqualTo(id);

        play.kill(other, avenger);
        assertThat(bag.content()).isEqualTo(Map.of(order, 1L));
        join(other, List.of(other, player));
        play.kill(other, avenger);

        assertThat(bag.content()).isEqualTo(Map.of(order, 1L, trophy, number));
        assertThat(bag.chanceOf(trophy)).isEqualTo(1.0);
        verify(bag).collect(player, avenger, trophy, (int) number, 0);
    }

    @Test
    void avenger_shouldGiveNothing_afterTheMissionWasGivenUp() {
        started();
        final Attackable avenger = bringAnAvenger(MARSH_STAKATO, STAKATO_ORDER);
        play.click(player, SOPHYA, "30735-20.html");

        play.kill(player, avenger);

        assertThat(bag.content()).isEmpty();
    }

    @Test
    void avenger_shouldLeaveAfterTenMinutes_andOthersMayCome() {
        started();
        final Attackable first = bringAnAvenger(MARSH_STAKATO, STAKATO_ORDER);

        play.pass(Duration.ofMinutes(10).minusSeconds(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(first);
        final Attackable second = bringAnAvenger(MARSH_STAKATO, STAKATO_ORDER);
        play.kill(player, second);

        assertThat(avengers).hasSize(2);
        assertThat(bag.content()).isEqualTo(Map.of(STAKATO_ORDER, 1L, TALON, 8L));
    }

    @Test
    void avenger_shouldStillCount_whenItDiesInItsLastSeconds() {
        started();
        final Attackable headhunter = bringAnAvenger(DELU_LIZARDMAN, DELU_ORDER);
        final Attackable twin = avengers.getFirst();
        when(headhunter.isDead()).thenReturn(true);

        play.pass(Duration.ofMinutes(10));
        play.kill(player, headhunter);

        verify(spawns).despawn(twin);
        verify(spawns, never()).despawn(headhunter);
        assertThat(bag.content()).isEqualTo(Map.of(DELU_ORDER, 1L, FANG, 4L));
    }

    @ParameterizedTest(name = "{0} ashes, {1} insignias, {2} fangs, {3} talons")
    @CsvSource({
        "1, 0, 0, 0, 0, 35",
        "0, 0, 10, 0, 0, 350",
        "19, 0, 0, 0, 0, 665",
        "20, 0, 0, 0, 1, 700",
        "0, 49, 0, 0, 1, 1715",
        "0, 0, 50, 0, 2, 1750",
        "0, 0, 0, 99, 2, 3465",
        "10, 20, 30, 40, 3, 3500",
        "0, 0, 250, 0, 3, 8750"
    })
    void sophya_shouldPayForEveryTrophyOnce(int ashes, int insignias, int fangs, int talons, long claws, long adena) {
        started();
        bag.with(UNDEAD_ORDER, 1);
        hold(ASH, ashes);
        hold(INSIGNIA, insignias);
        hold(FANG, fangs);
        hold(TALON, talons);

        talkTwice(SOPHYA);

        assertThat(bag.count(player, CLAW)).isEqualTo(claws);
        assertThat(bag.count(player, ADENA)).isEqualTo(adena);
        assertThat(bag.count(player, UNDEAD_ORDER)).isEqualTo(1);
        assertThat(List.of(ASH, INSIGNIA, FANG, TALON)).noneMatch(trophy -> bag.has(player, trophy));
        assertThat(play.pagesOf(player)).containsExactly("30735-22.html", "30735-15.html");
    }

    @ParameterizedTest(name = "with the box {0}")
    @ValueSource(ints = {3440, 3441, 3442, 3443})
    void sophya_shouldNoticeACargoBox(int box) {
        started();
        bag.with(UNDEAD_ORDER, 1).with(box, 1).with(FANG, 2);

        talkTwice(SOPHYA);

        assertThat(bag.content()).isEqualTo(Map.of(UNDEAD_ORDER, 1L, box, 1L, ADENA, 70L));
        assertThat(play.pagesOf(player)).containsExactly("30735-23.html", "30735-15a.html");
    }

    @ParameterizedTest(name = "with {0} eyes, a draw of {1}, a mystic: {2}")
    @CsvSource({
        "0, 0, false, 1061, 20, 1, 30735-17a.html",
        "0, 1, false, 1463, 100, 1, 30735-17a.html",
        "0, 1, true, 2510, 50, 1, 30735-17a.html",
        "0, 2, false, 736, 20, 1, 30735-17a.html",
        "0, 3, false, 735, 3, 1, 30735-17a.html",
        "3, 0, false, 1061, 20, 4, 30735-17a.html",
        "4, 0, false, 1061, 25, 5, 30735-18b.html",
        "4, 1, false, 1463, 200, 5, 30735-18b.html",
        "4, 1, true, 2510, 100, 5, 30735-18b.html",
        "4, 2, false, 736, 20, 5, 30735-18b.html",
        "4, 3, false, 735, 3, 5, 30735-18b.html",
        "7, 0, false, 1061, 25, 8, 30735-18b.html",
        "8, 0, false, 1061, 50, 0, 30735-19b.html",
        "8, 1, false, 1463, 400, 0, 30735-19b.html",
        "8, 1, true, 2510, 200, 0, 30735-19b.html",
        "8, 2, false, 736, 30, 0, 30735-19b.html",
        "8, 3, false, 735, 4, 0, 30735-19b.html"
    })
    void claws_shouldBringSupplies_theBetterTheMoreEyes(
            int eyes, int draw, boolean isAMystic, int item, long count, long eyesLeft, String page) {
        started();
        bag.with(CLAW, 19);
        hold(EYE, eyes);
        when(random.nextInt(4)).thenReturn(draw);
        when(player.isInCategory(CategoryType.MAGE_GROUP)).thenReturn(isAMystic);
        when(player.isInCategory(CategoryType.FIGHTER_GROUP)).thenReturn(!isAMystic);

        clickTwice(SOPHYA, "30735-16.html");

        assertThat(bag.count(player, CLAW)).isEqualTo(9);
        assertThat(bag.count(player, EYE)).isEqualTo(eyesLeft);
        assertThat(bag.count(player, item)).isEqualTo(count);
        assertThat(bag.content()).hasSize(eyesLeft == 0 ? 2 : 3);
        assertThat(play.pagesOf(player)).containsExactly(page, "30735-16.html");
    }

    @ParameterizedTest(name = "a draw of {0}, then of {1}")
    @CsvSource({
        "0, 32, 3444, 30736-04a.html",
        "39, 33, 3445, 30736-04b.html",
        "39, 65, 3445, 30736-04b.html",
        "39, 66, 3446, 30736-04c.html",
        "39, 99, 3446, 30736-04c.html",
        "40, 0, 3447, 30736-04d.html",
        "59, 33, 3448, 30736-04e.html",
        "59, 66, 3449, 30736-04f.html",
        "60, 0, 3450, 30736-04g.html",
        "69, 33, 3451, 30736-04h.html",
        "69, 66, 3452, 30736-04i.html",
        "70, 0, 3453, 30736-04j.html",
        "74, 33, 3454, 30736-04k.html",
        "74, 66, 3455, 30736-04l.html",
        "75, 0, 3456, 30736-04m.html",
        "75, 99, 3456, 30736-04m.html"
    })
    void reedfoot_shouldFindGoodsInABox(int draw, int place, int item, String page) {
        started();
        bag.with(FIRST_BOX, 1).with(ADENA, 1_000);
        when(random.nextInt(100)).thenReturn(draw, place);

        clickTwice(REEDFOOT, "30736-03.html");

        assertThat(bag.content()).isEqualTo(Map.of(item, 1L, ADENA, 350L));
        assertThat(play.pagesOf(player)).containsExactly(page, "30736-05.html");
    }

    @ParameterizedTest(name = "a draw of {0}, {1}, then of {2}")
    @CsvSource({
        "76, 0, 0, 3457, 30736-04n.html",
        "76, 49, 1, 3458, 30736-04n.html",
        "99, 49, 2, 3459, 30736-04n.html",
        "99, 49, 3, 3460, 30736-04n.html",
        "76, 50, 0, 3462, 30736-04o.html",
        "76, 50, 1, 3463, 30736-04o.html",
        "99, 99, 2, 3464, 30736-04o.html",
        "99, 99, 3, 3465, 30736-04o.html"
    })
    void reedfoot_shouldFindAPieceOfARelicInABox(int draw, int relic, int place, int piece, String page) {
        started();
        bag.with(FIRST_BOX, 1).with(ADENA, 650);
        when(random.nextInt(100)).thenReturn(draw, relic);
        when(random.nextInt(4)).thenReturn(place);

        play.click(player, REEDFOOT, "30736-03.html");

        assertThat(bag.content()).isEqualTo(Map.of(piece, 1L));
        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void reedfoot_shouldLeaveTheBox_toWhoCannotPay() {
        started();
        bag.with(FIRST_BOX, 1).with(ADENA, 649);

        play.talk(player, REEDFOOT);
        play.click(player, REEDFOOT, "30736-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(FIRST_BOX, 1L, ADENA, 649L));
        bag.takeAll(player, FIRST_BOX);
        play.click(player, REEDFOOT, "30736-03.html");
        play.talk(player, REEDFOOT);

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 649L));
        assertThat(play.pagesOf(player))
                .containsExactly("30736-02.html", "30736-03.html", "30736-05.html", "30736-01.html");
    }

    @ParameterizedTest(name = "the NPC {0}")
    @CsvSource({"30736, 30736-03.html", "30737, 30737-06.html"})
    void boxes_shouldBeTakenOneByOne(int npc, String link) {
        started();
        bag.with(3440, 1).with(3441, 1).with(3442, 1).with(3443, 1).with(ADENA, 5_000);

        for (int box = 3440; box <= 3443; box++) {
            assertThat(bag.has(player, box)).isTrue();
            play.click(player, npc, link);
            assertThat(bag.has(player, box)).isFalse();
            if (box < 3443) {
                assertThat(bag.has(player, box + 1)).isTrue();
            }
        }
    }

    @Test
    void reedfoot_shouldSellThreeNews_dearerEachTime_untilTheNextPay() {
        started();
        bag.with(ADENA, 1_300).with(UNDEAD_ORDER, 1);
        when(random.nextInt(20)).thenReturn(0, 1, 19, 7);

        play.click(player, REEDFOOT, "30736-07.html");
        assertThat(bag.count(player, ADENA)).isEqualTo(1_100);
        play.click(player, REEDFOOT, "30736-07.html");
        assertThat(bag.count(player, ADENA)).isEqualTo(700);
        play.click(player, REEDFOOT, "30736-07.html");
        assertThat(bag.count(player, ADENA)).isEqualTo(100);
        play.click(player, REEDFOOT, "30736-07.html");
        assertThat(bag.count(player, ADENA)).isEqualTo(100);
        bag.with(ASH, 10);
        play.talk(player, SOPHYA);
        play.click(player, REEDFOOT, "30736-07.html");

        assertThat(bag.count(player, ADENA)).isEqualTo(250);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30736-08a.html",
                        "30736-08b.html",
                        "30736-08t.html",
                        "30736-08.html",
                        "30735-22.html",
                        "30736-08h.html");
    }

    @ParameterizedTest(name = "{0} news before, {1} adena")
    @CsvSource({"0, 199", "1, 399", "2, 599"})
    void reedfoot_shouldKeepNewsToHimself_whenThePriceIsNotThere(int before, int adena) {
        started();
        for (int news = 0; news < before; news++) {
            bag.with(ADENA, 200 * (news + 1));
            play.click(player, REEDFOOT, "30736-07.html");
        }
        bag.with(ADENA, adena);

        play.click(player, REEDFOOT, "30736-07.html");

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, (long) adena));
        assertThat(play.pagesOf(player)).hasSize(before + 1).last().isEqualTo("30736-07.html");
    }

    @ParameterizedTest(name = "{0} coins before")
    @CsvSource({
        "0, 1, 100, 30737-03.html",
        "38, 39, 100, 30737-03.html",
        "39, 40, 200, 30737-04.html",
        "78, 79, 200, 30737-04.html",
        "79, 80, 300, 30737-05.html",
        "80, 0, 100, 30737-03.html"
    })
    void morgon_shouldPayBetter_theMoreCoinsThereAre(int before, long after, long adena, String page) {
        started();
        bag.with(FIRST_BOX, 1);
        hold(COIN, before);

        play.talk(player, MORGON);
        clickTwice(MORGON, "30737-06.html");
        play.talk(player, MORGON);

        assertThat(bag.has(player, FIRST_BOX)).isFalse();
        assertThat(bag.count(player, COIN)).isEqualTo(after);
        assertThat(bag.count(player, ADENA)).isEqualTo(adena);
        assertThat(play.pagesOf(player)).containsExactly("30737-02.html", page, "30737-06.html", "30737-01.html");
    }

    @ParameterizedTest(name = "the relic {1} with a draw of {5}")
    @CsvSource({
        "3457, 3461, 30471-03.html, 30471-04.html, 1, 49",
        "3457, 3461, 30471-03.html, 30471-05.html, 0, 50",
        "3462, 3466, 30471-06.html, 30471-07.html, 1, 49",
        "3462, 3466, 30471-06.html, 30471-08.html, 0, 50"
    })
    void rupio_shouldRestoreARelic_orBreakIt(
            int firstPiece, int whole, String link, String page, long restored, int draw) {
        started();
        for (int piece = firstPiece; piece < firstPiece + 4; piece++) {
            bag.with(piece, piece == firstPiece ? 2 : 1);
        }
        when(random.nextInt(100)).thenReturn(draw);

        play.talk(player, RUPIO);
        clickTwice(RUPIO, link);

        assertThat(bag.count(player, whole)).isEqualTo(restored);
        assertThat(bag.count(player, firstPiece)).isEqualTo(1);
        assertThat(bag.content()).hasSize(restored == 1 ? 2 : 1);
        assertThat(play.pagesOf(player)).containsExactly("30471-02.html", page, link);
    }

    @ParameterizedTest(name = "without the piece {0}")
    @CsvSource({
        "3457, 3457, 30471-03.html",
        "3458, 3457, 30471-03.html",
        "3459, 3457, 30471-03.html",
        "3460, 3457, 30471-03.html",
        "3462, 3462, 30471-06.html",
        "3463, 3462, 30471-06.html",
        "3464, 3462, 30471-06.html",
        "3465, 3462, 30471-06.html"
    })
    void rupio_shouldAskForAllFourPieces(int missing, int firstPiece, String link) {
        started();
        for (int piece = firstPiece; piece < firstPiece + 4; piece++) {
            bag.with(piece, 1);
        }
        bag.takeAll(player, missing);
        final Map<Integer, Long> held = bag.content();
        when(random.nextInt(100)).thenReturn(0);

        play.click(player, RUPIO, link);

        assertThat(bag.content()).isEqualTo(held);
        assertThat(play.pagesOf(player)).containsExactly(link);
    }

    @ParameterizedTest(name = "the collector {0}")
    @CsvSource({"30130, 3457, 3461", "30531, 3462, 3466"})
    void collector_shouldPayForAWholeRelic_onceForEach(int collector, int firstPiece, int whole) {
        started();

        play.talk(player, collector);
        play.click(player, collector, collector + "-04.html");
        for (int piece = firstPiece; piece < firstPiece + 4; piece++) {
            bag.with(piece, 1);
            play.talk(player, collector);
            bag.takeAll(player, piece);
        }
        bag.with(whole, 2);
        play.talk(player, collector);
        play.click(player, collector, collector + "-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(whole, 1L, ADENA, 30_000L));
        clickTwice(collector, collector + "-04.html");

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 60_000L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        collector + "-01.html",
                        "noquest.htm",
                        collector + "-02.html",
                        collector + "-02.html",
                        collector + "-02.html",
                        collector + "-02.html",
                        collector + "-03.html",
                        collector + "-04.html",
                        collector + "-04.html",
                        "noquest.htm");
    }

    @ParameterizedTest(name = "the piece {0}")
    @ValueSource(ints = {3457, 3458, 3459, 3460, 3462, 3463, 3464, 3465})
    void rupio_shouldOfferHisHelp_forAnyPiece(int piece) {
        started();

        play.talk(player, RUPIO);
        bag.with(piece, 1);
        play.talk(player, RUPIO);

        assertThat(play.pagesOf(player)).containsExactly("30471-01.html", "30471-02.html");
    }

    @Test
    void leaving_shouldPayOnce_andCostTheMark() {
        when(player.getLevel()).thenReturn(25);
        started();

        play.click(player, SOPHYA, "30735-26.html");
        assertThat(bag.content()).isEmpty();
        bag.with(MARK, 1);
        play.click(player, SOPHYA, "30735-26.html");
        // The end of the quest takes its items, which the bag of the test does not know.
        bag.takeAll(player, MARK);
        play.click(player, SOPHYA, "30735-26.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 12_400L));
        play.talk(player, SOPHYA);
        bag.with(MARK, 1);
        play.talk(player, SOPHYA);
        play.click(player, SOPHYA, "30735-04.htm");

        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
        assertThat(play.pagesOf(player))
                .containsExactly("noquest.htm", "30735-26.html", "30735-02.htm", "30735-03.htm", "30735-04.htm");
    }

    @ParameterizedTest(name = "the NPC {0}")
    @CsvSource({
        "30735, 30735-14.html",
        "30736, 30736-01.html",
        "30737, 30737-01.html",
        "30471, 30471-01.html",
        "30130, 30130-01.html",
        "30531, 30531-01.html"
    })
    void npc_shouldHaveAWord_forWhoHasAnEmptyBag(int npc, String page) {
        started();

        play.talk(player, npc);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    /** The old quest could give several orders. */
    @Test
    void sophya_shouldPayAlso_whoHasTwoOrders() {
        started();
        bag.with(UNDEAD_ORDER, 1).with(DELU_ORDER, 1).with(ASH, 2);

        play.talk(player, SOPHYA);
        play.click(player, SOPHYA, "30735-20.html");

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 70L));
        assertThat(play.pagesOf(player)).containsExactly("30735-22.html", "30735-20.html");
    }

    /** What a quest names as its items is taken when it ends. */
    @Test
    void end_shouldTakeEveryItemOfTheQuest() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken)
                .containsExactlyInAnyOrder(
                        1369, 3440, 3441, 3442, 3443, 3457, 3458, 3459, 3460, 3461, 3462, 3463, 3464, 3465, 3466, 3671,
                        3672, 3673, 3674, 3675, 3676, 3677, 3848, 3849, 3850, 3851);
    }

    @ParameterizedTest(name = "the monster {0}")
    @ValueSource(ints = {20160, 20207, 20251, 20157})
    void trophy_shouldBeOfTheKiller_notOfTheParty(int monster) {
        started();
        bag.with(3671, 1).with(3672, 1).with(3673, 1).with(3674, 1);
        final Map<Integer, Long> held = bag.content();
        final Player friend = player(12);
        join(friend, List.of(friend, player));

        for (int kill = 0; kill < 5; kill++) {
            play.kill(friend, monster);
        }

        assertThat(bag.content()).isEqualTo(held);
    }

    /** Leaves the order in the bag and nothing else. */
    private Attackable bringAnAvenger(int monster, int order) {
        bag.takeAll(player, order);
        bag.with(order, 1);
        final Map<Integer, Long> held = bag.content();
        when(random.nextInt(100)).thenReturn(0);
        play.kill(player, monster);
        when(random.nextInt(100)).thenReturn(99);
        bag.content().keySet().stream()
                .filter(item -> !held.containsKey(item))
                .forEach(item -> bag.takeAll(player, item));
        return avengers.getLast();
    }

    /** Of nothing the bag knows nothing. */
    private void hold(int item, int count) {
        if (count > 0) {
            bag.with(item, count);
        }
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

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private void started() {
        play.startQuest(player, NAME, 1);
    }
}
