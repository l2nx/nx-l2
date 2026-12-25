/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00171_ActsOfEvil;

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

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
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
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00171_ActsOfEvilTest {
    private static final String NAME = "Q00171_ActsOfEvil";
    private static final int ARODIN = 30207;
    private static final int ALVAH = 30381;
    private static final int TYRA = 30420;
    private static final int NETI = 30425;
    private static final int ROLENTO = 30437;
    private static final int BURAI = 30617;
    private static final int ORC_ARCHER = 20496;
    private static final int BUGBEAR = 20062;
    private static final int GENERAL = 20438;
    private static final int TROOP = 27190;
    private static final int MOLD = 4239;
    private static final int BILL = 4240;
    private static final int CONTRACT = 4245;
    private static final int DIRECTIVES = 4246;
    private static final int CERTIFICATE = 4247;
    private static final int CARGOBOX = 4248;
    private static final int HEAD = 4249;
    private static final int ADENA = 57;
    private static final Map<Integer, Long> ALL_REPORTS = Map.of(4241, 1L, 4242, 1L, 4243, 1L, 4244, 1L);

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = spy(new Bag());
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final NpcAi ai = mock(NpcAi.class);
    private final List<Attackable> troops = new ArrayList<>();
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        when(random.nextInt(100)).thenReturn(99);
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> {
            final Attackable troop = play.npc(call.getArgument(0));
            Lives.begin(troop);
            troops.add(troop);
            return troop;
        });
        play = new ScriptPlay(new Q00171_ActsOfEvil(quests, bag, spawns, ScriptPlay.timers(), speech, ai));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"26, 30381-01.htm, 30381-01.htm", "27, 30381-02.htm, 30381-03.htm"})
    void alvah_shouldHire_fromLevel27(int level, String offer, String answer) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, ALVAH);
        play.click(player, ALVAH, "30381-03.htm");

        assertThat(play.pagesOf(player)).containsExactly(offer, answer);
    }

    /** Each handover twice: the second time gives nothing. */
    @Test
    void cargo_shouldReachTyra_andTheBillArodin() {
        when(player.getLevel()).thenReturn(27);
        play.click(player, ALVAH, "30381-03.htm");
        play.talk(player, ALVAH);
        play.talk(player, BURAI);
        play.talk(player, ARODIN);
        assertThat(step()).isEqualTo(2);
        play.click(player, ARODIN, "30207-01a.html");
        play.talk(player, ALVAH);
        bag.with(MOLD, 19);
        play.talk(player, ARODIN);
        play.talk(player, TYRA);
        assertThat(step()).isEqualTo(2);
        bag.with(MOLD, 1);
        play.talk(player, ARODIN);
        talkTwice(TYRA);
        assertHeldAt(3, Map.of(BILL, 1L));
        play.talk(player, ALVAH);
        talkTwice(ARODIN);
        assertHeldAt(4, Map.of());
        play.talk(player, TYRA);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30381-03.htm",
                        "30381-04.html",
                        "30617-01.html",
                        "30207-01.html",
                        "30207-01a.html",
                        "30381-05.html",
                        "30207-02.html",
                        "30420-01.html",
                        "30207-03.html",
                        "30420-02.html",
                        "30420-03.html",
                        "30381-05.html",
                        "30207-04.html",
                        "30207-05.html",
                        "30420-04.html");
    }

    @Test
    void proof_shouldLeadFromAlvahToRolento() {
        startedAt(4);

        play.talk(player, ALVAH);
        clickTwice(ALVAH, "30381-07.html");
        assertThat(step()).isEqualTo(5);
        play.talk(player, ALVAH);
        ALL_REPORTS.forEach((report, _) -> bag.with(report, 1));
        talkTwice(ALVAH);
        assertHeldAt(6, Map.of());
        bag.with(CONTRACT, 1).with(DIRECTIVES, 1);
        play.talk(player, ALVAH);
        clickTwice(ALVAH, "30381-12.html");
        assertHeldAt(7, Map.of(CONTRACT, 1L, DIRECTIVES, 1L));
        play.talk(player, ALVAH);
        talkTwice(NETI);
        assertThat(step()).isEqualTo(8);
        play.talk(player, ALVAH);
        play.talk(player, ROLENTO);
        play.click(player, ROLENTO, "30437-03.html");
        clickTwice(ROLENTO, "30437-04.html");
        assertHeldAt(9, Map.of(DIRECTIVES, 1L, CERTIFICATE, 1L, CARGOBOX, 1L));
        play.talk(player, ROLENTO);
        play.talk(player, NETI);
        play.talk(player, ALVAH);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30381-06.html",
                        "30381-07.html",
                        "30381-08.html",
                        "30381-09.html",
                        "30381-10.html",
                        "30381-11.html",
                        "30381-12.html",
                        "30381-13.html",
                        "30425-01.html",
                        "30425-02.html",
                        "30381-14.html",
                        "30437-02.html",
                        "30437-03.html",
                        "30437-04.html",
                        "30437-05.html",
                        "30425-03.html",
                        "30381-15.html");
    }

    @Test
    void burai_shouldTurnAgainstTheOlMahums_andBothSidesPayOnce() {
        startedAt(9);
        bag.with(DIRECTIVES, 1).with(CERTIFICATE, 1).with(CARGOBOX, 1);

        play.talk(player, BURAI);
        play.click(player, BURAI, "30617-03.html");
        play.click(player, BURAI, "30617-04.html");
        clickTwice(BURAI, "30617-05.html");
        assertHeldAt(10, Map.of());
        play.talk(player, ROLENTO);
        play.talk(player, ALVAH);
        bag.with(HEAD, 29);
        play.talk(player, BURAI);
        assertHeldAt(10, Map.of(HEAD, 29L));
        bag.with(HEAD, 1);
        talkTwice(BURAI);
        assertHeldAt(11, Map.of(ADENA, 8_000L));
        verify(quests, never()).rewardExperience(any(), anyLong(), anyInt());
        talkTwice(ALVAH);

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 103_000L));
        verify(quests).rewardExperience(player, 159_820, 9_182);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30617-02.html",
                        "30617-03.html",
                        "30617-04.html",
                        "30617-05.html",
                        "30437-06.html",
                        "30381-16.html",
                        "30617-06.html",
                        "30617-07.html",
                        "30617-08.html",
                        "30381-17.html",
                        "alreadycompleted.htm");
    }

    @ParameterizedTest(name = "the monster {0} at the step {1}")
    @CsvSource({
        "20496, 2, 4239, 0.53, 20",
        "20497, 2, 4239, 0.55, 20",
        "20498, 2, 4239, 0.51, 20",
        "20499, 2, 4239, 0.5, 20",
        "20066, 10, 4249, 0.5, 30"
    })
    void monster_shouldGiveItsTrophy_withItsChance_upToTheNumberNeeded(
            int monster, int step, int trophy, double chance, int needed) {
        startedAt(step);

        play.kill(player, monster);
        assertThat(bag.content()).isEqualTo(Map.of(trophy, 1L));
        bag.with(trophy, needed - 2);
        play.kill(player, monster);
        play.kill(player, monster);

        assertHeldAt(step, Map.of(trophy, (long) needed));
        assertThat(bag.chanceOf(trophy)).isEqualTo(chance);
    }

    @ParameterizedTest(name = "the bugbear {0}")
    @ValueSource(ints = {20062, 20064})
    void bugbear_shouldGiveTheReportsInTurn_theFirstForCertain(int bugbear) {
        startedAt(5);

        for (int report = 4241; report <= 4244; report++) {
            assertThat(bag.has(player, report)).isFalse();
            play.kill(player, bugbear);
            assertThat(bag.count(player, report)).isEqualTo(1);
            assertThat(bag.chanceOf(report)).isEqualTo(report == 4241 ? 1.0 : 0.2);
        }
        play.kill(player, bugbear);

        assertHeldAt(5, ALL_REPORTS);
    }

    @ParameterizedTest(name = "without {0}")
    @ValueSource(ints = {4241, 4242, 4243, 4244})
    void alvah_shouldAskForEveryReport_andALostOneIsFoundAgain(int lost) {
        startedAt(5);
        ALL_REPORTS.forEach((report, _) -> bag.with(report, 1));
        bag.takeAll(player, lost);

        play.talk(player, ALVAH);
        play.kill(player, BUGBEAR);
        assertHeldAt(5, ALL_REPORTS);
        play.talk(player, ALVAH);

        assertHeldAt(6, Map.of());
        assertThat(play.pagesOf(player)).containsExactly("30381-08.html", "30381-09.html");
    }

    @Test
    void general_shouldCarryBothPapers_withOneChance() {
        startedAt(6);

        play.kill(player, GENERAL);
        play.kill(player, GENERAL);

        assertHeldAt(6, Map.of(CONTRACT, 1L, DIRECTIVES, 1L));
        assertThat(bag.chanceOf(CONTRACT)).isEqualTo(0.1);
    }

    @ParameterizedTest(name = "at the step {0} without {1}")
    @CsvSource({
        "6, 4245, 4246",
        "6, 4246, 4245",
        "7, 4245, 4246",
        "7, 4246, 4245",
        "8, 4245, 4246",
        "8, 4246, 4245",
        "9, 4246, 4247"
    })
    void lostPaper_shouldBeFoundAgain_untilItIsHandedOver(int step, int lost, int held) {
        startedAt(step);
        bag.with(held, 1);

        play.kill(player, GENERAL);

        assertHeldAt(step, Map.of(held, 1L, lost, 1L));
    }

    @Test
    void general_shouldGiveNoSecondContract_afterRolentoHasTakenIt() {
        startedAt(9);

        play.kill(player, GENERAL);

        assertHeldAt(9, Map.of(DIRECTIVES, 1L));
        assertThat(bag.chanceOf(DIRECTIVES)).isEqualTo(0.1);
    }

    @ParameterizedTest(name = "the paper {0} alone")
    @ValueSource(ints = {CONTRACT, DIRECTIVES})
    void alvah_shouldAskForBothPapers(int held) {
        startedAt(6);
        bag.with(held, 1);

        play.talk(player, ALVAH);
        play.click(player, ALVAH, "30381-12.html");

        assertHeldAt(6, Map.of(held, 1L));
        assertThat(play.pagesOf(player)).containsExactly("30381-10.html", "noquest.htm");
    }

    @Test
    void rolento_shouldAskForTheContract_andTakeOneFoundAgain() {
        startedAt(8);

        play.talk(player, ROLENTO);
        play.click(player, ROLENTO, "30437-04.html");
        assertHeldAt(8, Map.of());
        play.kill(player, GENERAL);
        play.talk(player, ROLENTO);
        play.click(player, ROLENTO, "30437-04.html");

        assertHeldAt(9, Map.of(DIRECTIVES, 1L, CERTIFICATE, 1L, CARGOBOX, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly("noquest.htm", "noquest.htm", "30437-02.html", "30437-04.html");
    }

    @ParameterizedTest(name = "without {0}")
    @ValueSource(ints = {DIRECTIVES, CERTIFICATE, CARGOBOX})
    void burai_shouldAskForAllThree_andALostOneIsFoundAgain(int lost) {
        startedAt(9);
        bag.with(DIRECTIVES, 1).with(CERTIFICATE, 1).with(CARGOBOX, 1).takeAll(player, lost);

        play.talk(player, BURAI);
        play.click(player, BURAI, "30617-05.html");
        assertThat(step()).isEqualTo(9);
        talkTwice(ROLENTO);
        play.kill(player, GENERAL);
        assertHeldAt(9, Map.of(DIRECTIVES, 1L, CERTIFICATE, 1L, CARGOBOX, 1L));
        play.click(player, BURAI, "30617-05.html");

        assertHeldAt(10, Map.of());
        assertThat(play.pagesOf(player))
                .containsExactly("30617-01.html", "noquest.htm", "30437-05.html", "30437-05.html", "30617-05.html");
    }

    @Test
    void lostBill_shouldBeWrittenAgainOnce() {
        startedAt(3);

        play.talk(player, ARODIN);
        assertThat(step()).isEqualTo(3);
        talkTwice(TYRA);
        assertHeldAt(3, Map.of(BILL, 1L));
        play.talk(player, ARODIN);

        assertHeldAt(4, Map.of());
        assertThat(play.pagesOf(player))
                .containsExactly("30207-03.html", "30420-03.html", "30420-03.html", "30207-04.html");
    }

    @ParameterizedTest(name = "{0} molds before the kill and a draw of {1}")
    @CsvSource({"3, 0, 0", "4, 99, 1", "5, 0, 0", "8, 0, 0", "9, 24, 1", "9, 25, 0", "19, 24, 1", "20, 0, 0"})
    void troop_shouldComeAtTheFifthMold_andNowAndThenFromTheTenth(int molds, int draw, int coming) {
        startedAt(2);
        bag.with(MOLD, molds);
        when(random.nextInt(100)).thenReturn(draw);

        play.kill(player, ORC_ARCHER);

        assertThat(troops).extracting(Npc::getId).hasSize(coming).allMatch(id -> id == TROOP);
        for (Attackable troop : troops) {
            verify(ai).attack(troop, player);
        }
    }

    @Test
    void troop_shouldLeaveWithAWord_after200Seconds_andAnotherMayCome() {
        startedAt(2);
        final Attackable first = callATroop();

        play.pass(Duration.ofSeconds(199));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(speech).say(first, NpcStringId.YOU_SHOULD_CONSIDER_GOING_BACK);
        verify(spawns).despawn(first);
        final Attackable second = callATroop();
        play.pass(Duration.ofSeconds(200));

        verify(spawns).despawn(second);
        assertThat(troops).hasSize(2);
    }

    @Test
    void troop_shouldBeLeftAlone_whenItIsDead() {
        startedAt(2);
        final Attackable troop = callATroop();
        when(troop.isDead()).thenReturn(true);

        play.pass(Duration.ofSeconds(200));
        bag.takeAll(player, MOLD);
        play.kill(player, troop);

        verify(spawns, never()).despawn(any());
        verify(speech, never()).say(any(), any());
        assertHeldAt(2, Map.of());
    }

    @ParameterizedTest(name = "the monster {0}")
    @ValueSource(ints = {20496, 20062, 20438, 20066})
    void monster_shouldGiveNothing_toAStranger_norOutsideItsStep(int monster) {
        play.kill(player, monster);
        startedAt(1);
        play.kill(player, monster);
        startedAt(11);
        play.kill(player, monster);

        assertThat(bag.content()).isEmpty();
        assertThat(troops).isEmpty();
    }

    /** Who was on the old quest has the step and no more. */
    @ParameterizedTest(name = "at the step {0}")
    @CsvSource({
        "1, 30207, 30207-01.html",
        "2, 30420, 30420-01.html",
        "3, 30420, 30420-03.html",
        "4, 30381, 30381-06.html",
        "5, 30381, 30381-08.html",
        "6, 30381, 30381-10.html",
        "7, 30425, 30425-01.html",
        "8, 30381, 30381-14.html",
        "9, 30437, 30437-05.html",
        "10, 30617, 30617-06.html",
        "11, 30381, 30381-17.html"
    })
    void everyStep_shouldGoOn_withAnEmptyBag(int step, int npc, String page) {
        startedAt(step);

        play.talk(player, npc);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void givingUp_shouldLeaveTheOfferOpen() {
        when(player.getLevel()).thenReturn(27);
        startedAt(9);
        WorldLoopExtension.runInPass(() -> player.getQuestState(NAME).exitQuest(true));

        play.talk(player, ALVAH);
        play.click(player, ALVAH, "30381-03.htm");

        assertThat(step()).isEqualTo(1);
        assertThat(play.pagesOf(player)).containsExactly("30381-02.htm", "30381-03.htm");
    }

    /** What a quest names as its items is taken when it ends. */
    @Test
    void end_shouldTakeEveryItemOfTheQuest() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken).containsExactlyInAnyOrder(4239, 4240, 4241, 4242, 4243, 4244, 4245, 4246, 4247, 4248, 4249);
    }

    @ParameterizedTest(name = "the monster {0} at the step {1}")
    @CsvSource({"20496, 2", "20062, 5", "20438, 6", "20066, 10"})
    void trophy_shouldBeOfTheKiller_notOfTheParty(int monster, int step) {
        startedAt(step);
        final Player friend = player(12);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(friend, player)))
                .when(party)
                .collectMembers(any());
        when(friend.getParty()).thenReturn(party);

        for (int kill = 0; kill < 5; kill++) {
            play.kill(friend, monster);
        }

        assertThat(bag.content()).isEmpty();
    }

    @Test
    void general_shouldGiveNoPapers_afterTheirStep() {
        startedAt(10);

        play.kill(player, GENERAL);

        assertThat(bag.content()).isEmpty();
    }

    /** The fifth mold brings one for certain. */
    private Attackable callATroop() {
        bag.takeAll(player, MOLD);
        bag.with(MOLD, 4);
        play.kill(player, ORC_ARCHER);
        return troops.getLast();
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

    private int step() {
        return play.stepOf(player, NAME);
    }
}
