/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00232_TestOfTheLord;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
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
class Q00232_TestOfTheLordTest {
    private static final String NAME = "Q00232_TestOfTheLord";
    private static final int SOMAK = 30510;
    private static final int MANAKIA = 30515;
    private static final int JAKAL = 30558;
    private static final int SUMARI = 30564;
    private static final int KAKAI = 30565;
    private static final int VARKEES = 30566;
    private static final int TANTUS = 30567;
    private static final int HATOS = 30568;
    private static final int FIRST_ORC = 30643;
    private static final int MARTANKUS = 30649;
    private static final int MARSH_SPIDER = 20233;
    private static final int BREKA_SHAMAN = 20269;
    private static final int TIMAK_ORC = 20583;
    private static final int RAGNA_SEER = 20779;
    private static final int MARK = 3390;
    private static final int ORDEAL_NECKLACE = 3391;
    private static final int TANTUS_CHARM = 3393;
    private static final int HATOS_CHARM = 3394;
    private static final int TAKUNA_CHARM = 3395;
    private static final int HUGE_FANG = 3400;
    private static final int TOTEM_OF_HATOS = 3404;
    private static final int BLADE = 3405;
    private static final int AXE = 3406;
    private static final int FEELER = 3407;
    private static final int FEET = 3408;
    private static final int BROOCH = 3409;
    private static final int WOODCARVING = 3411;
    private static final int BEAR_NECKLACE = 3412;
    private static final int MARTANKUS_CHARM = 3413;
    private static final int HEAD = 3414;
    private static final int NOTICE = 3415;
    private static final int FLAME = 3416;
    private static final int ARROW = 1341;
    private static final int DIAMOND = 7562;
    private static final int ADENA = 57;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private ScriptPlay play;
    private Player player;
    /** {@code null} until he has come. */
    private Attackable firstOrc;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            firstOrc = play.npc(call.getArgument(0));
            return firstOrc;
        });
        doAnswer(call -> {
                    when(call.<Npc>getArgument(0).isDecayed()).thenReturn(true);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        play = new ScriptPlay(new Q00232_TestOfTheLord(quests, bag, spawns, ScriptPlay.timers()));
        player = play.player();
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "{0}, {1} of level {2}")
    @CsvSource({
        "HUMAN, WIZARD, 39, 30565-01.html",
        "ORC, ORC_MONK, 39, 30565-02.html",
        "ORC, ORC_SHAMAN, 38, 30565-03.html",
        "ORC, ORC_SHAMAN, 39, 30565-04.htm"
    })
    void kakai_shouldAskOrcShamansOfLevel39(Race race, PlayerClass type, int level, String page) {
        be(race, type, level);

        play.talk(player, KAKAI);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void yes_shouldGiveTheNecklaceAndTheDiamonds() {
        be(Race.ORC, PlayerClass.ORC_SHAMAN, 39);

        clickTwice(KAKAI, "ACCEPT");

        assertThat(bag.content()).isEqualTo(Map.of(ORDEAL_NECKLACE, 1L, DIAMOND, 92L));
        assertThat(play.pagesOf(player)).containsExactly("30565-05b.htm");
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({
        "20233, 3395, 3407, 2, 10",
        "20269, 3397, 3398, 2, 20",
        "20270, 3397, 3398, 2, 20",
        "20564, 3396, 3410, 1, 20",
        "20583, 3394, 3403, 1, 10",
        "20584, 3394, 3403, 1, 10",
        "20585, 3394, 3403, 1, 10",
        "20586, 3394, 3403, 1, 10",
        "20587, 3394, 3403, 1, 10",
        "20588, 3394, 3403, 1, 10"
    })
    void trophy_shouldComeFromItsMonster_toWhomAChiefHasSent(
            int monster, int order, int trophy, long count, long limit) {
        startedAt(1);

        play.kill(player, monster);
        assertThat(bag.content()).isEmpty();
        bag.with(order, 1);
        play.kill(player, monster);
        assertThat(bag.content()).isEqualTo(Map.of(order, 1L, trophy, count));
        kill(monster, (int) ((limit / count) - 1));

        assertThat(bag.content()).isEqualTo(Map.of(order, 1L, trophy, limit));
        assertThat(bag.chanceOf(trophy)).isEqualTo(1.0);
    }

    @Test
    void spider_shouldGiveItsFeet_afterTheFeelers() {
        startedAt(1);
        bag.with(TAKUNA_CHARM, 1).with(FEELER, 10);

        kill(MARSH_SPIDER, 6);

        assertThat(bag.content()).isEqualTo(Map.of(TAKUNA_CHARM, 1L, FEELER, 10L, FEET, 10L));
        assertThat(bag.chanceOf(FEET)).isEqualTo(1.0);
    }

    /** What a chief wants, one piece short of it, and what he makes of it. */
    @ParameterizedTest(name = "the chief {0} wants {3} of the item {2}")
    @CsvSource({
        "30566, 3392, 3399, 1, 0, 0, 3400",
        "30567, 3393, 3405, 1, 1341, 1000, 3406",
        "30567, 3393, 1341, 1000, 3405, 1, 3406",
        "30568, 3394, 3402, 1, 3403, 10, 3404",
        "30568, 3394, 3403, 10, 3402, 1, 3404",
        "30641, 3395, 3407, 10, 3408, 10, 3409",
        "30641, 3395, 3408, 10, 3407, 10, 3409",
        "30642, 3396, 3410, 20, 0, 0, 3411"
    })
    void chief_shouldGiveHisTotem_forAllTheMaterials(
            int chief, int charm, int material, long wanted, int other, long wantedOfOther, int totem) {
        startedAt(1);

        play.talk(player, chief);
        clickTwice(chief, chief + "-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(charm, 1L));
        if (wanted > 1) {
            bag.with(material, wanted - 1);
        }
        if (other != 0) {
            bag.with(other, wantedOfOther);
        }
        play.talk(player, chief);
        bag.with(material, 1);
        play.talk(player, chief);
        play.talk(player, chief);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        chief + "-01.html",
                        chief + "-02.html",
                        "noquest.htm",
                        chief + "-03.html",
                        chief + "-04.html",
                        chief + "-05.html");
        assertThat(bag.content()).isEqualTo(Map.of(totem, 1L));
        assertThat(step()).isEqualTo(1);
    }

    @ParameterizedTest(name = "without the totem {0}")
    @ValueSource(ints = {HUGE_FANG, TOTEM_OF_HATOS, AXE, BROOCH, WOODCARVING})
    void kakai_shouldWaitForAllFiveTotems(int missing) {
        startedAt(2);
        bag.with(ORDEAL_NECKLACE, 1);
        for (int totem : new int[] {HUGE_FANG, TOTEM_OF_HATOS, AXE, BROOCH, WOODCARVING}) {
            if (totem != missing) {
                bag.with(totem, 1);
            }
        }

        play.talk(player, KAKAI);
        play.click(player, KAKAI, "30565-08.html");
        assertThat(bag.content()).hasSize(5);
        bag.with(missing, 1);
        play.talk(player, KAKAI);
        clickTwice(KAKAI, "30565-08.html");

        assertThat(play.pagesOf(player))
                .containsExactly("30565-06.html", "noquest.htm", "30565-07.html", "30565-08.html");
        assertThat(bag.content()).isEqualTo(Map.of(BEAR_NECKLACE, 1L));
        assertThat(step()).isEqualTo(3);
    }

    /** Each talk twice: the second time gives nothing. */
    @Test
    void lastTotem_shouldSendBackToKakai() {
        startedAt(1);
        bag.with(AXE, 1).with(TOTEM_OF_HATOS, 1).with(BROOCH, 1).with(WOODCARVING, 1);

        play.talk(player, MANAKIA);
        play.click(player, VARKEES, "30566-02.html");
        talkTwice(MANAKIA);
        kill(BREKA_SHAMAN, 9);
        play.talk(player, MANAKIA);
        kill(BREKA_SHAMAN, 2);
        talkTwice(MANAKIA);
        assertThat(step()).isEqualTo(1);
        talkTwice(VARKEES);
        play.talk(player, MANAKIA);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "noquest.htm",
                        "30566-02.html",
                        "30515-01.html",
                        "30515-02.html",
                        "30515-02.html",
                        "30515-03.html",
                        "30515-04.html",
                        "30566-04.html",
                        "30566-05.html",
                        "30515-05.html");
        assertThat(bag.content())
                .isEqualTo(Map.of(AXE, 1L, TOTEM_OF_HATOS, 1L, BROOCH, 1L, WOODCARVING, 1L, HUGE_FANG, 1L));
        assertThat(step()).isEqualTo(2);
    }

    @Test
    void bladeOfTheUrutu_shouldComeFromSomak_forTheLetterOfSumari() {
        startedAt(1);

        play.talk(player, SUMARI);
        bag.with(HATOS_CHARM, 1);
        play.talk(player, SOMAK);
        talkTwice(SUMARI);
        talkTwice(SOMAK);
        play.talk(player, SUMARI);
        kill(TIMAK_ORC, 10);
        play.talk(player, HATOS);
        play.talk(player, SOMAK);
        play.talk(player, SUMARI);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "noquest.htm",
                        "noquest.htm",
                        "30564-01.html",
                        "30564-02.html",
                        "30510-01.html",
                        "30510-02.html",
                        "30564-03.html",
                        "30568-04.html",
                        "30510-03.html",
                        "30564-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(TOTEM_OF_HATOS, 1L));
    }

    @Test
    void jakal_shouldSellOneBladeFor1000Adena_toWhomTantusHasSent() {
        startedAt(1);
        bag.with(ADENA, 999);

        play.click(player, JAKAL, "30558-02.html");
        play.click(player, TANTUS, "30567-02.html");
        play.talk(player, JAKAL);
        play.click(player, JAKAL, "30558-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 999L, TANTUS_CHARM, 1L));
        bag.with(ADENA, 1_002);
        play.talk(player, JAKAL);
        clickTwice(JAKAL, "30558-02.html");
        play.talk(player, JAKAL);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "noquest.htm",
                        "30567-02.html",
                        "30558-03.html",
                        "30558-03a.html",
                        "30558-01.html",
                        "30558-02.html",
                        "noquest.htm",
                        "30558-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 1_001L, TANTUS_CHARM, 1L, BLADE, 1L));
    }

    @Test
    void arrows_shouldBeTakenByTheThousand() {
        startedAt(1);
        bag.with(TANTUS_CHARM, 1).with(BLADE, 1).with(ARROW, 1_500);

        play.talk(player, TANTUS);

        assertThat(bag.content()).isEqualTo(Map.of(AXE, 1L, ARROW, 500L));
    }

    @ParameterizedTest(name = "lost: {0}")
    @ValueSource(ints = {0, NOTICE, HEAD})
    void traitors_shouldLoseANoticeAndAHead_alsoWhenOneIsLost(int lost) {
        startedAt(4);
        bag.with(MARTANKUS_CHARM, 1);

        play.kill(player, 20_778);
        assertThat(bag.content()).isEqualTo(Map.of(MARTANKUS_CHARM, 1L, NOTICE, 1L));
        play.talk(player, MARTANKUS);
        assertThat(step()).isEqualTo(4);
        kill(RAGNA_SEER, 2);
        assertThat(step()).isEqualTo(5);
        if (lost != 0) {
            bag.takeAll(player, lost);
            play.talk(player, MARTANKUS);
            play.kill(player, RAGNA_SEER);
        }
        play.talk(player, MARTANKUS);

        assertThat(play.pagesOf(player)).startsWith("30649-05.html").endsWith("30649-06.html");
        assertThat(bag.content()).isEqualTo(Map.of(FLAME, 1L));
        assertThat(step()).isEqualTo(6);
    }

    @ParameterizedTest(name = "step {0}")
    @ValueSource(ints = {6, 7})
    void lostFlame_shouldBeGivenAgainOnce(int step) {
        play.startQuest(player, NAME, step);

        play.talk(player, MARTANKUS);
        play.talk(player, MARTANKUS);

        assertThat(bag.content()).isEqualTo(Map.of(FLAME, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
    }

    @Test
    void firstOrc_shouldStayTenSeconds_andComeAgain() {
        startedAt(6);
        bag.with(FLAME, 1);
        final Npc martankus = play.npc(MARTANKUS);

        play.click(player, martankus, "30649-07.html");
        play.talk(player, martankus);
        verify(spawns).spawn(FIRST_ORC, new Location(21036, -107690, -3038));
        play.pass(Duration.ofSeconds(9));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(firstOrc);
        play.talk(player, martankus);
        verify(spawns, times(2)).spawn(anyInt(), any());
        play.talk(player, firstOrc);

        assertThat(play.pagesOf(player))
                .containsExactly("30649-07.html", "30649-08.html", "30649-08.html", "30643-01.html");
        assertThat(step()).isEqualTo(7);
    }

    @Test
    void firstOrc_shouldSayNothing_beforeTheTraitorsArePunished() {
        startedAt(4);
        bag.with(MARTANKUS_CHARM, 1);

        play.talk(player, FIRST_ORC);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
        assertThat(step()).isEqualTo(4);
    }

    @ParameterizedTest(name = "at step {0}")
    @ValueSource(ints = {6, 7})
    void kakai_shouldPayOnce_forTheFlame(int step) {
        startedAt(step);

        play.talk(player, KAKAI);
        assertThat(bag.content()).isEmpty();
        bag.with(FLAME, 1);
        talkTwice(KAKAI);

        assertThat(play.pagesOf(player)).startsWith("noquest.htm", "30565-11.html");
        assertThat(bag.content()).isEqualTo(Map.of(FLAME, 1L, MARK, 1L, ADENA, 161_806L));
        verify(quests).rewardExperience(player, 894_888, 61_408);
    }

    private void be(Race race, PlayerClass type, int level) {
        when(player.getRace()).thenReturn(race);
        when(player.getPlayerClass()).thenReturn(type);
        when(player.getLevel()).thenReturn(level);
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
