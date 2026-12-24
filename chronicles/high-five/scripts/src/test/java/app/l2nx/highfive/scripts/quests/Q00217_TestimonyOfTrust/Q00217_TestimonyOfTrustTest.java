/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00217_TestimonyOfTrust;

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
import app.l2nx.highfive.data.enums.CategoryType;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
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
class Q00217_TestimonyOfTrustTest {
    private static final String NAME = "Q00217_TestimonyOfTrust";
    private static final int BIOTIN = 30031;
    private static final int ASTERIOS = 30154;
    private static final int HOLLINT = 30191;
    private static final int THIFIELL = 30358;
    private static final int CLAYTON = 30464;
    private static final int MANAKIA = 30515;
    private static final int LOCKIRIN = 30531;
    private static final int KAKAI = 30565;
    private static final int NIKOLA = 30621;
    private static final int SERESIN = 30657;
    private static final int DRYAD = 20013;
    private static final int LIREIN = 20036;
    private static final int ANT_RECRUIT = 20082;
    private static final int PORTA = 20213;
    private static final int BASILISK = 20550;
    private static final int WINDSUS = 20553;
    private static final int MARK = 2734;
    private static final int LETTER_TO_ELF = 2735;
    private static final int LETTER_TO_DARKELF = 2736;
    private static final int LETTER_TO_SERESIN = 2739;
    private static final int SCROLL_OF_DARKELF = 2740;
    private static final int SCROLL_OF_ELF = 2741;
    private static final int RECOMMENDATION = 2744;
    private static final int BREATH = 2746;
    private static final int SEED = 2747;
    private static final int BLOOD = 2749;
    private static final int PLASMA = 2752;
    private static final int HONEY_DEW = 2753;
    private static final int ICHOR = 2754;
    private static final int PARASITE = 2756;
    private static final int DIAMOND = 7562;
    private static final int ADENA = 57;

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = new Bag();
    private final Quests quests = spy(new Quests());
    private final Spawns spawns = mock(Spawns.class);
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;
    /** {@code null} until one has come. */
    private Attackable leader;

