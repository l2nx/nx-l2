/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00417_PathOfTheScavenger;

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
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00417_PathOfTheScavengerTest {
    private static final String NAME = "Q00417_PathOfTheScavenger";
    private static final int RAUT = 30316;
    private static final int SHARI = 30517;
    private static final int MION = 30519;
    private static final int PIPI = 30524;
    private static final int ZIMENF = 30538;
    private static final int TOMA = 30556;
    private static final int TORAI = 30557;
    private static final int YASENI = 31958;
    private static final int RING = 1642;
    private static final int LETTER_OF_PIPI = 1643;
    private static final int SCROLL = 1644;
    private static final int UNDIES = 1645;
    private static final int LETTER_OF_MION = 1646;
    private static final int AXE = 1648;
    private static final int POTION = 1649;
    private static final int PAY_OF_SHARI = 1651;
    private static final int BEAR_PICTURE = 1653;
    private static final int TARANTULA_PICTURE = 1654;
    private static final int JAR = 1655;
    private static final int BEAD = 1656;
    private static final int PARCEL_FOR_RAUT = 1657;
    private static final int PARCEL_FOR_YASENI = 8543;
    private static final int ADENA = 57;
    private static final int TARANTULA = 20403;
    private static final int HUNTER_BEAR = 20777;
    private static final int HONEY_BEAR = 27058;

    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final List<Attackable> called = new ArrayList<>();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        doNothing().when(quests).celebrate(any());
        when(spawns.summonNear(anyInt(), any())).thenAnswer(call -> {
            called.add(play.npc(call.getArgument(0)));
            return called.getLast();
        });
        play = new ScriptPlay(new Q00417_PathOfTheScavenger(quests, bag, spawns, ScriptPlay.timers()));
        player = play.player();
        when(player.getObjectId()).thenReturn(11);
        when(player.getLevel()).thenReturn(18);
        when(player.getPlayerClass()).thenReturn(PlayerClass.DWARVEN_FIGHTER);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "{0}, level {1}, rings {2}")
    @CsvSource({
        "DWARVEN_FIGHTER, 18, 0, 30524-05.htm",
        "DWARVEN_FIGHTER, 17, 0, 30524-02.htm",
        "DWARVEN_FIGHTER, 18, 1, 30524-04.htm",
        "SCAVENGER, 40, 0, 30524-02a.htm",
        "FIGHTER, 18, 0, 30524-08.htm"
    })
    void pipi_shouldSendADwarvenFighterFromLevel18(PlayerClass classId, int level, int rings, String answer) {
        when(player.getPlayerClass()).thenReturn(classId);
        when(player.getLevel()).thenReturn(level);
        if (rings > 0) {
            bag.with(RING, rings);
        }

        play.talk(player, PIPI);
        play.click(player, PIPI, "ACCEPT");

        assertThat(play.pagesOf(player)).containsExactly("30524-01.htm", answer);
        assertThat(bag.count(player, LETTER_OF_PIPI)).isEqualTo(answer.equals("30524-05.htm") ? 1 : 0);
    }

    @Test
    void pipi_shouldMakeFunOfABeginner() {
        when(player.getLevel()).thenReturn(17);

        play.click(player, PIPI, "ACCEPT");
        play.click(player, PIPI, "30524-03.html");

        assertThat(play.pagesOf(player)).containsExactly("30524-02.htm", "30524-03.html");
    }

    @ParameterizedTest(name = "the draw {0}")
    @CsvSource({
        "0, 30519-02.html, 1649, 30538, 1652, 30538-01.html, 30538-03.html",
        "1, 30519-03.html, 1648, 30517, 1651, 30517-01.html, 30517-03.html",
        "2, 30519-04.html, 1647, 30525, 1650, 30525-01.html, 30525-03.html"
    })
    void mion_shouldSendToOneOfThreeCustomers(
            int draw, String errand, int goods, int customer, int pay, String thanks, String paid) {
        play.startQuest(player, NAME, 1);

        play.talk(player, MION);
        assertThat(step()).isEqualTo(1);
        talkTwice(PIPI);
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_PIPI, 1L));
        play.talk(player, MION);
        assertThat(step()).isEqualTo(2);
        click(draw, "reply_1");
        click(draw, "reply_1");
        assertThat(bag.content()).isEqualTo(Map.of(goods, 1L));
        play.talk(player, PIPI);
        talkTwice(customer);
        assertThat(bag.content()).isEqualTo(Map.of(pay, 1L));
        play.talk(player, MION);

        assertThat(step()).isEqualTo(2);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "noquest.htm",
                        "30524-06.html",
                        "30524-06.html",
                        "30519-01.html",
                        errand,
                        "noquest.htm",
                        "30524-07.html",
                        thanks,
                        paid,
                        "30519-12.html");
    }

    @Test
    void mion_shouldGiveIn_afterFiveDeliveries() {
        play.startQuest(player, NAME, 2);
        bag.with(LETTER_OF_PIPI, 1);

        click(1, "reply_1");
        for (int delivery = 1; delivery <= 5; delivery++) {
            assertThat(step()).isEqualTo(delivery <= 3 ? 2 : 3);
            play.talk(player, SHARI);
            assertThat(bag.content()).isEqualTo(Map.of(PAY_OF_SHARI, 1L));
            play.talk(player, MION);
            if (delivery < 5) {
                click(1, "reply_4");
                assertThat(bag.content()).isEqualTo(Map.of(AXE, 1L));
            }
        }

        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_MION, 1L));
        assertThat(step()).isEqualTo(4);
        play.talk(player, MION);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30519-03.html",
                        "30517-01.html",
                        "30519-12.html",
                        "30519-03.html",
                        "30517-01.html",
                        "30519-12.html",
                        "30519-03.html",
                        "30517-02.html",
                        "30519-12.html",
                        "30519-03.html",
                        "30517-02.html",
                        "30519-12.html",
                        "30519-03.html",
                        "30517-02.html",
                        "30519-15.html",
                        "30519-13.html");
    }

    @Test
    void mion_shouldGiveIn_whenAPlayerWhoKnowsBetterRefusesTwiceMore() {
        play.startQuest(player, NAME, 2);
        bag.with(POTION, 1);

        play.talk(player, MION);
        play.click(player, MION, "30519-07.html");
        play.talk(player, MION);
        for (int refusal = 0; refusal < 3; refusal++) {
            play.click(player, MION, "reply_3");
        }
        assertThat(bag.content()).isEqualTo(Map.of(POTION, 1L));
        assertThat(step()).isEqualTo(2);
        for (int delivery = 0; delivery < 2; delivery++) {
            play.talk(player, ZIMENF);
            click(0, "reply_4");
        }
        play.talk(player, ZIMENF);
        assertThat(step()).isEqualTo(3);
        play.click(player, MION, "reply_3");
        click(0, "reply_4");
        play.talk(player, MION);
        play.click(player, MION, "reply_3");
        assertThat(bag.content()).isEqualTo(Map.of(POTION, 1L));
        play.click(player, MION, "reply_3");
        play.click(player, MION, "reply_3");

        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_MION, 1L));
        assertThat(step()).isEqualTo(4);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30519-05.html",
                        "30519-07.html",
                        "30519-08.html",
                        "30519-07.html",
                        "30519-07.html",
                        "30519-07.html",
                        "30538-01.html",
                        "30519-02.html",
                        "30538-01.html",
                        "30519-02.html",
                        "30538-02.html",
                        "noquest.htm",
                        "30519-02.html",
                        "30519-08.html",
                        "30519-09.html",
                        "30519-10.html");
    }

    @Test
    void mion_shouldTakeAYesAsItComes_andSendAgainWhoHasLostTheGoods() {
        play.startQuest(player, NAME, 3);

        play.talk(player, MION);
        click(0, "reply_1");
        click(0, "reply_2");
        click(1, "reply_2");
        play.click(player, MION, "30519-06.html");

        assertThat(play.pagesOf(player))
                .containsExactly("30519-01.html", "30519-02.html", "30519-06.html", "30519-11.html", "30519-06.html");
        assertThat(bag.content()).isEqualTo(Map.of(POTION, 1L));
    }

    @ParameterizedTest(name = "after {0} hunter bears, the draw {1}")
    @CsvSource({"0, 0, false", "1, 19, true", "1, 20, false", "3, 59, true", "3, 60, false", "5, 99, true"})
    void honeyBear_shouldBecomeMoreLikely_withEachHunterBear(int before, int draw, boolean comes) {
        play.startQuest(player, NAME, 5);

        for (int killed = 0; killed < before; killed++) {
            slayAHunterBear(99);
        }
        assertThat(called).isEmpty();
        slayAHunterBear(draw);

        assertThat(called).hasSize(comes ? 1 : 0);
    }

    @Test
    void hunterBears_shouldCountAnew_onceAHoneyBearHasCome() {
        play.startQuest(player, NAME, 5);
        callAHoneyBear();

        slayAHunterBear(0);
        assertThat(called).hasSize(1);
        slayAHunterBear(0);

        assertThat(called).extracting(Attackable::getId).containsExactly(HONEY_BEAR, HONEY_BEAR);
    }

    @Test
    void hunterBear_shouldNotCount_whenAnotherOneHelps_orTheJarsAreFull() {
        play.startQuest(player, NAME, 5);
        slayAHunterBear(99);
        final Player friend = friend(5);

        final Attackable helped = play.npc(HUNTER_BEAR);
        play.attack(player, helped, false);
        play.attack(friend, helped, false);
        withDraw(0, () -> play.kill(player, helped));
        bag.with(JAR, 5);
        slayAHunterBear(0);
        assertThat(called).isEmpty();
        bag.takeAll(player, JAR);
        slayAHunterBear(0);

        assertThat(called).hasSize(1);
    }

    @Test
    void honey_shouldComeFromASpoiledHoneyBear_ofWhoHasCalledIt() {
        play.startQuest(player, NAME, 5);
        final Player friend = friend(5);
        callAHoneyBear();
        final Attackable bear = called.getLast();

        play.kill(player, bear);
        spoil(bear, friend);
        play.kill(friend, bear);
        assertThat(bag.content()).isEmpty();
        spoil(bear, player);
        play.kill(friend, bear);
        assertThat(bag.content()).isEmpty();
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(friend, player)))
                .when(party)
                .collectMembers(any());
        when(friend.getParty()).thenReturn(party);
        play.kill(friend, bear);

        assertThat(bag.content()).isEqualTo(Map.of(JAR, 1L));
        assertThat(bag.chanceOf(JAR)).isEqualTo(1.0);
    }

    @Test
    void honeyBear_shouldLeaveAfterTenMinutes_butNotWhenItIsDead() {
        play.startQuest(player, NAME, 5);
        bag.with(JAR, 4);
        callAHoneyBear();
        play.pass(Duration.ofSeconds(599));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(called.getFirst());

        callAHoneyBear();
        final Attackable dead = called.getLast();
        when(dead.isDead()).thenReturn(true);
        play.pass(Duration.ofMinutes(10));
        verify(spawns, never()).despawn(dead);
        spoil(dead, player);
        play.kill(player, dead);

        assertThat(bag.content()).isEqualTo(Map.of(JAR, 5L));
        assertThat(step()).isEqualTo(6);
    }

    @ParameterizedTest(name = "the tarantula {0}")
    @ValueSource(ints = {TARANTULA, 20508})
    void tarantula_shouldGiveItsBead_toWhoStruckItFirst_whenItIsSpoiled(int tarantula) {
        play.startQuest(player, NAME, 7);
        bag.with(BEAD, 18);
        final Player friend = friend(7);

        final Attackable unspoiled = play.npc(tarantula);
        play.attack(player, unspoiled, false);
        play.kill(player, unspoiled);
        final Attackable ofTheFriend = play.npc(tarantula);
        spoil(ofTheFriend, player);
        play.attack(friend, ofTheFriend, false);
        play.attack(player, ofTheFriend, false);
        play.kill(player, ofTheFriend);
        assertThat(bag.content()).isEqualTo(Map.of(BEAD, 18L));
        for (int kill = 0; kill < 3; kill++) {
            final Attackable own = play.npc(tarantula);
            spoil(own, player);
            play.attack(player, own, false);
            play.attack(friend, own, false);
            play.kill(player, own);
            assertThat(step()).isEqualTo(kill == 0 ? 7 : 8);
        }

        assertThat(bag.content()).isEqualTo(Map.of(BEAD, 20L));
        assertThat(bag.chanceOf(BEAD)).isEqualTo(1.0);
    }

    @Test
    void stranger_shouldTakeNoMonsterAway_withTheFirstBlow() {
        play.startQuest(player, NAME, 7);
        final Player stranger = play.player();
        when(stranger.getObjectId()).thenReturn(13);
        final Attackable tarantula = play.npc(TARANTULA);
        spoil(tarantula, player);

        play.attack(stranger, tarantula, false);
        play.attack(player, tarantula, false);
        play.kill(player, tarantula);
        assertThat(bag.content()).isEqualTo(Map.of(BEAD, 1L));

        play.startQuest(player, NAME, 5);
        slayAHunterBear(99);
        final Attackable bear = play.npc(HUNTER_BEAR);
        play.attack(stranger, bear, false);
        play.attack(player, bear, false);
        withDraw(0, () -> play.kill(player, bear));

        assertThat(called).hasSize(1);
    }

    @Test
    void toma_shouldWantTheHoneyAndTheBeads() {
        play.startQuest(player, NAME, 4);

        play.talk(player, TOMA);
        talkTwice(MION);
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_OF_MION, 1L));
        talkTwice(TOMA);
        assertThat(bag.content()).isEqualTo(Map.of(BEAR_PICTURE, 1L));
        assertThat(step()).isEqualTo(5);
        play.talk(player, MION);
        bag.with(JAR, 4);
        play.talk(player, TOMA);
        bag.with(JAR, 1);
        talkTwice(TOMA);
        assertThat(bag.content()).isEqualTo(Map.of(TARANTULA_PICTURE, 1L));
        assertThat(step()).isEqualTo(7);
        bag.with(BEAD, 19);
        play.talk(player, TOMA);
        play.click(player, TOMA, "30556-05b.html");
        play.click(player, TOMA, "30556-06b.html");

        assertThat(bag.count(player, BEAD)).isEqualTo(19);
        assertThat(step()).isEqualTo(7);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "noquest.htm",
                        "30519-13.html",
                        "30519-13.html",
                        "30556-01.html",
                        "30556-02.html",
                        "30519-14.html",
                        "30556-02.html",
                        "30556-03.html",
                        "30556-04.html",
                        "30556-04.html",
                        "noquest.htm",
                        "noquest.htm");
    }

    @ParameterizedTest(name = "the answer {0} at level {1}")
    @CsvSource({
        "30316-02.html, 18, 295862, 24404",
        "30316-03.html, 19, 228064, 21055",
        "30316-02.html, 20, 160267, 17706",
        "30316-02.html, 30, 160267, 17706"
    })
    void raut_shouldPayForHisNephew_once(String answer, int level, long experience, int sp) {
        when(player.getLevel()).thenReturn(level);
        play.startQuest(player, NAME, 8);
        bag.with(TARANTULA_PICTURE, 1).with(BEAD, 20);
        final Attackable torai = play.npc(TORAI);

        play.talk(player, TOMA);
        play.click(player, TOMA, "30556-05b.html");
        play.click(player, TOMA, "30556-06b.html");
        play.talk(player, TOMA);
        assertThat(bag.content()).isEqualTo(Map.of(PARCEL_FOR_RAUT, 1L));
        assertThat(step()).isEqualTo(9);
        play.talk(player, RAUT);
        play.click(player, RAUT, answer);
        play.click(player, RAUT, answer);
        play.talk(player, RAUT);
        assertThat(bag.content()).isEqualTo(Map.of(SCROLL, 1L));
        assertThat(step()).isEqualTo(10);
        play.talk(player, TOMA);
        play.talk(player, torai);
        play.click(player, torai, "30557-02.html");
        verify(spawns, never()).despawn(any());
        play.click(player, torai, "30557-03.html");
        play.click(player, torai, "30557-03.html");
        verify(spawns).despawn(torai);
        assertThat(bag.content()).isEqualTo(Map.of(UNDIES, 1L));
        assertThat(step()).isEqualTo(11);
        bag.takeAll(player, UNDIES);
        play.talk(player, RAUT);
        play.talk(player, TORAI);
        talkTwice(RAUT);
        play.talk(player, PIPI);

        verify(quests).rewardExperience(player, experience, sp);
        assertThat(bag.content()).containsEntry(ADENA, 81_900L).containsEntry(RING, 1L);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30556-05a.html",
                        "30556-05b.html",
                        "30556-06a.html",
                        "30316-01.html",
                        answer,
                        "30316-04.html",
                        "30556-07.html",
                        "30557-01.html",
                        "30557-02.html",
                        "30557-03.html",
                        "noquest.htm",
                        "30557-03.html",
                        "30316-05.html",
                        "noquest.htm",
                        "30524-04.htm");
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"18, 591724, 48808", "19, 456128, 42110", "20, 320534, 35412", "30, 320534, 35412"})
    void yaseni_shouldPayForTheBeads_once(int level, long experience, int sp) {
        when(player.getLevel()).thenReturn(level);
        play.startQuest(player, NAME, 8);
        bag.with(TARANTULA_PICTURE, 1).with(BEAD, 20);

        play.click(player, TOMA, "30556-06b.html");
        play.click(player, TOMA, "30556-06b.html");
        assertThat(bag.content()).isEqualTo(Map.of(PARCEL_FOR_YASENI, 1L));
        assertThat(step()).isEqualTo(12);
        bag.takeAll(player, PARCEL_FOR_YASENI);
        play.talk(player, YASENI);
        play.click(player, YASENI, "31958-02.html");
        play.talk(player, TOMA);
        play.talk(player, YASENI);
        play.click(player, YASENI, "31958-02.html");
        play.click(player, YASENI, "31958-02.html");

        verify(quests).rewardExperience(player, experience, sp);
        assertThat(bag.content()).containsEntry(ADENA, 163_800L).containsEntry(RING, 1L);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30556-06b.html",
                        "noquest.htm",
                        "noquest.htm",
                        "30556-06c.html",
                        "31958-01.html",
                        "31958-02.html");
    }

    private void callAHoneyBear() {
        slayAHunterBear(99);
        slayAHunterBear(0);
    }

    private void slayAHunterBear(int draw) {
        final Attackable bear = play.npc(HUNTER_BEAR);
        play.attack(player, bear, false);
        withDraw(draw, () -> play.kill(player, bear));
    }

    private void click(int draw, String link) {
        withDraw(draw, () -> play.click(player, MION, link));
    }

    private static void withDraw(int draw, Runnable action) {
        final RandomGenerator random = mock(RandomGenerator.class);
        when(random.nextInt(anyInt())).thenReturn(draw);
        try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS)) {
            clock.when(ClockBridge::random).thenReturn(random);
            action.run();
        }
    }

    private static void spoil(Attackable npc, Player spoiler) {
        when(npc.isSpoiledFor(spoiler)).thenReturn(true);
    }

    private Player friend(int step) {
        final Player friend = play.player();
        when(friend.getObjectId()).thenReturn(12);
        play.startQuest(friend, NAME, step);
        return friend;
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
