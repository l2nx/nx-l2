/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00348_AnArrogantSearch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.message.view.RadarChanged;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00348_AnArrogantSearchTest {
    private static final String NAME = "Q00348_AnArrogantSearch";
    private static final int HANELLIN = 30864;
    private static final int GUSTAV = 30760;
    private static final int HARDIN = 30832;
    private static final int IASON = 30969;
    private static final int CORPSE = 30980;

    private static final int ADENA = 57;
    private static final int HEALING_POTION = 1061;
    private static final int ANTIDOTE = 1831;
    private static final int POWERSTONE = 4287;
    private static final int WHITE = 4294;
    private static final int BLOODED = 4295;
    private static final int SHELL = 14857;

    private static final int YINTZU = 20647;
    private static final int SHAMAN = 20828;
    private static final int GUARDIAN_ANGEL = 20830;
    private static final int ANGEL_KILLER = 27184;

    private static final String NOTHING_HERE = "noquest.htm";
    private static final String OFFER = "30864-01.htm";
    private static final String SECRET = "hanellinsSecret";
    private static final Map<Integer, String> SERVED =
            Map.of(GUSTAV, "gustavIsServed", HARDIN, "hardinIsServed", IASON, "iasonIsServed");
    private static final Map<Integer, Long> CLOTHS = Map.of(GUSTAV, 3L, HARDIN, 1L, IASON, 6L);

    @RequiredArgsConstructor
    enum Sought {
        BLOOD(30144, 4288, 30977, 4291, 4398, CORPSE, ANGEL_KILLER, "searchForTheBlood"),
        BOOK(31001, 4289, 30978, 4292, 4397, 30978, 27182, "searchForTheBook"),
        BOUGH(30645, 4290, 30979, 4293, 4399, 30979, 27183, "searchForTheBough");

        private final int keeper;
        private final int letter;
        private final int ark;
        private final int key;
        private final int relic;
        /** Where the guardian comes. */
        private final int lair;

        private final int guardian;
        private final String counter;
    }

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final List<Attackable> called = new ArrayList<>();
    private final Map<Integer, Attackable> residents = new HashMap<>();
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        when(spawns.spawn(anyInt(), any())).thenAnswer(call -> {
            final Attackable npc = play.npc(call.getArgument(0));
            Lives.begin(npc);
            called.add(npc);
            return npc;
        });
        doAnswer(call -> {
                    when(call.<Npc>getArgument(0).isDecayed()).thenReturn(true);
                    return null;
                })
                .when(spawns)
                .despawn(any());
        play = new ScriptPlay(new Q00348_AnArrogantSearch(quests, bag, spawns, ScriptPlay.timers(), speech));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @Test
    void hanellin_shouldRefuse_belowLevel60() {
        when(player.getLevel()).thenReturn(59);

        play.talk(player, HANELLIN);
        play.click(player, HANELLIN, "30864-04.htm");
        when(player.getLevel()).thenReturn(60);
        play.talk(player, HANELLIN);

        assertThat(play.pagesOf(player)).containsExactly("30864-05.html", "30864-05.html", OFFER);
    }

    @Test
    void hanellin_shouldAskForAProof_fromLevel60() {
        play.talk(player, HANELLIN);
        play.click(player, HANELLIN, "30864-02.htm");
        play.click(player, HANELLIN, "30864-03.htm");
        clickTwice("30864-04.htm");
        play.talk(player, HANELLIN);

        assertHeldAt(2, Map.of());
        assertThat(play.pagesOf(player))
                .containsExactly(OFFER, "30864-02.htm", "30864-03.htm", "30864-04.htm", "30864-06.html");
    }

    @ParameterizedTest(name = "the monster {0}")
    @ValueSource(ints = {20647, 20648})
    void lesserGiant_shouldGiveOneShell_untilHanellinHasIt(int giant) {
        play.kill(player, giant);
        assertThat(bag.content()).isEmpty();
        startedAt(2);

        play.kill(player, giant);
        play.kill(player, giant);
        assertHeldAt(2, Map.of(SHELL, 1L));
        bag.takeAll(player, SHELL);
        play.talk(player, HANELLIN);
        play.kill(player, giant);
        assertHeldAt(2, Map.of(SHELL, 1L));
        talkTwice(HANELLIN);
        play.kill(player, giant);

        assertHeldAt(2, Map.of());
        assertThat(play.pagesOf(player)).containsExactly("30864-06.html", "30864-07.html", "30864-07.html");
    }

    @Test
    void shell_shouldGoToThePartyMemberWhoStillNeedsIt() {
        final Player killer = player(12);
        play.startQuest(killer, NAME, 2);
        set(killer, "strengthProven", 1);
        startedAt(2);
        together(killer, killer, player);

        for (int kill = 0; kill < 10; kill++) {
            play.kill(killer, YINTZU);
            bag.takeAll(player, SHELL);
        }

        verify(bag, times(10)).give(player, SHELL, 1);
        verify(bag, never()).give(eq(killer), anyInt(), anyLong());
    }

    @ParameterizedTest(name = "the item {0}")
    @ValueSource(ints = {SHELL, POWERSTONE})
    void proof_shouldOpenTheSearch(int proof) {
        startedAt(2);
        play.click(player, HANELLIN, "30864-08.html");
        bag.with(proof, 1);

        play.talk(player, HANELLIN);
        clickTwice("30864-08.html");
        assertHeldAt(4, Map.of());
        clickTwice("30864-09.html");
        play.click(player, HANELLIN, "30864-10.html");
        play.click(player, HANELLIN, "30864-11.html");
        play.click(player, HANELLIN, "30864-12.html");
        play.talk(player, HANELLIN);

        assertHeldAt(5, Map.of(4288, 1L, 4289, 1L, 4290, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        NOTHING_HERE,
                        "30864-07.html",
                        "30864-08.html",
                        "30864-09.html",
                        "30864-10.html",
                        "30864-11.html",
                        "30864-12.html",
                        "30864-16.html");
    }

    @Test
    void letters_shouldBeGiven_whenThePlayerComesBackForThem() {
        startedAt(4);

        talkTwice(HANELLIN);

        assertHeldAt(5, Map.of(4288, 1L, 4289, 1L, 4290, 1L));
        assertThat(play.pagesOf(player)).containsExactly("30864-09.html", "30864-16.html");
    }

    static Stream<List<Sought>> ordersOfTheRelics() {
        return ordersOf(List.of(Sought.values()));
    }

    @ParameterizedTest(name = "in the order {0}")
    @MethodSource("ordersOfTheRelics")
    void relics_shouldBeFound_oneAfterTheOther(List<Sought> order) {
        startedAt(4);
        play.talk(player, HANELLIN);

        for (int i = 0; i < order.size(); i++) {
            final Sought sought = order.get(i);
            assertThat(step()).isEqualTo(5);
            play.talk(player, HANELLIN);
            assertThat(play.pagesOf(player)).endsWith(i == 0 ? "30864-16.html" : "30864-20.html");
            play.talk(player, sought.keeper);
            winTheKey(sought);
            talkTwice(sought.ark);
            assertThat(bag.count(player, sought.relic)).isEqualTo(1);
        }

        assertHeldAt(21, Map.of(4397, 1L, 4398, 1L, 4399, 1L));
        order.forEach(sought -> talkTwice(sought.keeper));
        order.forEach(sought -> talkTwice(sought.ark));
        play.talk(player, resident(CORPSE));
        assertHeldAt(21, Map.of(4397, 1L, 4398, 1L, 4399, 1L));
        assertThat(play.pagesOf(player)).doesNotContain(NOTHING_HERE).endsWith("30980-01.html");
        assertThat(called).hasSize(3);
    }

    @ParameterizedTest(name = "in the order {0}")
    @MethodSource("ordersOfTheRelics")
    void relics_shouldBeFound_allAtTheSameTime(List<Sought> order) {
        startedAt(4);
        play.talk(player, HANELLIN);

        order.forEach(sought -> play.talk(player, sought.keeper));
        assertHeldAt(5, Map.of());
        order.forEach(this::winTheKey);
        assertHeldAt(5, Map.of(4291, 1L, 4292, 1L, 4293, 1L));
        order.forEach(sought -> play.talk(player, sought.ark));

        assertHeldAt(21, Map.of(4397, 1L, 4398, 1L, 4399, 1L));
    }

    @ParameterizedTest
    @EnumSource
    void keeper_shouldShowTheWay_atEveryVisit(Sought sought) {
        startedAt(5);
        talkTwice(sought.keeper);
        assertThat(bag.content()).isEmpty();
        bag.with(sought.letter, 1);

        talkTwice(sought.keeper);
        play.click(player, sought.keeper, sought.keeper + "-02.html");
        assertThat(bag.content()).isEmpty();
        winTheKey(sought);
        play.talk(player, sought.keeper);
        play.talk(player, resident(sought.ark));
        talkTwice(sought.keeper);

        final String page = sought.keeper + "-0";
        assertThat(play.pagesOf(player).stream().filter(shown -> shown.startsWith(page)))
                .containsExactly(
                        page + "1.html",
                        page + "3.html",
                        page + "2.html",
                        page + "4.html",
                        page + "5.html",
                        page + "5.html");
        assertThat(play.pagesOf(player)).startsWith(NOTHING_HERE, NOTHING_HERE);
        assertHeldAt(5, Map.of(sought.relic, 1L));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "BLOOD, 2908, 44128, -2712, 3, -418, 44174, -3568, 2",
        "BOOK, 181472, 7158, -2725, 3, 181472, 7158, -2725, 3",
        "BOUGH, 50693, 158674, 376, 3, 50693, 158674, 376, 3"
    })
    void arrow_shouldPointAtTheGuardian_thenAtTheArk(
            Sought sought, int x, int y, int z, int toTheGuardian, int arkX, int arkY, int arkZ, int toTheArk) {
        startedAt(5);
        bag.with(sought.letter, 1);

        talkTwice(sought.keeper);
        winTheKey(sought);
        play.talk(player, sought.keeper);

        verify(player.getPort(), times(toTheGuardian)).emit(arrowTo(x, y, z));
        verify(player.getPort(), times(toTheArk)).emit(arrowTo(arkX, arkY, arkZ));
    }

    @ParameterizedTest
    @EnumSource
    void ark_shouldAnswerNothing_beforeTheKeeperHasSpoken(Sought sought) {
        startedAt(5);
        bag.with(sought.letter, 1);

        play.talk(player, sought.ark);
        play.talk(player, sought.lair);

        assertThat(play.pagesOf(player)).containsExactly(NOTHING_HERE, NOTHING_HERE);
        assertThat(called).isEmpty();
        assertHeldAt(5, Map.of(sought.letter, 1L));
    }

    @ParameterizedTest
    @EnumSource
    void ark_shouldGiveItsRelicOnce(Sought sought) {
        soughtBy(player, sought);
        play.talk(player, resident(sought.ark));
        winTheKey(sought);
        play.talk(player, resident(sought.ark));
        // It can be traded.
        bag.takeAll(player, sought.relic);

        talkTwice(sought.ark);
        talkTwice(sought.lair);

        assertHeldAt(5, Map.of());
        assertThat(called).hasSize(1);
        final String empty = sought.ark + (sought == Sought.BLOOD ? "-02.html" : "-03.html");
        assertThat(play.pagesOf(player)).contains(sought.ark + "-01.html", empty);
    }

    @ParameterizedTest
    @EnumSource
    void guardian_shouldComeOnce_forEachPlayer(Sought sought) {
        final Location place = new Location(1, 2, 3);
        when(player.getLocation()).thenReturn(place);
        soughtBy(player, sought);
        final Player other = player(12);
        soughtBy(other, sought);

        play.talk(player, resident(sought.lair));
        play.talk(player, resident(sought.lair));
        assertThat(called).hasSize(1);
        play.talk(other, resident(sought.lair));

        assertThat(called).hasSize(2).extracting(Npc::getId).containsOnly(sought.guardian);
        verify(spawns).spawn(sought.guardian, place);
        final String page = sought.lair + "-02.html";
        assertThat(play.pagesOf(player)).containsExactly(page, page);
    }

    @ParameterizedTest
    @EnumSource
    void guardian_shouldWaitForThePlayer_whoLeavesTheGameAndComesBack(Sought sought) {
        soughtBy(player, sought);
        play.talk(player, resident(sought.lair));
        final Player back = player(11);
        soughtBy(back, sought);

        play.talk(back, resident(sought.lair));
        assertThat(called).hasSize(1);
        if (sought == Sought.BLOOD) {
            strike(back, called.getFirst(), 299);
            play.talk(back, resident(CORPSE));
        } else {
            play.kill(back, called.getFirst());
        }

        assertHeldAt(5, Map.of(sought.key, 1L));
        assertThat(valueOf(back, sought.counter)).isEqualTo(2);
        assertThat(valueOf(player, sought.counter)).isEqualTo(1);
    }

    @ParameterizedTest
    @EnumSource
    void guardian_shouldLeaveAfterTenMinutes_andComeAgain(Sought sought) {
        soughtBy(player, sought);
        play.talk(player, resident(sought.lair));
        final Attackable guardian = called.getFirst();

        play.pass(Duration.ofSeconds(599));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(guardian);
        play.talk(player, resident(sought.lair));

        assertThat(called).hasSize(2);
        winTheKey(sought);
        assertHeldAt(5, Map.of(sought.key, 1L));
    }

    @ParameterizedTest
    @EnumSource(names = {"BOOK", "BOUGH"})
    void guardian_shouldLeaveItsKey_whenItDiesInItsLastSeconds(Sought sought) {
        soughtBy(player, sought);
        play.talk(player, resident(sought.lair));
        final Attackable guardian = called.getFirst();
        when(guardian.isDead()).thenReturn(true);
        when(guardian.isKillUntold()).thenReturn(true);

        play.pass(Duration.ofMinutes(10));
        play.talk(player, resident(sought.lair));
        verify(spawns, never()).despawn(any());
        assertThat(called).hasSize(1);
        play.kill(player, guardian);

        assertHeldAt(5, Map.of(sought.key, 1L));
    }

    @ParameterizedTest
    @EnumSource(names = {"BOOK", "BOUGH"})
    void key_shouldBelongToTheCaller_whoeverOfThePartyKills(Sought sought) {
        soughtBy(player, sought);
        play.talk(player, resident(sought.lair));
        final Attackable guardian = called.getFirst();
        final Player killer = player(12);

        play.kill(killer, guardian);
        soughtBy(killer, sought);
        play.kill(killer, guardian);
        assertThat(bag.content()).isEmpty();
        together(killer, killer, player);
        play.kill(killer, guardian);

        verify(bag).give(player, sought.key, 1);
        assertThat(bag.content()).isEqualTo(Map.of(sought.key, 1L));
        assertThat(valueOf(killer, sought.counter)).isEqualTo(1);
    }

    @ParameterizedTest
    @EnumSource(names = {"BOOK", "BOUGH"})
    void lostKey_shouldBeWonAgain(Sought sought) {
        soughtBy(player, sought);
        winTheKey(sought);
        play.kill(player, called.getFirst());
        assertHeldAt(5, Map.of(sought.key, 1L));
        bag.takeAll(player, sought.key);

        play.talk(player, sought.keeper);
        winTheKey(sought);
        play.talk(player, resident(sought.ark));

        assertThat(called).hasSize(2);
        assertHeldAt(5, Map.of(sought.relic, 1L));
        assertThat(play.pagesOf(player)).contains(sought.keeper + "-03.html");
    }

    @Test
    void lostKeyOfTheCorpse_shouldBeFoundThereAgain() {
        soughtBy(player, Sought.BLOOD);
        winTheKey(Sought.BLOOD);
        play.talk(player, resident(CORPSE));
        assertHeldAt(5, Map.of(4291, 1L));
        bag.takeAll(player, 4291);

        play.talk(player, 30144);
        play.talk(player, 30977);
        play.talk(player, resident(CORPSE));
        play.talk(player, resident(CORPSE));

        assertHeldAt(5, Map.of(4291, 1L));
        assertThat(called).hasSize(1);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30980-02.html",
                        "30980-03.html",
                        "30980-01.html",
                        "30144-03.html",
                        "30977-03.html",
                        "30980-03.html",
                        "30980-01.html");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "BOOK, THAT_DOESN_T_BELONG_TO_YOU_DON_T_TOUCH_IT, SORRY_ABOUT_THIS_BUT_I_MUST_KILL_YOU_NOW, YOU_FOOLS_WILL_GET_WHAT_S_COMING_TO_YOU",
        "BOUGH, GET_OUT_OF_MY_SIGHT_YOU_INFIDELS, I_SHALL_DRENCH_THIS_MOUNTAIN_WITH_YOUR_BLOOD, YOU_GUYS_WOULDN_T_KNOW_THE_SEVEN_SEALS_ARE_ARRRGH"
    })
    void guardian_shouldSpeak_onceAtEachMoment(
            Sought sought, NpcStringId comes, NpcStringId isStruck, NpcStringId dies) {
        soughtBy(player, sought);

        play.talk(player, resident(sought.lair));
        final Attackable guardian = called.getFirst();
        verify(speech).say(guardian, comes);
        verify(speech, never()).say(guardian, isStruck);
        strike(player, guardian, 900);
        strike(player(12), guardian, 800);
        play.kill(player, guardian);

        verify(speech).say(guardian, isStruck);
        verify(speech).say(guardian, dies);
    }

    @Test
    void angelKiller_shouldFlee_belowThreeTenthsOfItsHealth() {
        soughtBy(player, Sought.BLOOD);
        play.talk(player, resident(CORPSE));
        final Attackable killer = called.getFirst();
        verify(speech).say(killer, NpcStringId.I_HAVE_THE_KEY_WHY_DON_T_YOU_COME_AND_TAKE_IT);

        strike(player, killer, 300);
        assertThat(valueOf(player, "searchForTheBlood")).isEqualTo(1);
        verify(spawns, never()).despawn(any());
        strike(player, killer, 299);
        strike(player, killer, 298);

        assertThat(valueOf(player, "searchForTheBlood")).isEqualTo(2);
        verify(spawns).despawn(killer);
        verify(speech).say(killer, NpcStringId.HA_THAT_WAS_FUN_IF_YOU_WISH_TO_FIND_THE_KEY_SEARCH_THE_CORPSE);
        verify(player.getPort()).emit(arrowTo(2908, 44128, -2712));
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void angelKiller_shouldFleeFromItsCaller_whoeverOfThePartyStrikes() {
        soughtBy(player, Sought.BLOOD);
        play.talk(player, resident(CORPSE));
        final Attackable killer = called.getFirst();
        final Player other = player(12);

        strike(other, killer, 100);
        soughtBy(other, Sought.BLOOD);
        strike(other, killer, 100);
        verify(spawns, never()).despawn(any());
        together(other, other, player);
        strike(other, killer, 100);

        verify(spawns).despawn(killer);
        assertThat(valueOf(player, "searchForTheBlood")).isEqualTo(2);
        assertThat(valueOf(other, "searchForTheBlood")).isEqualTo(1);
    }

    /** The blow that kills it is told after its death. */
    @Test
    void angelKiller_shouldLeaveTheKey_alsoWhenOneBlowKillsIt() {
        soughtBy(player, Sought.BLOOD);
        play.talk(player, resident(CORPSE));
        final Attackable killer = called.getFirst();
        when(killer.isDead()).thenReturn(true);

        strike(player, killer, 0);
        play.talk(player, resident(CORPSE));

        verify(spawns, never()).despawn(any());
        assertHeldAt(5, Map.of(4291, 1L));
        assertThat(called).hasSize(1);
    }

    @Test
    void lostLetter_shouldBeGivenAgain_untilItsKeeperHasReadIt() {
        startedAt(5);
        set(player, "searchForTheBook", 1);

        talkTwice(HANELLIN);

        assertHeldAt(5, Map.of(4288, 1L, 4290, 1L));
    }

    @Test
    void hanellin_shouldTakeTheRelicsOnce() {
        startedAt(21);
        bag.with(4397, 1).with(4398, 1).with(4399, 1);

        talkTwice(HANELLIN);

        assertHeldAt(22, Map.of());
        assertThat(play.pagesOf(player)).containsExactly("30864-21.html", "30864-23.html");
    }

    @Test
    void hanellin_shouldAskWhetherTheArksWereOpened() {
        startedAt(5);
        bag.with(4397, 1).with(4398, 1).with(4399, 1);

        play.talk(player, HANELLIN);

        assertThat(step()).isEqualTo(5);
        assertThat(play.pagesOf(player)).containsExactly("30864-16.html");
    }

    @ParameterizedTest(name = "{0} antidotes and {1} potions")
    @CsvSource({"4, 1", "5, 0", "0, 0"})
    void hanellin_shouldWaitForAllRemedies(int antidotes, int potions) {
        startedAt(22);
        bag.with(ANTIDOTE, antidotes).with(HEALING_POTION, potions);
        final Map<Integer, Long> before = bag.content();

        play.talk(player, HANELLIN);
        play.click(player, HANELLIN, "30864-26.html");
        play.click(player, HANELLIN, "30864-27.html");
        play.click(player, HANELLIN, "30864-29.html");
        play.click(player, HANELLIN, "30864-30.html");

        assertHeldAt(22, before);
        assertThat(play.pagesOf(player))
                .containsExactly("30864-23.html", NOTHING_HERE, NOTHING_HERE, NOTHING_HERE, NOTHING_HERE);
    }

    @Test
    void remedies_shouldPayForOneFabric_whichIsGivenAgainWhenLost() {
        startedAt(22);
        bag.with(ANTIDOTE, 7).with(HEALING_POTION, 2);

        talkTwice(HANELLIN);
        assertHeldAt(22, Map.of(ANTIDOTE, 2L, HEALING_POTION, 1L, WHITE, 1L));
        play.click(player, HANELLIN, "30864-27.html");
        play.click(player, HANELLIN, "30864-25.html");
        clickTwice("30864-26.html");
        play.click(player, HANELLIN, "30864-27.html");
        bag.takeAll(player, WHITE);
        talkTwice(HANELLIN);

        assertHeldAt(22, Map.of(ANTIDOTE, 2L, HEALING_POTION, 1L, WHITE, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30864-24.html",
                        "30864-25.html",
                        NOTHING_HERE,
                        "30864-25.html",
                        "30864-26.html",
                        "30864-26.html",
                        "30864-28.html",
                        "30864-28.html",
                        "30864-28.html");
    }

    @ParameterizedTest(name = "the answer {0}")
    @CsvSource({"30864-29.html, 24, 49000, 30864-31.html", "30864-30.html, 25, 0, 30864-32.html"})
    void answer_shouldBeGivenOnce(String answer, int step, long adena, String reminder) {
        startedAt(22);
        set(player, "investigation", 2);
        bag.with(WHITE, 1);

        clickTwice(answer);
        talkTwice(HANELLIN);
        bag.takeAll(player, WHITE);
        talkTwice(HANELLIN);

        assertHeldAt(step, adena > 0 ? Map.of(WHITE, 1L, ADENA, adena) : Map.of(WHITE, 1L));
        assertThat(play.pagesOf(player)).containsExactly(answer, reminder, reminder, reminder, reminder);
    }

    /** The old quest began at 20,000 and ended when one more portion passed 80,000, for the work 100,000. */
    @ParameterizedTest(name = "{0} at the step {1}")
    @CsvSource({"20828, 24, 100", "20829, 24, 85", "20828, 25, 133", "20829, 25, 114"})
    void platinumMonster_shouldSoakTheCloth_withItsDeath(int monster, int step, int deaths) {
        startedAt(step);
        bag.with(WHITE, 1);
        final Attackable prey = play.npc(monster);

        for (int death = 1; death < deaths; death++) {
            play.kill(player, prey);
        }
        assertHeldAt(step, Map.of(WHITE, 1L));
        play.kill(player, prey);
        assertThat(bag.content()).isEqualTo(Map.of(BLOODED, 1L));
        play.kill(player, prey);

        assertThat(bag.content()).isEqualTo(Map.of(BLOODED, 1L));
        play.talk(player, HANELLIN);
        assertThat(play.pagesOf(player)).containsExactly(step == 24 ? OFFER : "30864-42.html");
    }

    /** 1,000 blows of a shaman and 857 of an overlord are enough for the emperor, 1,333 and 1,142 for the work. */
    @ParameterizedTest(name = "{0} at the step {1}")
    @CsvSource({"20828, 24, 59940, 60", "20829, 24, 59920, 70", "20828, 25, 79920, 60", "20829, 25, 79870, 70"})
    void platinumMonster_shouldSoakTheCloth_withEachBlow(int monster, int step, int bloodBeforeTheLast, int portion) {
        startedAt(step);
        set(player, "platinumBlood", bloodBeforeTheLast - portion);
        bag.with(WHITE, 1);

        play.attack(player, play.npc(monster), false);
        assertHeldAt(step, Map.of(WHITE, 1L));
        assertThat(valueOf(player, "platinumBlood")).isEqualTo(bloodBeforeTheLast);
        play.attack(player, play.npc(monster), true);

        assertThat(bag.content()).isEqualTo(Map.of(BLOODED, 1L));
    }

    @ParameterizedTest(name = "at the step {0}")
    @ValueSource(ints = {24, 25})
    void platinumBlood_shouldNeedACloth(int step) {
        play.kill(player, SHAMAN);
        play.attack(player, play.npc(SHAMAN), false);
        startedAt(step);

        play.kill(player, SHAMAN);
        play.attack(player, play.npc(SHAMAN), false);

        assertThat(valueOf(player, "platinumBlood")).isZero();
        assertHeldAt(step, Map.of());
    }

    @ParameterizedTest(name = "of the monster {0} at the step {1}")
    @CsvSource({"20828, 24", "20829, 25", "20830, 26", "20860, 29"})
    void blood_shouldGoToThePartyMemberWithACloth(int monster, int step) {
        final Player killer = player(12);
        startedAt(step);
        bag.with(WHITE, 1);
        doReturn(false).when(bag).has(killer, WHITE);
        together(killer, killer, player);

        play.kill(killer, monster);
        play.startQuest(killer, NAME, step);
        play.kill(killer, monster);
        if (step < 26) {
            play.attack(killer, play.npc(monster), false);
        }

        final String counter = step < 26 ? "platinumBlood" : "angelBlood";
        assertThat(valueOf(killer, counter)).isZero();
        assertThat(valueOf(player, counter))
                .isEqualTo(
                        switch (step) {
                            case 24 -> 1_260;
                            case 25 -> 1_470;
                            default -> 200;
                        });
    }

    @Test
    void emperor_shouldEndTheQuest_whichLeavesTheClothAndBeginsAgain() {
        startedAt(24);
        set(player, "platinumBlood", 60_000);
        bag.with(WHITE, 1);
        play.kill(player, SHAMAN);

        play.talk(player, HANELLIN);
        play.click(player, HANELLIN, "30864-04.htm");

        assertHeldAt(2, Map.of(BLOODED, 1L));
        assertThat(valueOf(player, "platinumBlood")).isZero();
        assertThat(play.pagesOf(player)).containsExactly(OFFER, "30864-04.htm");
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({
        "TREASURE_HUNTER PLAINS_WALKER ABYSS_WALKER ADVENTURER WIND_RIDER GHOST_HUNTER MALE_SOULBREAKER FEMALE_SOULBREAKER MALE_SOUL_HOUND FEMALE_SOUL_HOUND INSPECTOR JUDICATOR, 60, 4109x1 1888x2",
        "TREASURE_HUNTER PLAINS_WALKER ABYSS_WALKER ADVENTURER WIND_RIDER GHOST_HUNTER MALE_SOULBREAKER FEMALE_SOULBREAKER MALE_SOUL_HOUND FEMALE_SOUL_HOUND INSPECTOR JUDICATOR, 68, 4109x1 1888x2",
        "TREASURE_HUNTER PLAINS_WALKER ABYSS_WALKER ADVENTURER WIND_RIDER GHOST_HUNTER MALE_SOULBREAKER FEMALE_SOULBREAKER MALE_SOUL_HOUND FEMALE_SOUL_HOUND INSPECTOR JUDICATOR, 69, 4119x1 1879x2",
        "TREASURE_HUNTER PLAINS_WALKER ABYSS_WALKER ADVENTURER WIND_RIDER GHOST_HUNTER MALE_SOULBREAKER FEMALE_SOULBREAKER MALE_SOUL_HOUND FEMALE_SOUL_HOUND INSPECTOR JUDICATOR, 85, 4119x1 1879x2",
        "TYRANT GRAND_KHAVATARI, 60, 4111x1 1888x2 1879x1",
        "TYRANT GRAND_KHAVATARI, 68, 4111x1 1888x2 1879x1",
        "TYRANT GRAND_KHAVATARI, 69, 4120x1 1874x2",
        "TYRANT GRAND_KHAVATARI, 85, 4120x1 1874x2",
        "PALADIN DARK_AVENGER PROPHET TEMPLE_KNIGHT SWORDSINGER SHILLIEN_KNIGHT BLADEDANCER SHILLIEN_ELDER PHOENIX_KNIGHT HELL_KNIGHT HIEROPHANT EVA_TEMPLAR SWORD_MUSE SHILLIEN_TEMPLAR SPECTRAL_DANCER SHILLIEN_SAINT, 60, 4107x1 1888x2",
        "PALADIN DARK_AVENGER PROPHET TEMPLE_KNIGHT SWORDSINGER SHILLIEN_KNIGHT BLADEDANCER SHILLIEN_ELDER PHOENIX_KNIGHT HELL_KNIGHT HIEROPHANT EVA_TEMPLAR SWORD_MUSE SHILLIEN_TEMPLAR SPECTRAL_DANCER SHILLIEN_SAINT, 68, 4107x1 1888x2",
        "PALADIN DARK_AVENGER PROPHET TEMPLE_KNIGHT SWORDSINGER SHILLIEN_KNIGHT BLADEDANCER SHILLIEN_ELDER PHOENIX_KNIGHT HELL_KNIGHT HIEROPHANT EVA_TEMPLAR SWORD_MUSE SHILLIEN_TEMPLAR SPECTRAL_DANCER SHILLIEN_SAINT, 69, 4114x1 1874x2",
        "PALADIN DARK_AVENGER PROPHET TEMPLE_KNIGHT SWORDSINGER SHILLIEN_KNIGHT BLADEDANCER SHILLIEN_ELDER PHOENIX_KNIGHT HELL_KNIGHT HIEROPHANT EVA_TEMPLAR SWORD_MUSE SHILLIEN_TEMPLAR SPECTRAL_DANCER SHILLIEN_SAINT, 85, 4114x1 1874x2",
        "HAWKEYE SILVER_RANGER PHANTOM_RANGER SAGITTARIUS MOONLIGHT_SENTINEL GHOST_SENTINEL ARBALESTER TRICKSTER, 60, 4112x1 1888x2",
        "HAWKEYE SILVER_RANGER PHANTOM_RANGER SAGITTARIUS MOONLIGHT_SENTINEL GHOST_SENTINEL ARBALESTER TRICKSTER, 68, 4112x1 1888x2",
        "HAWKEYE SILVER_RANGER PHANTOM_RANGER SAGITTARIUS MOONLIGHT_SENTINEL GHOST_SENTINEL ARBALESTER TRICKSTER, 69, 4121x1 1881x9",
        "HAWKEYE SILVER_RANGER PHANTOM_RANGER SAGITTARIUS MOONLIGHT_SENTINEL GHOST_SENTINEL ARBALESTER TRICKSTER, 85, 4121x1 1881x9",
        "GLADIATOR BISHOP ELDER DUELIST CARDINAL EVA_SAINT, 60, 4105x1 1888x2 1879x1",
        "GLADIATOR BISHOP ELDER DUELIST CARDINAL EVA_SAINT, 68, 4105x1 1888x2 1879x1",
        "GLADIATOR BISHOP ELDER DUELIST CARDINAL EVA_SAINT, 69, 4117x1 1874x2",
        "GLADIATOR BISHOP ELDER DUELIST CARDINAL EVA_SAINT, 85, 4117x1 1874x2",
        "WARLORD BOUNTY_HUNTER WARSMITH DREADNOUGHT FORTUNE_SEEKER MAESTRO, 60, 4113x1 4042x1 1879x1",
        "WARLORD BOUNTY_HUNTER WARSMITH DREADNOUGHT FORTUNE_SEEKER MAESTRO, 62, 4113x1 4042x1 1879x1",
        "WARLORD BOUNTY_HUNTER WARSMITH DREADNOUGHT FORTUNE_SEEKER MAESTRO, 63, 4115x1 1874x2",
        "WARLORD BOUNTY_HUNTER WARSMITH DREADNOUGHT FORTUNE_SEEKER MAESTRO, 85, 4115x1 1874x2",
        "SORCERER SPELLSINGER OVERLORD ARCHMAGE MYSTIC_MUSE DOMINATOR, 60, 4106x1 1874x4 1881x1",
        "SORCERER SPELLSINGER OVERLORD ARCHMAGE MYSTIC_MUSE DOMINATOR, 62, 4106x1 1874x4 1881x1",
        "SORCERER SPELLSINGER OVERLORD ARCHMAGE MYSTIC_MUSE DOMINATOR, 63, 4118x1 1872x5",
        "SORCERER SPELLSINGER OVERLORD ARCHMAGE MYSTIC_MUSE DOMINATOR, 85, 4118x1 1872x5",
        "NECROMANCER SPELLHOWLER SOULTAKER STORM_SCREAMER, 60, 4110x1 1888x2 1872x2",
        "NECROMANCER SPELLHOWLER SOULTAKER STORM_SCREAMER, 85, 4110x1 1888x2 1872x2",
        "DESTROYER TITAN BERSERKER DOOMBRINGER, 60, 4104x1 1887x2 1888x2",
        "DESTROYER TITAN BERSERKER DOOMBRINGER, 85, 4104x1 1887x2 1888x2",
        "ELEMENTAL_SUMMONER PHANTOM_SUMMONER ELEMENTAL_MASTER SPECTRAL_MASTER, 60, 4114x1 4042x1",
        "ELEMENTAL_SUMMONER PHANTOM_SUMMONER ELEMENTAL_MASTER SPECTRAL_MASTER, 85, 4114x1 4042x1",
        "WARCRYER DOOMCRYER, 60, 4108x1 1874x1 1887x1",
        "WARCRYER DOOMCRYER, 85, 4108x1 1874x1 1887x1",
        "WARLOCK ARCANA_LORD, 60, 4117x1 4042x1",
        "WARLOCK ARCANA_LORD, 85, 4117x1 4042x1",
        "FIGHTER WARDER, 60, 57x49000",
        "FIGHTER WARDER, 85, 57x49000"
    })
    void hanellin_shouldPayForTheClass(String classes, int level, String goods) {
        final Map<Integer, Long> expected = Arrays.stream(goods.split(" "))
                .map(good -> good.split("x"))
                .collect(Collectors.toMap(good -> Integer.parseInt(good[0]), good -> Long.parseLong(good[1])));
        when(player.getLevel()).thenReturn(level);
        for (String name : classes.split(" ")) {
            when(player.getPlayerClass()).thenReturn(PlayerClass.valueOf(name));

            startedAt(25);
            set(player, SECRET, 1);
            talkTwice(HANELLIN);
            assertThat(bag.content()).as(name).isEqualTo(expected);
            expected.keySet().forEach(item -> bag.takeAll(player, item));

            startedAt(27);
            SERVED.values().forEach(served -> set(player, served, 1));
            talkTwice(HANELLIN);
            assertThat(bag.content()).as(name).isEqualTo(expected);
            expected.keySet().forEach(item -> bag.takeAll(player, item));
        }
    }

    @ParameterizedTest(name = "with {0} blooded fabrics")
    @CsvSource({"0, 10", "1, 9"})
    void angels_shouldBeHunted_withTenClothsInAll(int blooded, long white) {
        startedAt(25);
        set(player, SECRET, 2);
        if (blooded > 0) {
            bag.with(BLOODED, blooded);
        }

        play.talk(player, HANELLIN);
        play.click(player, HANELLIN, "30864-43.html");
        clickTwice("30864-44.html");
        play.talk(player, HANELLIN);

        assertHeldAt(26, blooded > 0 ? Map.of(BLOODED, 1L, WHITE, white) : Map.of(WHITE, white));
        assertThat(play.pagesOf(player))
                .containsExactly("30864-43.html", "30864-43.html", "30864-44.html", "30864-45.html");
    }

    @Test
    void angels_shouldBeHunted_whenThePlayerComesBackAfterTheStory() {
        startedAt(25);
        play.click(player, HANELLIN, "30864-43.html");
        play.click(player, HANELLIN, "30864-44.html");
        set(player, SECRET, 1);
        play.click(player, HANELLIN, "30864-43.html");
        play.click(player, HANELLIN, "30864-44.html");
        set(player, SECRET, 2);
        clickTwice("30864-43.html");

        talkTwice(HANELLIN);

        assertHeldAt(26, Map.of(WHITE, 10L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        NOTHING_HERE,
                        NOTHING_HERE,
                        NOTHING_HERE,
                        NOTHING_HERE,
                        "30864-43.html",
                        "30864-43.html",
                        "30864-44.html",
                        "30864-45.html");
    }

    @ParameterizedTest(name = "the angel {0} at the step {1}")
    @CsvSource({"20830, 26", "20831, 26", "20860, 26", "20830, 29", "20831, 29", "20860, 29"})
    void angel_shouldSoakACloth_withMoreThan375OfItsBlood(int angel, int step) {
        startedAt(step);
        bag.with(WHITE, 2);
        when(random.nextInt(100)).thenReturn(25);

        killTimes(3, angel);
        assertHeldAt(step, Map.of(WHITE, 2L));
        play.kill(player, angel);
        assertHeldAt(step, Map.of(WHITE, 1L, BLOODED, 1L));
        when(random.nextInt(100)).thenReturn(25, 25, 26);
        killTimes(2, angel);
        assertHeldAt(step, Map.of(WHITE, 1L, BLOODED, 1L));
        play.kill(player, angel);
        assertHeldAt(step, Map.of(BLOODED, 2L));
        killTimes(5, angel);

        assertHeldAt(step, Map.of(BLOODED, 2L));
        verify(quests, times(2)).playMilestone(player);
    }

    @ParameterizedTest(name = "from the step {0}")
    @ValueSource(ints = {26, 29})
    void tenCloths_shouldBeDelivered(int step) {
        startedAt(step);
        bag.with(BLOODED, 9).with(WHITE, 1);
        play.talk(player, HANELLIN);
        play.click(player, HANELLIN, "30864-47.html");
        killTimes(4, GUARDIAN_ANGEL);

        play.talk(player, HANELLIN);
        clickTwice("30864-47.html");
        play.talk(player, HANELLIN);

        assertHeldAt(27, Map.of(BLOODED, 10L));
        assertThat(play.pagesOf(player))
                .containsExactly("30864-45.html", NOTHING_HERE, "30864-46.html", "30864-47.html", "30864-52.html");
    }

    @ParameterizedTest(name = "{1} cloths at the step {0}")
    @CsvSource({"26, 0, 4000", "26, 1, 5000", "26, 9, 13000", "29, 0, 4000", "29, 9, 13000"})
    void tooFewCloths_shouldEndTheWork(int step, int cloths, long adena) {
        startedAt(step);
        if (cloths > 0) {
            bag.with(BLOODED, cloths);
        }
        play.click(player, HANELLIN, "30864-47.html");

        talkTwice(HANELLIN);

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, adena));
        assertThat(play.pagesOf(player)).containsExactly(NOTHING_HERE, "30864-48.html", OFFER);
    }

    static Stream<List<Integer>> ordersOfTheBuyers() {
        return ordersOf(List.of(GUSTAV, HARDIN, IASON));
    }

    @ParameterizedTest(name = "in the order {0}")
    @MethodSource("ordersOfTheBuyers")
    void buyers_shouldBeServed_inAnyOrder(List<Integer> order) {
        startedAt(27);
        bag.with(BLOODED, 10);
        long left = 10;

        for (int buyer : order) {
            play.talk(player, HANELLIN);
            assertThat(play.pagesOf(player)).endsWith("30864-52.html");
            left -= CLOTHS.get(buyer);
            talkTwice(buyer);
            assertThat(bag.count(player, BLOODED)).isEqualTo(left);
            assertThat(play.pagesOf(player)).endsWith(buyer + "-01.html", buyer + "-03.html");
        }

        talkTwice(HANELLIN);
        assertHeldAt(28, Map.of(ADENA, 49_000L));
        order.forEach(this::talkTwice);
        assertHeldAt(28, Map.of(ADENA, 49_000L));
        assertThat(play.pagesOf(player)).contains("30864-54.html", "30864-49.html");
        assertThat(play.pagesOf(player)).endsWith(order.getLast() + "-03.html");
    }

    @ParameterizedTest(name = "the buyer {0}")
    @CsvSource({"30760, 3", "30832, 1", "30969, 6"})
    void buyer_shouldTakeNothing_whenOneClothIsMissing(int buyer, int cloths) {
        startedAt(27);
        if (cloths > 1) {
            bag.with(BLOODED, cloths - 1);
        }

        play.talk(player, buyer);

        assertThat(bag.count(player, BLOODED)).isEqualTo(cloths - 1);
        assertThat(play.pagesOf(player)).containsExactly(buyer + "-02.html");
    }

    @ParameterizedTest(name = "without the buyer {0}, {1} cloths left")
    @CsvSource({"30760, 2", "30832, 0", "30969, 5"})
    void hanellin_shouldPayForTwoDeliveries_whenTheClothsForTheThirdAreLost(int missing, int left) {
        startedAt(27);
        SERVED.forEach((buyer, served) -> set(player, served, buyer == missing ? 0 : 1));
        if (left > 0) {
            bag.with(BLOODED, left);
        }

        talkTwice(HANELLIN);

        assertThat(bag.content())
                .isEqualTo(left > 0 ? Map.of(ADENA, 24_000L, BLOODED, (long) left) : Map.of(ADENA, 24_000L));
        assertThat(play.pagesOf(player)).containsExactly("30864-53.html", OFFER);
    }

    @ParameterizedTest(name = "with only the buyer {0}, {1} cloths left")
    @CsvSource({"30760, 6", "30832, 8", "30969, 3"})
    void hanellin_shouldPayForOneDelivery_whenClothsForTheOthersAreLost(int served, int left) {
        startedAt(27);
        set(player, SERVED.get(served), 1);
        bag.with(BLOODED, left + 1);
        play.talk(player, HANELLIN);
        bag.take(player, BLOODED, 1);

        talkTwice(HANELLIN);

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 12_000L, BLOODED, (long) left));
        assertThat(play.pagesOf(player)).containsExactly("30864-52.html", "30864-53.html", OFFER);
    }

    @Test
    void hanellin_shouldPayNothing_withoutADelivery() {
        startedAt(27);
        bag.with(BLOODED, 9);

        talkTwice(HANELLIN);

        assertThat(bag.content()).isEqualTo(Map.of(BLOODED, 9L));
        assertThat(play.pagesOf(player)).containsExactly("30864-53.html", OFFER);
    }

    @Test
    void secondRound_shouldBePaidLikeTheFirst() {
        startedAt(27);
        SERVED.values().forEach(served -> set(player, served, 1));
        play.talk(player, HANELLIN);
        clickTwice("30864-50.html");
        assertHeldAt(29, Map.of(ADENA, 49_000L, WHITE, 10L));

        killTimes(40, GUARDIAN_ANGEL);
        assertHeldAt(29, Map.of(ADENA, 49_000L, BLOODED, 10L));
        play.talk(player, HANELLIN);
        play.click(player, HANELLIN, "30864-47.html");
        CLOTHS.keySet().forEach(this::talkTwice);
        talkTwice(HANELLIN);

        assertHeldAt(28, Map.of(ADENA, 98_000L));
        assertThat(play.pagesOf(player))
                .contains("30760-01.html", "30832-01.html", "30969-01.html")
                .endsWith("30864-54.html", "30864-49.html");
    }

    @Test
    void quitting_shouldOfferTheQuestAgain() {
        startedAt(27);
        play.click(player, HANELLIN, "30864-51.html");
        play.click(player, HANELLIN, "30864-50.html");
        assertHeldAt(27, Map.of());
        startedAt(28);
        SERVED.values().forEach(served -> set(player, served, 1));

        clickTwice("30864-51.html");
        play.talk(player, HANELLIN);
        play.click(player, HANELLIN, "30864-04.htm");

        assertHeldAt(2, Map.of());
        assertThat(valueOf(player, "gustavIsServed")).isZero();
        assertThat(play.pagesOf(player)).containsExactly("30864-51.html", OFFER, "30864-04.htm");
    }

    @Test
    void givingUp_shouldForgetTheArks() {
        startedAt(5);
        Arrays.stream(Sought.values()).forEach(sought -> set(player, sought.counter, 3));
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).drop());

        play.talk(player, HANELLIN);
        play.click(player, HANELLIN, "30864-04.htm");
        play.talk(player, HANELLIN);

        assertThat(play.pagesOf(player)).containsExactly(OFFER, "30864-04.htm", "30864-06.html");
        Arrays.stream(Sought.values())
                .forEach(sought -> assertThat(valueOf(player, sought.counter)).isZero());
    }

    /** Who was on the old quest has the step and no more. */
    @ParameterizedTest(name = "at the step {0} the NPC {1}")
    @CsvSource({
        "2, 30864, 30864-06.html, 2",
        "4, 30864, 30864-09.html, 5",
        "5, 30864, 30864-16.html, 5",
        "5, 30144, noquest.htm, 5",
        "5, 30978, noquest.htm, 5",
        "21, 30864, 30864-21.html, 22",
        "21, 30645, 30645-05.html, 21",
        "21, 30979, 30979-03.html, 21",
        "22, 30864, 30864-23.html, 22",
        "24, 30864, 30864-31.html, 24",
        "25, 30864, 30864-32.html, 25",
        "27, 30760, 30760-02.html, 27",
        "28, 30760, 30760-03.html, 28",
        "28, 30864, 30864-49.html, 28"
    })
    void everyStep_shouldGoOn_withAnEmptyBag(int step, int npc, String page, int next) {
        startedAt(step);

        play.talk(player, npc);

        assertThat(step()).isEqualTo(next);
        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "at the step {0}")
    @ValueSource(ints = {24, 25})
    void everyPlatinumStep_shouldGoOn_withTheClothGivenAgain(int step) {
        startedAt(step);

        talkTwice(HANELLIN);
        play.kill(player, SHAMAN);

        assertHeldAt(step, Map.of(WHITE, 1L));
        assertThat(valueOf(player, "platinumBlood")).isEqualTo(600);
    }

    private static <T> Stream<List<T>> ordersOf(List<T> all) {
        if (all.isEmpty()) {
            return Stream.of(List.of());
        }
        return all.stream()
                .flatMap(first -> ordersOf(
                                all.stream().filter(one -> !one.equals(first)).toList())
                        .map(rest ->
                                Stream.concat(Stream.of(first), rest.stream()).toList()));
    }

    private static RadarChanged arrowTo(int x, int y, int z) {
        return RadarChanged.builder()
                .change(RadarChanged.Change.ARROW_SHOWN)
                .x(x)
                .y(y)
                .z(z)
                .build();
    }

    /** As if the keeper had read the letter. */
    private void soughtBy(Player seeker, Sought sought) {
        play.startQuest(seeker, NAME, 5);
        set(seeker, sought.counter, 1);
    }

    private void winTheKey(Sought sought) {
        play.talk(player, resident(sought.lair));
        if (sought == Sought.BLOOD) {
            strike(player, called.getLast(), 299);
            play.talk(player, resident(CORPSE));
        } else {
            play.kill(player, called.getLast());
            when(called.getLast().isDecayed()).thenReturn(true);
        }
    }

    private void strike(Player striker, Attackable npc, double healthLeft) {
        when(npc.getMaxHp()).thenReturn(1_000);
        when(npc.getCurrentHp()).thenReturn(healthLeft);
        play.attack(striker, npc, false);
    }

    private void killTimes(int times, int monster) {
        final Attackable prey = play.npc(monster);
        for (int kill = 0; kill < times; kill++) {
            play.kill(player, prey);
        }
    }

    private void together(Player killer, Player... members) {
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(members)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
    }

    /** The one who keeps those they have called; {@code play.npc} is another one each time. */
    private Attackable resident(int npcId) {
        return residents.computeIfAbsent(npcId, play::npc);
    }

    private Player player(int handle) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        when(made.getLevel()).thenReturn(60);
        when(made.getPlayerClass()).thenReturn(PlayerClass.WARDER);
        WorldLoopExtension.runInPass(() -> Lives.begin(made));
        return made;
    }

    private void clickTwice(String link) {
        play.click(player, HANELLIN, link);
        play.click(player, HANELLIN, link);
    }

    private void talkTwice(int npc) {
        play.talk(player, resident(npc));
        play.talk(player, resident(npc));
    }

    private void assertHeldAt(int step, Map<Integer, Long> held) {
        assertThat(bag.content()).isEqualTo(held);
        assertThat(step()).isEqualTo(step);
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private void set(Player seeker, String counter, int value) {
        WorldLoopExtension.runInPass(() -> quests.byName(seeker, NAME).set(QuestCounter.named(counter), value));
    }

    private int valueOf(Player seeker, String counter) {
        return WorldLoopExtension.callInPass(() -> quests.byName(seeker, NAME).get(QuestCounter.named(counter)));
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