    @BeforeEach
    void setUp() {
        doNothing().when(quests).rewardExperience(any(), anyLong(), anyInt());
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> {
            leader = play.npc(call.getArgument(0));
            return leader;
        });
        play = new ScriptPlay(new Q00217_TestimonyOfTrust(quests, bag, spawns, ScriptPlay.timers()));
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "{0}, level {1}, first class {2}, second class {3}")
    @CsvSource({
        "ELF, 37, false, true, 30191-02.html",
        "HUMAN, 36, false, true, 30191-01.html",
        "HUMAN, 37, true, false, 30191-01a.html",
        "HUMAN, 37, false, false, 30191-01b.html",
        "HUMAN, 37, false, true, 30191-03.htm"
    })
    void hollint_shouldAskForAHumanOfLevel37WithASecondClass(
            Race race, int level, boolean first, boolean second, String page) {
        be(race, level);
        when(player.isInCategory(CategoryType.FIRST_CLASS_GROUP)).thenReturn(first);
        when(player.isInCategory(CategoryType.HUMAN_2ND_GROUP)).thenReturn(second);

        play.talk(player, HOLLINT);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @Test
    void yes_shouldGiveBothLettersAndTheDiamonds() {
        be(Race.HUMAN, 37);
        when(player.isInCategory(CategoryType.HUMAN_2ND_GROUP)).thenReturn(true);

        play.click(player, HOLLINT, "ACCEPT");
        play.click(player, HOLLINT, "ACCEPT");

        assertThat(bag.content()).isEqualTo(Map.of(LETTER_TO_ELF, 1L, LETTER_TO_DARKELF, 1L, DIAMOND, 96L));
        assertThat(play.pagesOf(player)).containsExactly("30191-04a.htm");
    }

    @ParameterizedTest(name = "the monster {0}, a draw of {1}")
    @CsvSource({
        "20013, 32, 27121",
        "20019, 32, 27121",
        "20036, 32, 27120",
        "20044, 32, 27120",
        "20013, 33, 0",
        "20044, 33, 0"
    })
    void spirits_shouldCallTheirLeader_inAThirdOfTheCases(int monster, int draw, int expected) {
        startedAt(2);
        when(random.nextInt(100)).thenReturn(draw);

        play.kill(player, monster);

        assertThat(leader == null ? 0 : leader.getId()).isEqualTo(expected);
    }

    @ParameterizedTest(name = "first the spirit {0}, then {1}")
    @CsvSource({"20013, 20036", "20036, 20013"})
    void leaders_shouldSendBackToAsterios_inAnyOrder(int first, int second) {
        startedAt(2);

        play.kill(player, first);
        play.kill(player, leader);
        assertThat(step()).isEqualTo(2);
        play.kill(player, second);
        play.kill(player, leader);
        play.kill(player, leader);

        assertThat(step()).isEqualTo(3);
        assertThat(bag.content()).isEqualTo(Map.of(BREATH, 1L, SEED, 1L));
        play.talk(player, ASTERIOS);
        play.talk(player, ASTERIOS);
        assertThat(play.pagesOf(player)).containsExactly("30154-05.html", "30154-06.html");
        assertThat(bag.content()).isEqualTo(Map.of(SCROLL_OF_ELF, 1L));
    }

    @Test
    void leader_shouldBelongToWhoHasCalledIt_whoeverOfThePartyKills() {
        startedAt(2);
        final Player other = player(12);
        play.startQuest(other, NAME, 2);
        play.kill(player, DRYAD);

        play.kill(other, leader);
        assertThat(bag.content()).isEmpty();
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(other, player)))
                .when(party)
                .collectMembers(any());
        when(other.getParty()).thenReturn(party);
        play.kill(other, leader);

        assertThat(bag.content()).isEqualTo(Map.of(SEED, 1L));
    }

    @Test
    void leader_shouldLeaveAfter200Seconds() {
        startedAt(2);
        play.kill(player, LIREIN);

        play.pass(Duration.ofSeconds(199));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(leader);
    }

    @Test
    void leader_shouldStillCount_whenItDiesInItsLastSeconds() {
        startedAt(2);
        play.kill(player, LIREIN);
        when(leader.isDead()).thenReturn(true);

        play.pass(Duration.ofSeconds(200));
        verify(spawns, never()).despawn(any());
        play.kill(player, leader);

        assertThat(bag.content()).isEqualTo(Map.of(BREATH, 1L));
    }

    @Test
    void lostTrophyOfALeader_shouldBeWonAgain() {
        startedAt(3);
        bag.with(BREATH, 1);

        play.talk(player, ASTERIOS);
        play.kill(player, LIREIN);
        assertThat(leader).isNull();
        play.kill(player, DRYAD);
        play.kill(player, leader);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
        assertThat(bag.content()).isEqualTo(Map.of(BREATH, 1L, SEED, 1L));
        assertThat(step()).isEqualTo(3);
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({
        "20082, 2750, 2753",
        "20084, 2750, 2753",
        "20086, 2750, 2753",
        "20087, 2750, 2753",
        "20088, 2750, 2753",
        "20157, 2751, 2754",
        "20230, 2751, 2754",
        "20232, 2751, 2754",
        "20234, 2751, 2754",
        "20550, 2749, 2752"
    })
    void fifthPart_shouldBecomeTheIngredient(int monster, int part, int ingredient) {
        startedAt(6);

        kill(monster, 4);
        assertThat(bag.content()).isEqualTo(Map.of(part, 4L));
        assertThat(bag.chanceOf(part)).isEqualTo(1.0);
        kill(monster, 2);

        assertThat(bag.content()).isEqualTo(Map.of(ingredient, 1L));
        assertThat(step()).isEqualTo(6);
    }

    @ParameterizedTest(name = "the last ingredient is {0}")
    @CsvSource({"2752, 20550", "2753, 20082", "2754, 20157"})
    void clayton_shouldWaitForEachIngredient(int missing, int monster) {
        startedAt(6);
        bag.with(PLASMA, 1).with(HONEY_DEW, 1).with(ICHOR, 1).takeAll(player, missing);

        play.talk(player, CLAYTON);
        play.talk(player, THIFIELL);
        kill(monster, 5);
        assertThat(step()).isEqualTo(7);
        play.talk(player, CLAYTON);
        assertThat(step()).isEqualTo(8);
        play.talk(player, THIFIELL);
        play.talk(player, THIFIELL);

        assertThat(play.pagesOf(player))
                .containsExactly("30464-02.html", "noquest.htm", "30464-03.html", "30358-03.html", "30358-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(SCROLL_OF_DARKELF, 1L));
        assertThat(step()).isEqualTo(9);
    }

    @Test
    void lostIngredient_shouldBeReplaced_withoutAStepBack() {
        startedAt(8);
        bag.with(HONEY_DEW, 1).with(ICHOR, 1).with(BLOOD, 4);

        kill(BASILISK, 1);
        kill(ANT_RECRUIT, 1);

        assertThat(bag.content()).isEqualTo(Map.of(HONEY_DEW, 1L, ICHOR, 1L, PLASMA, 1L));
        assertThat(step()).isEqualTo(8);
    }

    @ParameterizedTest(name = "step 9 without the item {0}")
    @ValueSource(ints = {SCROLL_OF_ELF, SCROLL_OF_DARKELF})
    void hollint_shouldWaitForBothScrolls(int missing) {
        startedAt(9);
        bag.with(SCROLL_OF_ELF, 1).with(SCROLL_OF_DARKELF, 1).takeAll(player, missing);

        play.talk(player, HOLLINT);
        bag.with(missing, 1);
        play.talk(player, HOLLINT);
        play.talk(player, HOLLINT);

        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "30191-05.html", "30191-09.html");
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_TO_SERESIN, 1L));
    }

    @Test
    void windsus_shouldGiveTwoParasites_upToTen() {
        startedAt(14);

        kill(WINDSUS, 4);
        assertThat(bag.content()).isEqualTo(Map.of(PARASITE, 8L));
        assertThat(bag.chanceOf(PARASITE)).isEqualTo(1.0);
        assertThat(step()).isEqualTo(14);
        kill(WINDSUS, 2);

        assertThat(bag.content()).isEqualTo(Map.of(PARASITE, 10L));
        assertThat(step()).isEqualTo(15);
    }

    /** Every link and every handover twice: the second time gives nothing. */
    @Test
    void seresin_shouldAskForExperience_belowLevel38() {
        startedAt(10);
        bag.with(LETTER_TO_SERESIN, 1);
        when(player.getLevel()).thenReturn(37);

        talkTwice(SERESIN);
        play.click(player, SERESIN, "30657-03.html");
        assertThat(step()).isEqualTo(11);
        assertThat(bag.content()).isEqualTo(Map.of(LETTER_TO_SERESIN, 1L));
        when(player.getLevel()).thenReturn(38);
        play.talk(player, SERESIN);
        play.click(player, SERESIN, "30657-03.html");

        assertThat(play.pagesOf(player))
                .containsExactly("30657-02.html", "30657-02.html", "noquest.htm", "30657-01.html", "30657-03.html");
        assertThat(step()).isEqualTo(12);
    }

    @Test
    void letters_shouldLeadFromSeresinToTheMark_andThePayComesOnce() {
        startedAt(10);
        bag.with(LETTER_TO_SERESIN, 1);
        when(player.getLevel()).thenReturn(38);

        clickTwice(SERESIN, "30657-03.html");
        clickTwice(KAKAI, "30565-02.html");
        clickTwice(MANAKIA, "30515-02.html");
        kill(WINDSUS, 5);
        talkTwice(MANAKIA);
        talkTwice(KAKAI);
        clickTwice(LOCKIRIN, "30531-02.html");
        clickTwice(NIKOLA, "30621-02.html");
        kill(PORTA, 2);
        assertThat(step()).isEqualTo(20);
        talkTwice(NIKOLA);
        talkTwice(LOCKIRIN);
        talkTwice(HOLLINT);
        assertThat(bag.content()).isEqualTo(Map.of(RECOMMENDATION, 1L));
        talkTwice(BIOTIN);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30657-03.html",
                        "30565-02.html",
                        "30515-02.html",
                        "30515-04.html",
                        "30515-05.html",
                        "30565-04.html",
                        "30565-05.html",
                        "30531-02.html",
                        "30621-02.html",
                        "30621-04.html",
                        "30621-05.html",
                        "30531-04.html",
                        "30531-05.html",
                        "30191-06.html",
                        "30191-07.html",
                        "30031-01.html",
                        "noquest.htm");
        assertThat(bag.content()).isEqualTo(Map.of(RECOMMENDATION, 1L, MARK, 1L, ADENA, 252_212L));
        verify(quests).rewardExperience(player, 1_390_298, 92_782);
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private void be(Race race, int level) {
        when(player.getRace()).thenReturn(race);
        when(player.getLevel()).thenReturn(level);
    }

    private Player player(int handle) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        return made;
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
