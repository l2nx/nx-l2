/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00337_AudienceWithTheLandDragon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.ai.NpcAi;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00337_AudienceWithTheLandDragonTest {
    private static final String NAME = "Q00337_AudienceWithTheLandDragon";
    private static final int MOKE = 30498;
    private static final int HELTON = 30678;
    private static final int CHAKIRIS = 30705;
    private static final int KAIENA = 30720;
    private static final int GABRIELLE = 30753;
    private static final int GILMORE = 30754;
    private static final int THEODRIC = 30755;
    private static final int KENDRA = 30851;
    private static final int ORVEN = 30857;

    private static final int FEATHER = 3852;
    private static final int REMAINS = 3857;
    private static final int TOTEM = 3858;
    private static final int THIRD_FRAGMENT = 3861;
    private static final int MARK = 3864;
    private static final int PORTAL_STONE = 3865;
    private static final int HERALD = 3890;

    private static final int BLOOD_QUEEN = 18001;
    private static final int CAVE_KEEPER = 20246;
    private static final int SHAMAN = 20644;
    private static final int MATRIARCH = 20645;
    private static final int FIRST_JEWEL = 27165;
    private static final int THIRD_JEWEL = 27167;
    private static final int GHOST = 27171;
    private static final int ZEALOT = 27172;

    private static final String NOTHING_HERE = "noquest.htm";

    private static final Map<Integer, List<Integer>> TROPHIES = Map.of(
            KENDRA, List.of(TOTEM),
            CHAKIRIS, List.of(3855, 3856),
            ORVEN, List.of(REMAINS),
            KAIENA, List.of(3853, 3854),
            MOKE, List.of(3859, 3862),
            HELTON, List.of(3860, 3863));

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = spy(new Bag());
    private final Spawns spawns = mock(Spawns.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final List<Attackable> called = new ArrayList<>();
    private final Quests quests = new Quests();
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> {
            final Attackable npc = play.npc(call.getArgument(0));
            Lives.begin(npc);
            called.add(npc);
            return npc;
        });
        play = new ScriptPlay(new Q00337_AudienceWithTheLandDragon(quests, bag, spawns, ScriptPlay.timers(), ai));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @Test
    void gabrielle_shouldRefuse_belowLevel50() {
        when(player.getLevel()).thenReturn(49);

        play.talk(player, GABRIELLE);
        play.click(player, GABRIELLE, "30753-01a.html");
        play.click(player, GABRIELLE, "30753-05.htm");

        assertThat(play.pagesOf(player)).containsExactly("30753-01.htm", "30753-01a.html", "30753-01.htm");
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void gabrielle_shouldGiveOneFeather_fromLevel50() {
        when(player.getLevel()).thenReturn(50);

        play.talk(player, GABRIELLE);
        play.click(player, GABRIELLE, "30753-03.htm");
        play.click(player, GABRIELLE, "30753-04.htm");
        clickTwice(GABRIELLE, "30753-05.htm");
        play.click(player, GABRIELLE, "30753-06a.html");
        play.talk(player, GABRIELLE);

        assertHeldAt(1, Map.of(FEATHER, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30753-02.htm",
                        "30753-03.htm",
                        "30753-04.htm",
                        "30753-05.htm",
                        "30753-06a.html",
                        "30753-06.html");
    }

    static Stream<List<Integer>> ordersOfTheFour() {
        return ordersOf(List.of(KENDRA, CHAKIRIS, ORVEN, KAIENA));
    }

    @ParameterizedTest(name = "in the order {0}")
    @MethodSource("ordersOfTheFour")
    void fourGuardians_shouldBeVisited_inAnyOrder(List<Integer> order) {
        startedAt(1);

        visitInTurn(order);

        assertHeldAt(1, Map.of(MARK, 4L));
        play.talk(player, GABRIELLE);
        clickTwice(GABRIELLE, "30753-09.html");
        assertHeldAt(2, Map.of(FEATHER, 1L));
        order.forEach(npc -> play.talk(player, npc));
        assertThat(play.pagesOf(player))
                .endsWith(
                        "30753-08.html",
                        "30753-09.html",
                        page(order.get(0), 4),
                        page(order.get(1), 4),
                        page(order.get(2), 4),
                        page(order.get(3), 4));
    }

    static Stream<List<Integer>> ordersOfTheTwo() {
        return ordersOf(List.of(MOKE, HELTON));
    }

    @ParameterizedTest(name = "in the order {0}")
    @MethodSource("ordersOfTheTwo")
    void bothJewels_shouldBeReported_inAnyOrder(List<Integer> order) {
        startedAt(2);
        play.click(player, MOKE, "30498-02.html");
        play.click(player, HELTON, "30678-01a.html");
        play.talk(player, GABRIELLE);
        assertThat(play.pagesOf(player)).containsExactly("30498-02.html", "30678-01a.html", "30753-10.html");

        visitInTurn(order);

        assertHeldAt(2, Map.of(FEATHER, 1L, MARK, 2L));
        play.talk(player, GABRIELLE);
        assertHeldAt(3, Map.of(HERALD, 1L));
        play.talk(player, GABRIELLE);
        order.forEach(npc -> play.talk(player, npc));
        assertHeldAt(3, Map.of(HERALD, 1L));
        assertThat(play.pagesOf(player))
                .endsWith("30753-11.html", "30753-12.html", page(order.get(0), 4), page(order.get(1), 4));
    }

    /** Asks for the task, brings the trophies and comes back once more. */
    private void visitInTurn(List<Integer> order) {
        for (int i = 0; i < order.size(); i++) {
            final int npc = order.get(i);
            play.talk(player, npc);
            TROPHIES.get(npc).forEach(trophy -> bag.with(trophy, 1));
            talkTwice(npc);

            assertThat(bag.count(player, MARK)).isEqualTo(i + 1);
            final boolean isLast = i == order.size() - 1;
            assertThat(play.pagesOf(player)).endsWith(page(npc, 1), page(npc, 2), page(npc, isLast ? 4 : 3));
        }
    }

    @ParameterizedTest(name = "{0} with only the item {2}")
    @CsvSource({
        "30705, 1, 3855",
        "30705, 1, 3856",
        "30720, 1, 3853",
        "30720, 1, 3854",
        "30498, 2, 3859",
        "30498, 2, 3862",
        "30678, 2, 3860",
        "30678, 2, 3863"
    })
    void guardian_shouldAskForBothTrophies(int npc, int step, int held) {
        startedAt(step);
        bag.with(held, 1);

        play.talk(player, npc);

        assertHeldAt(step, Map.of(held, 1L));
        assertThat(play.pagesOf(player)).containsExactly(page(npc, 1));
    }

    @ParameterizedTest(name = "without the mark of {0}")
    @ValueSource(strings = {"hasMarkOfKendra", "hasMarkOfChakiris", "hasMarkOfOrven", "hasMarkOfKaiena"})
    void gabrielle_shouldWaitForEachOfTheFour(String missing) {
        startedAt(1);
        Stream.of("hasMarkOfKendra", "hasMarkOfChakiris", "hasMarkOfOrven", "hasMarkOfKaiena")
                .filter(mark -> !mark.equals(missing))
                .forEach(this::set);

        play.talk(player, GABRIELLE);
        play.click(player, GABRIELLE, "30753-09.html");

        assertThat(step()).isEqualTo(1);
        assertThat(play.pagesOf(player)).containsExactly("30753-06.html", NOTHING_HERE);
    }

    @ParameterizedTest(name = "with {0} only")
    @ValueSource(strings = {"hasMarkOfMoke", "hasMarkOfHelton"})
    void gabrielle_shouldWaitForBothJewels(String mark) {
        startedAt(2);
        set(mark);

        play.talk(player, GABRIELLE);

        assertHeldAt(2, Map.of(FEATHER, 1L));
        assertThat(play.pagesOf(player)).containsExactly("30753-10.html");
    }

    /** A lost one is won again until the guardian has taken it. */
    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({
        "27172, 1, 3858, hasMarkOfKendra",
        "20650, 1, 3855, hasMarkOfChakiris",
        "20649, 1, 3856, hasMarkOfChakiris",
        "27171, 1, 3857, hasMarkOfOrven",
        "20679, 1, 3853, hasMarkOfKaiena",
        "20680, 1, 3854, hasMarkOfKaiena",
        "27168, 2, 3862, hasMarkOfMoke",
        "27169, 2, 3863, hasMarkOfHelton"
    })
    void monster_shouldGiveOneTrophy_untilItsGuardianHasIt(int monster, int step, int trophy, String mark) {
        play.kill(player, monster);
        startedAt(step == 1 ? 2 : 1);
        play.kill(player, monster);
        assertThat(bag.content()).isEmpty();

        startedAt(step);
        play.kill(player, monster);
        play.kill(player, monster);
        assertHeldAt(step, Map.of(trophy, 1L));
        bag.takeAll(player, trophy);
        play.kill(player, monster);
        assertHeldAt(step, Map.of(trophy, 1L));
        bag.takeAll(player, trophy);
        set(mark);
        play.kill(player, monster);

        assertHeldAt(step, Map.of());
    }

    @Test
    void bloodQueen_shouldLeaveEightGhosts_whoAttackNobody() {
        startedAt(1);

        play.kill(player, BLOOD_QUEEN);

        assertThat(called).extracting(Npc::getId).hasSize(8).containsOnly(GHOST);
        verifyNoInteractions(ai);
    }

    @ParameterizedTest(name = "{0}, a draw of {1}")
    @CsvSource({"20644, 99, 3", "20645, 19, 3", "20645, 20, 0"})
    void lizardman_shouldBeAvengedByThreeZealots(int lizardman, int draw, int zealots) {
        startedAt(1);
        when(random.nextInt(100)).thenReturn(draw);

        play.kill(player, lizardman);

        assertThat(called).extracting(Npc::getId).hasSize(zealots).allMatch(id -> id == ZEALOT);
        called.forEach(zealot -> verify(ai).attack(zealot, player));
    }

    @ParameterizedTest(name = "{0}, a draw of {1}")
    @CsvSource({
        "20134, 19, 1",
        "20134, 20, 0",
        "20246, 19, 1",
        "20246, 20, 0",
        "20277, 19, 1",
        "20277, 20, 0",
        "20287, 19, 1",
        "20287, 20, 0"
    })
    void caveMonster_shouldHideTheThirdJewel_oneOfFive(int monster, int draw, int jewels) {
        startedAt(4);
        when(random.nextInt(100)).thenReturn(draw);

        play.kill(player, monster);

        assertThat(called).extracting(Npc::getId).hasSize(jewels).allMatch(id -> id == THIRD_JEWEL);
        verifyNoInteractions(ai);
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({"18001, 1, 3857", "20644, 1, 3858", "20645, 1, 3858", "20246, 4, 3861"})
    void monster_shouldCallNobody_forWhoHasTheTrophy_orIsNotAtTheStep(int monster, int step, int trophy) {
        play.kill(player, monster);
        startedAt(3);
        play.kill(player, monster);
        startedAt(step);
        bag.with(trophy, 1);
        play.kill(player, monster);
        assertThat(called).isEmpty();

        bag.takeAll(player, trophy);
        play.kill(player, monster);

        assertThat(called).isNotEmpty();
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({"18001, hasMarkOfOrven", "20644, hasMarkOfKendra", "20645, hasMarkOfKendra"})
    void monster_shouldCallNobody_afterTheMark(int monster, String mark) {
        startedAt(1);
        set(mark);

        play.kill(player, monster);

        assertThat(called).isEmpty();
    }

    @ParameterizedTest(name = "called by the monster {0}")
    @CsvSource({"18001, 1", "20644, 1", "20246, 4"})
    void calledMonster_shouldLeaveAfterThreeMinutes(int monster, int step) {
        startedAt(step);
        play.kill(player, monster);

        play.pass(Duration.ofSeconds(179));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        called.forEach(npc -> verify(spawns).despawn(npc));
    }

    @ParameterizedTest(name = "called by the monster {0}")
    @CsvSource({"18001, 3857", "20644, 3858"})
    void calledMonster_shouldPayForItsDeath_inItsLastSeconds(int monster, int trophy) {
        startedAt(1);
        play.kill(player, monster);
        final Attackable dead = called.getFirst();
        when(dead.isDead()).thenReturn(true);

        play.pass(Duration.ofMinutes(3));
        play.kill(player, dead);

        verify(spawns, never()).despawn(dead);
        assertHeldAt(1, Map.of(trophy, 1L));
    }

    @ParameterizedTest(name = "the jewel {0}")
    @CsvSource({"27165, 2, 3859, 27168, 20", "27166, 2, 3860, 27169, 20", "27167, 4, 3861, 27170, 4"})
    void jewel_shouldCallItsGuardians_thenLoseAFragment_thenFallToPieces(
            int jewelId, int step, int fragment, int guardian, int guardians) {
        startedAt(step);
        final Attackable jewel = jewel(jewelId);

        strike(player, jewel, 800);
        assertThat(called).isEmpty();
        strike(player, jewel, 799);
        assertThat(called).extracting(Npc::getId).hasSize(guardians).containsOnly(guardian);
        called.forEach(npc -> verify(ai).attack(npc, player));
        strike(player, jewel, 400);
        assertThat(bag.content()).isEmpty();
        strike(player, jewel, 399);
        strike(player, jewel, 398);
        assertHeldAt(step, Map.of(fragment, 1L));
        strike(player, jewel, 100);
        verify(spawns, never()).despawn(any());
        strike(player, jewel, 99);

        verify(spawns).despawn(jewel);
        assertThat(called).hasSize(guardians);
    }

    @Test
    void jewel_shouldCallItsGuardians_onceInEachLife() {
        startedAt(2);
        final Attackable jewel = jewel(FIRST_JEWEL);
        strike(player, jewel, 700);
        strike(player, jewel, 700);
        assertThat(called).hasSize(20);

        WorldLoopExtension.runInPass(() -> {
            Lives.end(jewel);
            Lives.begin(jewel);
        });
        strike(player, jewel, 700);
        strike(player, jewel, 700);

        assertThat(called).hasSize(40);
    }

    /** All at once, and what it has left behind counts though it is dead. */
    @Test
    void jewel_shouldGiveEverything_forOneMightyBlow() {
        startedAt(2);
        final Attackable jewel = jewel(FIRST_JEWEL);
        when(jewel.isDead()).thenReturn(true);

        strike(player, jewel, 0);

        assertThat(called).hasSize(20);
        assertHeldAt(2, Map.of(3859, 1L));
        verify(spawns, never()).despawn(any());
    }

    @Test
    void jewel_shouldGiveAFragment_toEverybodyWhoStrikesIt() {
        startedAt(2);
        final Player comrade = player(12);
        play.startQuest(comrade, NAME, 2);
        final Attackable jewel = jewel(FIRST_JEWEL);
        doReturn(false).when(bag).has(comrade, 3859);

        strike(player, jewel, 300);
        strike(comrade, jewel, 300);

        verify(bag).give(player, 3859, 1);
        verify(bag).give(comrade, 3859, 1);
        assertThat(called).hasSize(20);
    }

    @ParameterizedTest(name = "the jewel {0} at the step {1}")
    @CsvSource({"27165, 1", "27166, 1", "27167, 1", "27165, 3", "27166, 4", "27167, 3"})
    void jewel_shouldOnlyFallToPieces_forWhoDoesNotSeekIt(int jewelId, int step) {
        final Attackable jewel = jewel(jewelId);
        strike(player, jewel, 50);
        verify(spawns, never()).despawn(any());
        startedAt(step);

        strike(player, jewel, 300);
        verify(spawns, never()).despawn(any());
        strike(player, jewel, 50);

        verify(spawns).despawn(jewel);
        assertThat(called).isEmpty();
        assertThat(bag.content()).isEmpty();
    }

    @ParameterizedTest(name = "the jewel {0}, reported to its guardian")
    @CsvSource({"27165, hasMarkOfMoke", "27166, hasMarkOfHelton"})
    void jewel_shouldGiveNothing_afterTheMark(int jewelId, String mark) {
        startedAt(2);
        set(mark);

        strike(player, jewel(jewelId), 300);

        assertThat(called).isEmpty();
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void jewel_shouldLeave15Minutes_afterItsGuardiansHaveCome() {
        startedAt(2);
        final Attackable jewel = jewel(FIRST_JEWEL);
        strike(player, jewel, 700);

        play.pass(Duration.ofSeconds(899));
        verify(spawns, never()).despawn(jewel);
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(jewel);
    }

    @Test
    void jewel_shouldLeave4Minutes_afterAFragment() {
        startedAt(2);
        final Attackable jewel = jewel(FIRST_JEWEL);
        strike(player, jewel, 300);

        play.pass(Duration.ofSeconds(239));
        verify(spawns, never()).despawn(jewel);
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(jewel);
    }

    @ParameterizedTest(name = "the item {2} is lost")
    @CsvSource({"30498, 27165, 3859", "30678, 27166, 3860"})
    void lostFragment_shouldBeWonAgain(int npc, int jewelId, int fragment) {
        startedAt(2);
        TROPHIES.get(npc).forEach(trophy -> bag.with(trophy, 1));
        bag.takeAll(player, fragment);

        play.talk(player, npc);
        strike(player, jewel(jewelId), 300);
        play.talk(player, npc);

        assertHeldAt(2, Map.of(MARK, 1L));
        assertThat(play.pagesOf(player)).containsExactly(page(npc, 1), page(npc, 2));
    }

    @Test
    void theodric_shouldGiveOnePortalStone_forTheThirdFragment_andGabrielleAsksAgain() {
        when(player.getLevel()).thenReturn(50);
        startedAt(3);
        bag.with(HERALD, 1);
        play.talk(player, THEODRIC);
        play.talk(player, GILMORE);
        clickTwice(GILMORE, "30754-03.html");
        assertThat(step()).isEqualTo(4);
        play.talk(player, GABRIELLE);
        play.talk(player, GILMORE);
        play.talk(player, THEODRIC);
        play.click(player, THEODRIC, "30755-05.html");
        assertHeldAt(4, Map.of(HERALD, 1L));

        play.kill(player, CAVE_KEEPER);
        strike(player, called.getFirst(), 300);
        play.talk(player, GILMORE);
        play.talk(player, THEODRIC);
        clickTwice(THEODRIC, "30755-05.html");
        play.talk(player, THEODRIC);
        play.talk(player, GABRIELLE);

        assertThat(bag.count(player, PORTAL_STONE)).isEqualTo(1);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30755-02.html",
                        "30754-02.html",
                        "30754-03.html",
                        "30753-13.html",
                        "30754-04.html",
                        "30755-03.html",
                        NOTHING_HERE,
                        "30754-05.html",
                        "30755-04.html",
                        "30755-05.html",
                        NOTHING_HERE,
                        "30753-02.htm");
    }

    @Test
    void lostThirdFragment_shouldBeWonAgain() {
        startedAt(4);
        bag.with(THIRD_FRAGMENT, 1);
        play.kill(player, CAVE_KEEPER);
        assertThat(called).isEmpty();
        bag.takeAll(player, THIRD_FRAGMENT);

        play.kill(player, CAVE_KEEPER);
        strike(player, called.getFirst(), 300);

        assertHeldAt(4, Map.of(THIRD_FRAGMENT, 1L));
    }

    @ParameterizedTest(name = "at the step {0}")
    @CsvSource({"1, 3852", "2, 3852", "3, 3890"})
    void gabrielle_shouldGiveALostSignAgain_once(int step, int sign) {
        startedAt(step);

        talkTwice(GABRIELLE);

        assertHeldAt(step, Map.of(sign, 1L));
    }

    /** Who was on the old quest has the step and no more. */
    @ParameterizedTest(name = "at the step {0} the NPC {1}")
    @CsvSource({
        "1, 30753, 30753-06.html",
        "1, 30851, 30851-01.html",
        "1, 30705, 30705-01.html",
        "1, 30857, 30857-01.html",
        "1, 30720, 30720-01.html",
        "1, 30754, 30754-01.html",
        "1, 30755, 30755-01.html",
        "1, 30498, noquest.htm",
        "1, 30678, noquest.htm",
        "2, 30753, 30753-10.html",
        "2, 30498, 30498-01.html",
        "2, 30678, 30678-01.html",
        "2, 30754, 30754-01.html",
        "2, 30755, 30755-01.html",
        "3, 30753, 30753-12.html",
        "3, 30754, 30754-02.html",
        "4, 30753, 30753-13.html",
        "4, 30754, 30754-04.html",
        "4, 30755, 30755-03.html",
        "4, 30498, 30498-05.html",
        "4, 30851, 30851-04.html"
    })
    void everyStep_shouldGoOn_withAnEmptyBag(int step, int npc, String page) {
        startedAt(step);

        play.talk(player, npc);

        assertThat(step()).isEqualTo(step);
        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void givingUp_shouldForgetTheMarks() {
        when(player.getLevel()).thenReturn(50);
        startedAt(1);
        set("hasMarkOfKendra");
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).drop());

        play.talk(player, GABRIELLE);
        play.click(player, GABRIELLE, "30753-05.htm");
        play.talk(player, KENDRA);

        assertThat(step()).isEqualTo(1);
        assertThat(play.pagesOf(player)).containsExactly("30753-02.htm", "30753-05.htm", "30851-01.html");
    }

    private static Stream<List<Integer>> ordersOf(List<Integer> npcs) {
        if (npcs.isEmpty()) {
            return Stream.of(List.of());
        }
        return npcs.stream()
                .flatMap(first -> ordersOf(
                                npcs.stream().filter(npc -> !npc.equals(first)).toList())
                        .map(rest ->
                                Stream.concat(Stream.of(first), rest.stream()).toList()));
    }

    /** Of the task, the thanks, the others who wait and the way back to Gabrielle. */
    private static String page(int npc, int number) {
        // The second page of Moke stands behind a link.
        final int place = (npc == MOKE) && (number > 1) ? number + 1 : number;
        return npc + "-0" + place + ".html";
    }

    private Attackable jewel(int npcId) {
        final Attackable jewel = play.npc(npcId);
        WorldLoopExtension.runInPass(() -> Lives.begin(jewel));
        return jewel;
    }

    private void strike(Player striker, Attackable jewel, double healthLeft) {
        when(jewel.getMaxHp()).thenReturn(1_000);
        when(jewel.getCurrentHp()).thenReturn(healthLeft);
        play.attack(striker, jewel, false);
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

    private void assertHeldAt(int step, Map<Integer, Long> held) {
        assertThat(bag.content()).isEqualTo(held);
        assertThat(step()).isEqualTo(step);
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private void set(String mark) {
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).set(QuestCounter.named(mark), 1));
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
