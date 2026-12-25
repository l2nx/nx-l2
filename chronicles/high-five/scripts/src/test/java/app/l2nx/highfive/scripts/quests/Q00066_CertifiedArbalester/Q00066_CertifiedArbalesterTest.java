/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00066_CertifiedArbalester;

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
class Q00066_CertifiedArbalesterTest {
    private static final String NAME = "Q00066_CertifiedArbalester";
    private static final int HOLVAS = 30058;
    private static final int GAIUS = 30171;
    private static final int POITAN = 30458;
    private static final int CLAYTON = 30464;
    private static final int GAUEN = 30717;
    private static final int KAIENA = 30720;
    private static final int RINDY = 32201;
    private static final int MELDINA = 32214;
    private static final int SELSIA = 32220;
    private static final int BASILISK = 20199;
    private static final int WATCHMAN = 21102;
    private static final int GRANDIS = 20554;
    private static final int GARGOYLE = 20563;
    private static final int TIMAK_ORC = 20583;
    private static final int TIMAK_ARCHER = 20584;
    private static final int LADY = 27336;
    private static final int CRYSTAL = 9773;
    private static final int CORE = 9774;
    private static final int PAGE = 9775;
    private static final int ENCODED_PAGE = 9776;
    private static final int TRAINEE_MARK = 9777;
    private static final int FRAGMENT = 9778;
    private static final int ATTACK_ORDERS = 9779;
    private static final int TALISMAN = 9780;
    private static final int RESEARCH = 9781;
    private static final int MARK = 9782;
    private static final int DIAMOND = 7562;
    private static final int ADENA = 57;

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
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
        play = new ScriptPlay(new Q00066_CertifiedArbalester(quests, bag, spawns, ScriptPlay.timers()));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "{0} of level {1}")
    @CsvSource({"TROOPER, 39, 32201-03.html", "WARDER, 38, 32201-02.html", "WARDER, 39, 32201-01.htm"})
    void rindy_shouldAskWardersOfLevel39(PlayerClass type, int level, String page) {
        be(type, level);

        play.talk(player, RINDY);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void diamonds_shouldNotBeGivenAgain_toWhoGivesUpAndBeginsAnew() {
        be(PlayerClass.WARDER, 39);
        play.click(player, RINDY, "ACCEPT");
        WorldLoopExtension.runInPass(() -> player.getQuestState(NAME).exitQuest(true));

        play.click(player, RINDY, "ACCEPT");

        assertThat(play.pagesOf(player)).endsWith("32201-07.htm");
        assertThat(bag.content()).isEqualTo(Map.of(DIAMOND, 64L));
    }

    @Test
    void yes_shouldGiveTheDiamondsOnce() {
        be(PlayerClass.WARDER, 39);

        clickTwice(RINDY, "ACCEPT");
        clickTwice(RINDY, "32201-08.html");

        assertThat(bag.content()).isEqualTo(Map.of(DIAMOND, 64L));
        assertThat(play.pagesOf(player)).containsExactly("32201-07a.htm", "32201-08.html");
        assertThat(step()).isEqualTo(2);
    }

    /** Each link that gives or takes twice: the second time nothing changes hands. */
    @Test
    void bait_shouldLeadToTheInquisitors() {
        startedAt(1);

        talkTwice(RINDY);
        play.talk(player, CLAYTON);
        play.click(player, CLAYTON, "30464-03.html");
        play.click(player, CLAYTON, "30464-04.html");
        play.click(player, CLAYTON, "30464-05.html");
        clickTwice(CLAYTON, "30464-06.html");
        kill(WATCHMAN, 29);
        play.talk(player, CLAYTON);
        assertThat(step()).isEqualTo(3);
        kill(WATCHMAN, 2);
        assertThat(bag.content()).isEqualTo(Map.of(CRYSTAL, 30L));
        assertThat(step()).isEqualTo(4);
        play.talk(player, CLAYTON);
        kill(WATCHMAN, 1);
        assertThat(bag.content()).isEmpty();
        clickTwice(CLAYTON, "30464-09.html");
        assertHeldAt(5, CORE);
        play.click(player, CLAYTON, "30464-11.html");
        play.talk(player, CLAYTON);
        play.talk(player, POITAN);
        play.click(player, POITAN, "30458-03.html");
        assertThat(bag.content()).isEmpty();
        play.talk(player, POITAN);
        play.click(player, POITAN, "30458-05.html");
        play.click(player, POITAN, "30458-06.html");
        play.click(player, POITAN, "30458-07.html");
        play.click(player, POITAN, "30458-08.html");
        play.talk(player, CLAYTON);
        clickTwice(POITAN, "30458-09.html");
        play.talk(player, HOLVAS);
        play.click(player, HOLVAS, "30058-03.html");
        play.click(player, HOLVAS, "30058-04.html");
        clickTwice(HOLVAS, "30058-05.html");
        kill(BASILISK, 29);
        play.talk(player, HOLVAS);
        assertThat(step()).isEqualTo(7);
        kill(BASILISK, 2);
        assertThat(bag.content()).isEqualTo(Map.of(PAGE, 30L));
        assertThat(step()).isEqualTo(8);
        play.talk(player, HOLVAS);
        kill(BASILISK, 1);
        assertThat(bag.content()).isEmpty();
        clickTwice(HOLVAS, "30058-08.html");
        assertHeldAt(9, ENCODED_PAGE);
        play.talk(player, MELDINA);
        play.click(player, MELDINA, "32214-03.html");
        clickTwice(MELDINA, "32214-04.html");
        assertHeldAt(10, TRAINEE_MARK);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32201-09.html",
                        "32201-10.html",
                        "30464-02.html",
                        "30464-03.html",
                        "30464-04.html",
                        "30464-05.html",
                        "30464-06.html",
                        "30464-07.html",
                        "30464-08.html",
                        "30464-09.html",
                        "30464-11.html",
                        "30464-12.html",
                        "30458-02.html",
                        "30458-03.html",
                        "30458-04.html",
                        "30458-05.html",
                        "30458-06.html",
                        "30458-07.html",
                        "30458-08.html",
                        "30464-13.html",
                        "30458-09.html",
                        "30058-02.html",
                        "30058-03.html",
                        "30058-04.html",
                        "30058-05.html",
                        "30058-06.html",
                        "30058-07.html",
                        "30058-08.html",
                        "32214-02.html",
                        "32214-03.html",
                        "32214-04.html");
    }

    /** Who has closed the window before the last link gets the thing with the next talk. */
    @Test
    void closedWindow_shouldNotCostTheCoreOrTheEncodedPage() {
        startedAt(4);
        bag.with(CRYSTAL, 30);
        talkTwice(CLAYTON);
        assertHeldAt(5, CORE);

        startedAt(8);
        bag.takeAll(player, CORE);
        bag.with(PAGE, 30);
        talkTwice(HOLVAS);
        assertHeldAt(9, ENCODED_PAGE);

        assertThat(play.pagesOf(player))
                .containsExactly("30464-08.html", "30464-10.html", "30058-07.html", "30058-09.html");
    }

    /** Whoever judges too simply has to hear it all once more. */
    @ParameterizedTest(name = "after the answer {0}")
    @ValueSource(strings = {"32220-11.html", "32220-12.html", "32220-13.html"})
    void selsia_shouldAskAgain_untilThePlayerSeesMoreInIt(String wrong) {
        startedAt(10);
        bag.with(TRAINEE_MARK, 1);

        play.talk(player, SELSIA);
        clickTwice(SELSIA, "32220-03.html");
        assertThat(bag.content()).isEmpty();
        play.talk(player, MELDINA);
        play.talk(player, SELSIA);
        play.click(player, SELSIA, "32220-05.html");
        play.talk(player, SELSIA);
        play.click(player, SELSIA, "32220-06.html");
        play.click(player, SELSIA, "32220-09.html");
        play.click(player, SELSIA, "32220-10.html");
        play.click(player, SELSIA, wrong);
        talkTwice(SELSIA);
        play.click(player, SELSIA, "32220-13b.html");
        assertThat(step()).isEqualTo(10);
        play.click(player, SELSIA, "32220-13a.html");
        clickTwice(SELSIA, "32220-13b.html");
        play.talk(player, SELSIA);

        assertThat(step()).isEqualTo(11);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32220-02.html",
                        "32220-03.html",
                        "noquest.htm",
                        "32214-06.html",
                        "32220-04.html",
                        "32220-05.html",
                        "32220-07.html",
                        "32220-06.html",
                        "32220-09.html",
                        "32220-10.html",
                        wrong,
                        "32220-08.html",
                        "32220-07.html",
                        "noquest.htm",
                        "32220-13a.html",
                        "32220-13b.html",
                        "32220-15.html");
    }

    @Test
    void selsia_shouldGiveTheMission_alsoWithTheNextTalk() {
        startedAt(10);
        play.click(player, SELSIA, "32220-03.html");
        play.click(player, SELSIA, "32220-05.html");
        play.click(player, SELSIA, "32220-13a.html");

        play.talk(player, SELSIA);

        assertThat(play.pagesOf(player)).endsWith("32220-14.html");
        assertThat(step()).isEqualTo(11);
    }

    @Test
    void investigation_shouldLeadFromGrandisToTheLady() {
        startedAt(11);

        kill(GRANDIS, 1);
        assertHeldAt(12, FRAGMENT);
        kill(GRANDIS, 8);
        play.talk(player, SELSIA);
        assertThat(bag.content()).isEqualTo(Map.of(FRAGMENT, 9L));
        assertThat(step()).isEqualTo(12);
        kill(GRANDIS, 2);
        assertHeldAt(13, ATTACK_ORDERS);
        play.talk(player, GAIUS);
        play.click(player, GAIUS, "30171-03.html");
        play.click(player, GAIUS, "30171-05.html");
        assertThat(bag.content()).isEmpty();
        play.talk(player, GAIUS);
        play.click(player, GAIUS, "30171-06.html");
        play.click(player, GAIUS, "30171-07.html");
        clickTwice(GAIUS, "30171-08.html");
        play.talk(player, GAIUS);
        kill(GARGOYLE, 1);
        assertHeldAt(15, TALISMAN);
        kill(GARGOYLE, 8);
        play.talk(player, GAIUS);
        assertThat(step()).isEqualTo(15);
        kill(GARGOYLE, 2);
        assertThat(bag.content()).isEqualTo(Map.of(TALISMAN, 10L));
        assertThat(step()).isEqualTo(16);
        play.talk(player, GAIUS);
        talkTwice(GAUEN);
        assertThat(bag.content()).isEmpty();
        play.click(player, GAUEN, "30717-03.html");
        play.click(player, GAUEN, "30717-05.html");
        play.click(player, GAUEN, "30717-06.html");
        play.click(player, GAUEN, "30717-07.html");
        play.click(player, GAUEN, "30717-08.html");
        play.talk(player, GAIUS);
        clickTwice(GAUEN, "30717-09.html");
        play.talk(player, KAIENA);
        play.click(player, KAIENA, "30720-03.html");
        clickTwice(KAIENA, "30720-04.html");
        talkTwice(SELSIA);
        play.click(player, SELSIA, "32220-19.html");
        play.click(player, SELSIA, "32220-21.html");
        play.click(player, SELSIA, "32220-22.html");
        play.click(player, SELSIA, "32220-23.html");
        play.click(player, SELSIA, "32220-24.html");
        play.click(player, SELSIA, "32220-25.html");
        clickTwice(SELSIA, "32220-26.html");
        play.talk(player, SELSIA);

        assertThat(step()).isEqualTo(19);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "32220-16.html",
                        "30171-02.html",
                        "30171-03.html",
                        "30171-05.html",
                        "30171-04.html",
                        "30171-06.html",
                        "30171-07.html",
                        "30171-08.html",
                        "30171-09.html",
                        "30171-10.html",
                        "30171-11.html",
                        "30717-02.html",
                        "30717-04.html",
                        "30717-03.html",
                        "30717-05.html",
                        "30717-06.html",
                        "30717-07.html",
                        "30717-08.html",
                        "30171-12.html",
                        "30717-09.html",
                        "30720-02.html",
                        "30720-03.html",
                        "30720-04.html",
                        "32220-18.html",
                        "32220-20.html",
                        "32220-19.html",
                        "32220-21.html",
                        "32220-22.html",
                        "32220-23.html",
                        "32220-24.html",
                        "32220-25.html",
                        "32220-26.html",
                        "32220-27.html");
    }

    /** With a high rate of quest items the first kill may bring them all. */
    @Test
    void grandis_shouldLeadToGaius_alsoWithTheFirstKill() {
        startedAt(11);
        bag.with(FRAGMENT, 9);

        kill(GRANDIS, 1);

        assertHeldAt(13, ATTACK_ORDERS);
    }

    @ParameterizedTest(name = "at step {0} the NPC {1}: {2}")
    @CsvSource({
        "4, 30464, 30464-09.html",
        "5, 30458, 30458-05.html",
        "5, 30458, 30458-09.html",
        "8, 30058, 30058-08.html",
        "10, 32220, 32220-05.html",
        "10, 32220, 32220-06.html",
        "10, 32220, 32220-13a.html",
        "10, 32220, 32220-13b.html",
        "13, 30171, 30171-06.html",
        "13, 30171, 30171-08.html",
        "16, 30717, 30717-03.html",
        "16, 30717, 30717-09.html",
        "18, 32220, 32220-19.html",
        "18, 32220, 32220-26.html"
    })
    void link_shouldWait_untilThePageBeforeWasShown(int step, int npc, String link) {
        startedAt(step);

        play.click(player, npc, link);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(step);
    }

    /** The first kill just misses the chance of one more, the second one just meets it. */
    @ParameterizedTest(name = "the monster {1} at step {0}: {3}, and one more with {5}")
    @CsvSource({
        "3, 20781, 9773, 1, 1.0, 0.08",
        "3, 21104, 9773, 1, 1.0, 0.08",
        "3, 21102, 9773, 1, 0.84, 0",
        "3, 21103, 9773, 1, 0.86, 0",
        "3, 21105, 9773, 1, 1.0, 0.24",
        "3, 21106, 9773, 1, 1.0, 0.04",
        "3, 21107, 9773, 2, 1.0, 0.22",
        "7, 20083, 9775, 1, 1.0, 0.1",
        "7, 20144, 9775, 1, 1.0, 0.1",
        "7, 20199, 9775, 1, 0.98, 0",
        "7, 20200, 9775, 1, 0.86, 0",
        "7, 20201, 9775, 1, 1.0, 0.02",
        "7, 20202, 9775, 1, 1.0, 0.02",
        "11, 20554, 9778, 1, 0.78, 0",
        "14, 20563, 9780, 1, 0.84, 0"
    })
    void monster_shouldGiveItsTrophy_withItsChance(
            int step, int monster, int trophy, long count, double chance, double chanceOfAnother) {
        startedAt(step);

        when(random.nextDouble()).thenReturn(chanceOfAnother);
        play.kill(player, monster);
        assertThat(bag.content()).isEqualTo(Map.of(trophy, count));
        assertThat(bag.chanceOf(trophy)).isEqualTo(chance);
        when(random.nextDouble()).thenReturn(Math.max(0, chanceOfAnother - 0.001));
        play.kill(player, monster);

        assertThat(bag.count(player, trophy)).isEqualTo((2 * count) + (chanceOfAnother > 0 ? 1 : 0));
    }

    @ParameterizedTest(name = "at step {0}")
    @CsvSource({"4, 21102, 9773, 30464, 30464-07.html", "8, 20199, 9775, 30058, 30058-06.html"})
    void lostTrophies_shouldBeGatheredAgain(int step, int monster, int trophy, int npc, String page) {
        startedAt(step);

        play.talk(player, npc);
        kill(monster, 31);

        assertThat(play.pagesOf(player)).containsExactly(page);
        assertThat(bag.content()).isEqualTo(Map.of(trophy, 30L));
        assertThat(step()).isEqualTo(step);
    }

    @ParameterizedTest(name = "at step {0} the NPC {1} gives {2}")
    @CsvSource({"5, 30464, 9774", "10, 32214, 9777"})
    void lostThing_shouldBeGivenAgainOnce(int step, int npc, int item) {
        startedAt(step);

        talkTwice(npc);

        assertHeldAt(step, item);
    }

    @Test
    void lady_shouldComeWithTheSixthOrc() {
        startedAt(19);

        kill(TIMAK_ORC, 3);
        kill(TIMAK_ARCHER, 2);
        assertThat(called).isEmpty();
        play.kill(player, TIMAK_ARCHER);
        assertThat(called).extracting(Npc::getId).containsExactly(LADY);
        play.kill(player, called.getFirst());
        play.kill(player, called.getFirst());
        kill(TIMAK_ORC, 6);

        assertHeldAt(20, RESEARCH);
        assertThat(called).hasSize(1);
    }

    @Test
    void lady_shouldLeaveAfterTenMinutes_andComeAgain() {
        startedAt(19);
        kill(TIMAK_ORC, 6);

        play.pass(Duration.ofMinutes(10).minusSeconds(1));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));
        verify(spawns).despawn(called.getFirst());
        kill(TIMAK_ORC, 6);
        play.kill(player, called.getLast());

        assertThat(called).hasSize(2);
        assertHeldAt(20, RESEARCH);
    }

    @Test
    void lady_shouldStillCount_whenSheDiesInHerLastSeconds() {
        startedAt(19);
        kill(TIMAK_ORC, 6);
        when(called.getFirst().isDead()).thenReturn(true);

        play.pass(Duration.ofMinutes(10));
        verify(spawns, never()).despawn(any());
        play.kill(player, called.getFirst());

        assertHeldAt(20, RESEARCH);
    }

    @Test
    void lady_shouldBelongToWhoHasDrawnHerOut_whoeverOfThePartyKills() {
        startedAt(19);
        final Player other = player(12);
        play.startQuest(other, NAME, 19);
        kill(TIMAK_ORC, 6);

        play.kill(other, called.getFirst());
        assertThat(bag.content()).isEmpty();
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(other, player)))
                .when(party)
                .collectMembers(any());
        when(other.getParty()).thenReturn(party);
        play.kill(other, called.getFirst());

        assertHeldAt(20, RESEARCH);
        assertThat(play.stepOf(other, NAME)).isEqualTo(19);
    }

    @Test
    void selsia_shouldPayOnce_forTheResearchOnly() {
        startedAt(20);
        when(player.getPlayerClass()).thenReturn(PlayerClass.WARDER);

        play.talk(player, SELSIA);
        assertThat(bag.content()).isEmpty();
        kill(TIMAK_ORC, 6);
        play.kill(player, called.getFirst());
        play.talk(player, SELSIA);
        // The end of the quest takes its items, which the bag of the test does not know.
        bag.takeAll(player, RESEARCH);
        play.talk(player, SELSIA);
        play.talk(player, RINDY);
        when(player.getPlayerClass()).thenReturn(PlayerClass.ARBALESTER);
        play.talk(player, RINDY);

        assertThat(bag.content()).isEqualTo(Map.of(MARK, 1L, ADENA, 77_666L));
        verify(quests).rewardExperience(player, 429_546, 29_476);
        assertThat(play.pagesOf(player))
                .containsExactly("32220-27.html", "32220-28.html", "noquest.htm", "32201-06.html", "32201-05.html");
    }

    private void assertHeldAt(int step, int item) {
        assertThat(bag.content()).isEqualTo(Map.of(item, 1L));
        assertThat(step()).isEqualTo(step);
    }

    private void be(PlayerClass type, int level) {
        when(player.getPlayerClass()).thenReturn(type);
        when(player.getLevel()).thenReturn(level);
    }

    private Player player(int handle) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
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
