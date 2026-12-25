/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00334_TheWishingPotion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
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
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.quest.view.TutorialMarkShown;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.world.spawn.Spawns;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.random.RandomGenerator;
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
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00334_TheWishingPotionTest {
    private static final String NAME = "Q00334_TheWishingPotion";
    private static final int TORAI = 30557;
    private static final int MATILD = 30738;
    private static final int RUPINA = 30742;
    private static final int CHEST = 30743;
    private static final int TREE = 27139;
    private static final int GRIMA = 27135;
    private static final int SUCCUBUS = 27136;
    private static final int DEMON_KING = 27138;
    private static final int ALEXANDROSANCHES = 27153;
    private static final int BONAPARTERIUS = 27154;
    private static final int RAMSEBALIUS = 27155;
    private static final int WHISPERING_WIND = 20078;
    private static final int AMBER_BASILISK = 20199;

    private static final int POTION = 3467;
    private static final int CROWN = 3468;
    private static final int CERTIFICATE = 3469;
    private static final int TEXT = 3678;
    private static final int BOOK = 3679;
    private static final int RECIPE_1 = 3680;
    private static final int RECIPE_2 = 3681;
    private static final int ORB = 3682;
    private static final int SCROLL = 3683;
    private static final int AMBER_SCALE = 3684;
    private static final int WIND_SOULSTONE = 3685;
    private static final int NECKLACE = 931;
    private static final int ADENA = 57;
    private static final int[] INGREDIENTS = {3684, 3685, 3686, 3687, 3688, 3689, 3690, 3691};

    private static final String LOVE = "7";
    private static final String WEALTH = "8";
    private static final String POWER = "9";
    private static final String WISDOM = "10";
    private static final Duration CEREMONY = Duration.ofSeconds(11);

    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Bag bag = spy(new Bag());
    private final Spawns spawns = mock(Spawns.class);
    private final Speech speech = mock(Speech.class);
    private final List<Attackable> guests = new ArrayList<>();
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Attackable matild;
    private Player player;

    @BeforeEach
    void setUp() {
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        when(spawns.spawnNear(anyInt(), any())).thenAnswer(call -> {
            final Attackable guest = play.npc(call.getArgument(0));
            Lives.begin(guest);
            guests.add(guest);
            return guest;
        });
        play = new ScriptPlay(new Q00334_TheWishingPotion(new Quests(), bag, spawns, ScriptPlay.timers(), speech));
        matild = play.npc(MATILD);
        player = player(11);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"29, 30738-01.html, 30738-01.html", "30, 30738-02.html, 30738-04.htm"})
    void matild_shouldAskForHelp_fromLevel30(int level, String offer, String answer) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, matild);
        play.click(player, matild, "QUEST_ACCEPTED");

        assertThat(play.pagesOf(player)).containsExactly(offer, answer);
    }

    /** Each link and each talk that hands something over twice: the second time gives nothing. */
    @Test
    void potion_shouldBeMade_fromTheBookToTheOrb() {
        when(player.getLevel()).thenReturn(30);

        play.talk(player, matild);
        play.click(player, matild, "1");
        clickTwice("QUEST_ACCEPTED");
        assertHeldAt(1, Map.of(TEXT, 1L));
        play.talk(player, matild);
        play.kill(player, TREE);
        play.kill(player, TREE);
        assertHeldAt(2, Map.of(TEXT, 1L, BOOK, 1L));
        play.talk(player, matild);
        clickTwice("2");
        assertHeldAt(3, Map.of(RECIPE_1, 1L, RECIPE_2, 1L));
        play.talk(player, matild);
        haveAllIngredientsBut(AMBER_SCALE);
        play.kill(player, AMBER_BASILISK);
        assertThat(step()).isEqualTo(4);
        play.talk(player, matild);
        play.click(player, matild, "3");
        clickTwice("4");
        assertHeldAt(5, Map.of(POTION, 1L, ORB, 1L));
        play.talk(player, matild);
        play.click(player, matild, "5");

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30738-02.html",
                        "30738-03.htm",
                        "30738-04.htm",
                        "30738-05.html",
                        "30738-06.html",
                        "30738-07.html",
                        "30738-08.html",
                        "30738-09.html",
                        "30738-10.html",
                        "30738-11.html",
                        "noquest.htm",
                        "30738-12.html",
                        "30738-13.html");
        verify(player, times(5)).tell(new TutorialMarkShown(334));
    }

    @ParameterizedTest(name = "the monster {0}")
    @CsvSource({
        "20199, 3684",
        "20078, 3685",
        "20250, 3686",
        "20227, 3687",
        "20168, 3688",
        "20087, 3689",
        "20088, 3689",
        "20192, 3690",
        "20193, 3690",
        "20248, 3691",
        "20249, 3691"
    })
    void monster_shouldGiveItsIngredient_onceInTen(int monster, int ingredient) {
        startedAt(3);

        play.kill(player, monster);
        play.kill(player, monster);

        assertHeldAt(3, Map.of(ingredient, 1L));
        assertThat(bag.chanceOf(ingredient)).isEqualTo(0.1);
    }

    @ParameterizedTest(name = "without {0}")
    @CsvSource({
        "3684, 20199",
        "3685, 20078",
        "3686, 20250",
        "3687, 20227",
        "3688, 20168",
        "3689, 20087",
        "3690, 20192",
        "3691, 20248"
    })
    void matild_shouldAskForEveryIngredient_andALostOneIsFoundAgain(int missing, int monster) {
        startedAt(4);
        bag.with(RECIPE_1, 1).with(RECIPE_2, 1);
        haveAllIngredientsBut(missing);

        play.talk(player, matild);
        play.click(player, matild, "3");
        play.click(player, matild, "4");
        assertThat(bag.has(player, POTION)).isFalse();
        assertThat(bag.content()).hasSize(9);
        play.kill(player, monster);
        play.talk(player, matild);
        play.click(player, matild, "4");

        assertHeldAt(5, Map.of(POTION, 1L, ORB, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly("30738-08.html", "noquest.htm", "noquest.htm", "30738-09.html", "30738-11.html");
    }

    @Test
    void monsters_shouldGiveNothing_outsideTheHunt() {
        play.kill(player, TREE);
        play.kill(player, WHISPERING_WIND);
        startedAt(2);
        play.kill(player, WHISPERING_WIND);
        startedAt(3);
        play.kill(player, TREE);
        startedAt(5);
        play.kill(player, WHISPERING_WIND);

        assertThat(bag.content()).isEmpty();
    }

    @ParameterizedTest(name = "the killer is on the quest: {0}")
    @ValueSource(booleans = {true, false})
    void ingredient_shouldGoToThePartyMemberWhoStillNeedsIt(boolean onTheQuest) {
        startedAt(3);
        final Player killer = player(12);
        if (onTheQuest) {
            play.startQuest(killer, NAME, 3);
            doReturn(true).when(bag).has(killer, WIND_SOULSTONE);
        }
        together(killer, killer, player);

        play.kill(killer, WHISPERING_WIND);

        verify(bag).collectUntil(eq(player), any(), eq(WIND_SOULSTONE), anyInt(), anyInt(), anyDouble(), any());
        assertThat(bag.count(player, WIND_SOULSTONE)).isEqualTo(1);
    }

    @Test
    void book_shouldGoToThePartyMemberWhoStillNeedsIt() {
        startedAt(1);
        final Player killer = player(12);
        play.startQuest(killer, NAME, 2);
        together(killer, killer, player);
        doReturn(true).when(bag).has(killer, BOOK);

        play.kill(killer, TREE);

        assertThat(step()).isEqualTo(2);
        assertThat(play.stepOf(killer, NAME)).isEqualTo(2);
        verify(bag).giveQuestItem(player, BOOK, 1);
    }

    @Test
    void lostBook_shouldBeFoundAgain() {
        startedAt(2);

        play.talk(player, matild);
        play.click(player, matild, "2");
        assertHeldAt(2, Map.of(TEXT, 1L));
        play.kill(player, TREE);
        play.talk(player, matild);
        play.click(player, matild, "2");

        assertHeldAt(3, Map.of(RECIPE_1, 1L, RECIPE_2, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly("30738-05.html", "noquest.htm", "30738-06.html", "30738-07.html");
    }

    @Test
    void secondPotion_shouldNeedAllIngredientsAgain_andTheOrbStaysOne() {
        startedAt(5);
        bag.with(ORB, 1);

        play.talk(player, matild);
        clickTwice("6");
        assertHeldAt(5, Map.of(ORB, 1L, RECIPE_1, 1L, RECIPE_2, 1L));
        play.talk(player, matild);
        haveAllIngredientsBut(AMBER_SCALE);
        play.kill(player, AMBER_BASILISK);
        assertThat(step()).isEqualTo(4);
        play.talk(player, matild);
        play.click(player, matild, "3");
        play.click(player, matild, "4");
        assertHeldAt(5, Map.of(ORB, 1L, POTION, 1L));
        play.talk(player, matild);
        play.click(player, matild, "6");

        assertHeldAt(5, Map.of(ORB, 1L, POTION, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30738-12.html",
                        "30738-15.html",
                        "30738-15.html",
                        "30738-08.html",
                        "30738-09.html",
                        "30738-10.html",
                        "30738-11.html",
                        "30738-12.html",
                        "30738-15a.html");
    }

    @ParameterizedTest(name = "without {0}")
    @ValueSource(ints = {RECIPE_1, RECIPE_2})
    void lostRecipe_shouldBeWrittenAgain_duringTheSecondHunt(int lost) {
        startedAt(5);
        bag.with(ORB, 1);
        play.click(player, matild, "6");
        bag.takeAll(player, lost);

        play.talk(player, matild);
        play.talk(player, matild);

        assertHeldAt(5, Map.of(ORB, 1L, RECIPE_1, 1L, RECIPE_2, 1L));
    }

    @ParameterizedTest(name = "the wish {0} with a draw of {2} out of {1}")
    @CsvSource({"7, 2, 0, 30742, 1", "7, 2, 1, 27136, 4", "8, 3, 0, 27135, 3", "9, 3, 1, 27153, 1", "10, 1, 0, 30743, 1"
    })
    void wish_shouldBringItsGuests(String wish, int outcomes, int draw, int guest, int count) {
        readyToWish();
        when(random.nextInt(outcomes)).thenReturn(draw);

        play.click(player, matild, wish);
        assertHeldAt(5, Map.of(ORB, 1L));
        play.pass(CEREMONY);

        assertThat(guests).extracting(Npc::getId).hasSize(count).containsOnly(guest);
        assertHeldAt(5, Map.of(ORB, 1L));
        assertThat(play.pagesOf(player)).containsExactly(pageOf(wish));
    }

    @ParameterizedTest(name = "the wish {0} with a draw of {1}")
    @CsvSource({"8, 1, 57, 10000", "8, 2, 57, 10000", "9, 0, 3469, 1", "9, 2, 3468, 1"})
    void wish_shouldBringItsGift(String wish, int draw, int gift, long count) {
        readyToWish();
        when(random.nextInt(3)).thenReturn(draw);

        play.click(player, matild, wish);
        play.pass(CEREMONY);

        assertHeldAt(5, Map.of(ORB, 1L, gift, count));
        assertThat(guests).isEmpty();
        assertThat(play.pagesOf(player)).containsExactly(pageOf(wish));
    }

    @Test
    void ceremony_shouldGoStepByStep_andFulfilTheWishOnce() {
        readyToWish();
        when(random.nextInt(3)).thenReturn(1);
        play.click(player, matild, WEALTH);

        play.pass(Duration.ofSeconds(2));
        verify(speech, never()).shout(any(), any());
        play.pass(Duration.ofSeconds(1));
        verify(speech).shout(matild, NpcStringId.OK_EVERYBODY_PRAY_FERVENTLY);
        play.pass(Duration.ofSeconds(4));
        verify(speech).shout(matild, NpcStringId.BOTH_HANDS_TO_HEAVEN_EVERYBODY_YELL_TOGETHER);
        play.pass(Duration.ofSeconds(3));
        assertThat(bag.content()).isEqualTo(Map.of(ORB, 1L));
        play.pass(Duration.ofSeconds(1));
        verify(speech).shout(matild, NpcStringId.ONE_TWO_MAY_YOUR_DREAMS_COME_TRUE);
        assertThat(bag.content()).isEqualTo(Map.of(ORB, 1L, ADENA, 10_000L));
        play.pass(Duration.ofMinutes(1));
        play.talk(player, matild);

        assertThat(bag.content()).isEqualTo(Map.of(ORB, 1L, ADENA, 10_000L));
        assertThat(play.pagesOf(player)).containsExactly("30738-17.html", "30738-12.html");
    }

    @ParameterizedTest(name = "the wish {0}")
    @ValueSource(strings = {LOVE, WEALTH, POWER, WISDOM})
    void wish_shouldNeedAPotion(String wish) {
        startedAt(5);

        play.click(player, matild, "5");
        play.click(player, matild, wish);
        play.pass(CEREMONY);

        assertThat(play.pagesOf(player)).containsExactly("30738-14.html", "30738-14.html");
        assertThat(guests).isEmpty();
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void secondWish_shouldWaitForTheEndOfTheCeremony_andKeepThePotion() {
        readyToWish();
        bag.with(POTION, 1);
        final Player other = player(12);
        play.startQuest(other, NAME, 5);

        play.click(player, matild, WISDOM);
        play.click(player, matild, WISDOM);
        play.click(other, matild, WISDOM);
        assertThat(bag.count(player, POTION)).isEqualTo(1);
        play.pass(CEREMONY);
        assertThat(guests).hasSize(1);
        play.click(other, matild, WISDOM);
        play.pass(CEREMONY);

        assertThat(guests).hasSize(2);
        assertThat(bag.count(player, POTION)).isZero();
        assertThat(play.pagesOf(player)).containsExactly("30738-19.html", "30738-20.html");
        assertThat(play.pagesOf(other)).containsExactly("30738-20.html", "30738-19.html");
    }

    @Test
    void ceremony_shouldBeHeldAgain_forWhoLeftInTheMiddle() {
        readyToWish();
        play.click(player, matild, WISDOM);
        play.pass(Duration.ofSeconds(5));
        WorldLoopExtension.runInPass(() -> Lives.end(player));
        play.pass(CEREMONY);
        assertThat(guests).isEmpty();
        WorldLoopExtension.runInPass(() -> Lives.begin(player));

        play.talk(player, matild);
        play.talk(player, matild);
        play.pass(CEREMONY);
        play.talk(player, matild);
        play.pass(CEREMONY);

        assertThat(guests).extracting(Npc::getId).containsExactly(CHEST);
        assertThat(play.pagesOf(player))
                .containsExactly("30738-19.html", "30738-19.html", "30738-19.html", "30738-12.html");
    }

    @Test
    void ceremonyOfAnother_shouldBeWaitedFor_byWhoComesBack() {
        readyToWish();
        play.click(player, matild, WISDOM);
        WorldLoopExtension.runInPass(() -> Lives.end(player));
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
        final Player other = player(12);
        play.startQuest(other, NAME, 5);
        bag.with(POTION, 1);
        play.click(other, matild, WISDOM);

        play.talk(player, matild);
        play.pass(CEREMONY);
        assertThat(guests).hasSize(1);
        play.talk(player, matild);
        play.pass(CEREMONY);

        assertThat(guests).hasSize(2);
        assertThat(play.pagesOf(player)).containsExactly("30738-19.html", "30738-20.html", "30738-19.html");
    }

    @Test
    void wish_shouldBringNothing_toWhoGaveUpDuringTheCeremony() {
        readyToWish();
        play.click(player, matild, WISDOM);
        giveUp();

        play.pass(CEREMONY);

        assertThat(guests).isEmpty();
    }

    @ParameterizedTest(name = "{2} after {3} seconds")
    @CsvSource({
        "7, 0, 30742, 120, I_WILL_MAKE_YOUR_LOVE_COME_TRUE_LOVE_LOVE_LOVE, ",
        "7, 1, 27136, 200, DO_YOU_WANT_US_TO_LOVE_YOU_OH, ",
        "8, 0, 27135, 200, OH_OH_OH, ",
        "9, 1, 27153, 200, WHO_IS_CALLING_THE_LORD_OF_DARKNESS, OH_IT_S_NOT_AN_OPPONENT_OF_MINE_HA_HA_HA",
        "10, 0, 30743, 120, I_HAVE_WISDOM_IN_ME_I_AM_THE_BOX_OF_WISDOM, DON_T_INTERRUPT_MY_REST_AGAIN"
    })
    void guest_shouldGreet_andLeaveWhenItsTimeIsOver(
            String wish, int draw, int guest, int seconds, NpcStringId greeting, NpcStringId farewell) {
        callGuests(wish, draw);
        final Attackable first = guests.getFirst();
        assertThat(first.getId()).isEqualTo(guest);
        verify(speech).shout(first, greeting);

        play.pass(Duration.ofSeconds(seconds - 1L));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        for (Attackable one : guests) {
            verify(spawns).despawn(one);
        }
        if (farewell != null) {
            verify(speech).shout(first, farewell);
        }
    }

    @Test
    void chest_shouldHaveTwoLastWords() {
        callGuests(WISDOM, 0);

        play.pass(Duration.ofSeconds(120));

        verify(speech).shout(guests.getFirst(), NpcStringId.YOU_RE_A_GREAT_DEVIL_NOW);
    }

    @Test
    void rupina_shouldGiveHerNecklace_onceAndOnlyToWhoCalledHer() {
        final Player other = player(12);
        play.startQuest(other, NAME, 5);
        callGuests(LOVE, 0);
        final Attackable rupina = guests.getFirst();

        play.talk(other, rupina);
        assertThat(bag.content()).isEqualTo(Map.of(ORB, 1L));
        verify(spawns, never()).despawn(any());
        play.talk(player, rupina);
        play.talk(player, rupina);

        assertThat(bag.content()).isEqualTo(Map.of(ORB, 1L, NECKLACE, 1L));
        verify(spawns).despawn(rupina);
        assertThat(play.pagesOf(other)).containsExactly("noquest.htm");
        assertThat(play.pagesOf(player)).endsWith("30742-01.html", "noquest.htm");
    }

    @ParameterizedTest(name = "a draw of {0} and of {2} out of {1}")
    @CsvSource({
        "0, 1, 0, 3683, 30743-02.html",
        "9, 1, 0, 3683, 30743-02.html",
        "10, 4, 0, 1979, 30743-03.html",
        "10, 4, 1, 1980, 30743-03.html",
        "10, 4, 2, 2952, 30743-03.html",
        "49, 4, 3, 2953, 30743-03.html",
        "50, 2, 0, 4408, 30743-04.html",
        "84, 2, 1, 4409, 30743-04.html",
        "85, 4, 0, 441, 30743-05.html",
        "85, 4, 1, 472, 30743-05.html",
        "85, 4, 2, 2435, 30743-05.html",
        "94, 4, 3, 2459, 30743-05.html",
        "95, 2, 0, 12766, 30743-06.html",
        "99, 2, 1, 12767, 30743-06.html"
    })
    void chest_shouldGiveByTheDraw(int draw, int kinds, int kind, int gift, String page) {
        callGuests(WISDOM, 0);
        when(random.nextInt(100)).thenReturn(draw);
        when(random.nextInt(kinds)).thenReturn(kind);

        play.talk(player, guests.getFirst());

        assertThat(bag.content()).isEqualTo(Map.of(ORB, 1L, gift, 1L));
        assertThat(play.pagesOf(player)).endsWith(page);
    }

    @Test
    void chest_shouldOpenOnce_andOnlyForWhoCalledIt() {
        final Player other = player(12);
        play.startQuest(other, NAME, 5);
        callGuests(WISDOM, 0);
        final Attackable chest = guests.getFirst();

        play.talk(other, chest);
        assertThat(bag.content()).isEqualTo(Map.of(ORB, 1L));
        play.talk(player, chest);
        play.talk(player, chest);

        assertThat(bag.content()).isEqualTo(Map.of(ORB, 1L, SCROLL, 1L));
        verify(spawns).despawn(chest);
        assertThat(play.pagesOf(other)).containsExactly("noquest.htm");
        assertThat(play.pagesOf(player)).endsWith("30743-02.html", "noquest.htm");
    }

    @ParameterizedTest(name = "draws of {0}, then {1}")
    @CsvSource({"33, 0, 0", "32, 0, 100000000", "32, 1, 900000", "0, 999, 900000"})
    void grima_shouldLeaveAdena_nowAndThen(int first, int second, long adena) {
        callGuests(WEALTH, 0);
        when(random.nextInt(1_000)).thenReturn(first, second);

        play.kill(player, guests.getFirst());

        assertThat(bag.count(player, ADENA)).isEqualTo(adena);
    }

    @Test
    void grimas_shouldRewardOneWishOnce_andTheNextWishAgain() {
        callGuests(WEALTH, 0);
        when(random.nextInt(1_000)).thenReturn(32);
        final List<Attackable> firstWish = List.copyOf(guests);
        bag.with(POTION, 1);
        play.click(player, matild, WEALTH);
        play.pass(CEREMONY);
        assertThat(guests).hasSize(6);

        firstWish.forEach(grima -> play.kill(player, grima));
        assertThat(bag.count(player, ADENA)).isEqualTo(900_000);
        guests.stream().skip(3).forEach(grima -> play.kill(player, grima));

        assertThat(bag.count(player, ADENA)).isEqualTo(1_800_000);
    }

    @Test
    void grima_shouldRewardItsCaller_whateverTheyWishedLater() {
        callGuests(WEALTH, 0);
        when(random.nextInt(1_000)).thenReturn(32);
        bag.with(POTION, 1);
        play.click(player, matild, WISDOM);
        play.pass(CEREMONY);

        play.kill(player, guests.getFirst());

        assertThat(bag.count(player, ADENA)).isEqualTo(900_000);
    }

    @Test
    void succubi_shouldLeaveOneScroll() {
        callGuests(LOVE, 1);

        play.kill(player, guests.get(0));
        assertThat(bag.chanceOf(SCROLL)).isEqualTo(0.028);
        assertThat(bag.count(player, SCROLL)).isEqualTo(1);
        bag.takeAll(player, SCROLL);
        play.kill(player, guests.get(1));

        assertThat(bag.count(player, SCROLL)).isZero();
    }

    @Test
    void succubus_shouldLeaveNoSecondScroll_butTheNextOneMay() {
        callGuests(LOVE, 1);
        bag.with(SCROLL, 1);

        play.kill(player, guests.get(0));
        assertThat(bag.count(player, SCROLL)).isEqualTo(1);
        bag.takeAll(player, SCROLL);
        play.kill(player, guests.get(1));

        assertThat(bag.count(player, SCROLL)).isEqualTo(1);
    }

    @Test
    void lords_shouldAvengeEachOther_upToTheDemonKing() {
        callGuests(POWER, 1);
        when(random.nextInt(2)).thenReturn(0);

        killTheLast();
        verify(speech).shout(guests.get(0), NpcStringId.BONAPARTERIUS_ABYSS_KING_WILL_PUNISH_YOU);
        verify(speech).shout(guests.get(1), NpcStringId.I_AM_A_GREAT_EMPIRE_BONAPARTERIUS);
        killTheLast();
        verify(speech).shout(guests.get(1), NpcStringId.REVENGE_IS_OVERLORD_RAMSEBALIUS_OF_THE_EVIL_WORLD);
        verify(speech).shout(guests.get(2), NpcStringId.LET_YOUR_HEAD_DOWN_BEFORE_THE_LORD);
        killTheLast();
        verify(speech).shout(guests.get(2), NpcStringId.OH_GREAT_DEMON_KING);
        verify(speech).shout(guests.get(3), NpcStringId.WHO_KILLED_MY_UNDERLING_DEVIL);
        assertThat(bag.content()).isEqualTo(Map.of(ORB, 1L));
        killTheLast();

        assertThat(guests)
                .extracting(Npc::getId)
                .containsExactly(ALEXANDROSANCHES, BONAPARTERIUS, RAMSEBALIUS, DEMON_KING);
        assertThat(bag.content()).isEqualTo(Map.of(ORB, 1L, ADENA, 1_406_956L));
    }

    @ParameterizedTest(name = "the lord {0} and a draw of {1}")
    @CsvSource({
        "0, 0, 1979",
        "0, 1, 1980",
        "0, 2, 2952",
        "0, 3, 2953",
        "1, 0, 1979",
        "1, 3, 2953",
        "2, 0, 1979",
        "2, 3, 2953"
    })
    void lord_shouldLeaveAPieceOfCloth_whenNobodyAvengesHim(int avenged, int draw, int cloth) {
        callGuests(POWER, 1);
        when(random.nextInt(2)).thenReturn(0);
        IntStream.range(0, avenged).forEach(_ -> killTheLast());
        when(random.nextInt(2)).thenReturn(1);
        when(random.nextInt(4)).thenReturn(draw);

        killTheLast();

        assertThat(guests).hasSize(avenged + 1);
        assertThat(bag.content()).isEqualTo(Map.of(ORB, 1L, cloth, 1L));
    }

    @ParameterizedTest(name = "{0} lords were avenged")
    @CsvSource({"1, 200", "2, 200", "3, 600"})
    void avenger_shouldLeaveWhenHisTimeIsOver(int avenged, int seconds) {
        callGuests(POWER, 1);
        when(random.nextInt(2)).thenReturn(0);
        for (int i = 0; i < avenged; i++) {
            final Attackable lord = guests.getLast();
            when(lord.isDead()).thenReturn(true);
            play.kill(player, lord);
        }
        final Attackable avenger = guests.getLast();

        play.pass(Duration.ofSeconds(seconds - 1L));
        verify(spawns, never()).despawn(any());
        play.pass(Duration.ofSeconds(1));

        verify(spawns).despawn(avenger);
        verify(speech, times(avenged < 3 ? 1 : 0)).shout(avenger, NpcStringId.OH_IT_S_NOT_AN_OPPONENT_OF_MINE_HA_HA_HA);
    }

    @Test
    void guest_shouldBeLeftAlone_whenItDiesInItsLastSeconds_andStillReward() {
        callGuests(WEALTH, 0);
        when(random.nextInt(1_000)).thenReturn(32);
        final Attackable grima = guests.getFirst();
        when(grima.isDead()).thenReturn(true);

        play.pass(Duration.ofSeconds(200));
        play.kill(player, grima);

        verify(spawns, never()).despawn(grima);
        assertThat(bag.count(player, ADENA)).isEqualTo(900_000);
    }

    @ParameterizedTest(name = "the wish {0}")
    @CsvSource({"7, 1", "8, 0", "9, 1"})
    void guest_shouldGiveNothing_toAStranger(String wish, int draw) {
        final Player stranger = player(12);
        play.startQuest(stranger, NAME, 5);
        callGuests(wish, draw);
        final int called = guests.size();

        play.kill(stranger, guests.getFirst());

        assertThat(bag.content()).isEqualTo(Map.of(ORB, 1L));
        assertThat(guests).hasSize(called);
    }

    /** The one who struck last is of the party, but not on the quest. */
    @Test
    void guest_shouldRewardItsCaller_whoeverOfThePartyKillsIt() {
        callGuests(WEALTH, 0);
        when(random.nextInt(1_000)).thenReturn(32);
        final Player friend = player(12);
        together(friend, friend, player);

        play.kill(friend, guests.getFirst());

        verify(bag).rewardAdena(player, 900_000);
        verify(bag, never()).rewardAdena(friend, 900_000);
    }

    @Test
    void torai_shouldBuyTheScrollOnce() {
        startedAt(5);
        bag.with(SCROLL, 1);

        play.talk(player, TORAI);
        play.talk(player, TORAI);

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 500_000L));
        assertThat(play.pagesOf(player)).containsExactly("30557-01.html", "noquest.htm");
    }

    @Test
    void torai_shouldBuyTheScroll_afterTheQuestWasGivenUp() {
        startedAt(5);
        bag.with(SCROLL, 1);
        giveUp();

        play.talk(player, TORAI);
        play.talk(player, TORAI);

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 500_000L));
        assertThat(play.pagesOf(player)).containsExactly("30557-01.html", "noquest.htm");
    }

    /** Who was on the old quest has the step and no more. */
    @ParameterizedTest(name = "at the step {0}")
    @CsvSource({
        "1, 30738-05.html, 3678, 3678",
        "2, 30738-05.html, 3678, 3678",
        "3, 30738-08.html, 3680, 3681",
        "4, 30738-08.html, 3680, 3681",
        "5, 30738-12.html, 3682, 3682"
    })
    void everyStep_shouldGoOn_withAnEmptyBag(int step, String page, int given, int alsoGiven) {
        startedAt(step);

        play.talk(player, matild);
        play.talk(player, matild);

        assertThat(play.pagesOf(player)).containsExactly(page, page);
        assertThat(step()).isEqualTo(step);
        assertThat(bag.content()).isEqualTo(given == alsoGiven ? Map.of(given, 1L) : Map.of(given, 1L, alsoGiven, 1L));
    }

    @Test
    void oldGuests_shouldGiveNothing_whenNobodyCalledThem() {
        startedAt(5);

        for (int guest : new int[] {GRIMA, SUCCUBUS, ALEXANDROSANCHES, BONAPARTERIUS, RAMSEBALIUS, DEMON_KING}) {
            play.kill(player, guest);
        }
        play.talk(player, RUPINA);
        play.talk(player, CHEST);

        assertThat(bag.content()).isEmpty();
        assertThat(guests).isEmpty();
        assertThat(play.pagesOf(player)).containsExactly("noquest.htm", "noquest.htm");
    }

    @Test
    void givingUp_shouldLeaveTheOfferOpen() {
        when(player.getLevel()).thenReturn(30);
        startedAt(5);
        giveUp();

        play.talk(player, matild);
        play.click(player, matild, "QUEST_ACCEPTED");

        assertHeldAt(1, Map.of(TEXT, 1L));
        assertThat(play.pagesOf(player)).containsExactly("30738-02.html", "30738-04.htm");
    }

    /** What a quest names as its items is taken when it ends. */
    @Test
    void end_shouldTakeEveryItemOfTheQuest() {
        final int[] taken = WorldLoopExtension.callInPass(
                () -> ScriptManager.getInstance().getScript(NAME).getRegisteredItemIds());

        assertThat(taken)
                .containsExactlyInAnyOrder(
                        3467, 3678, 3679, 3680, 3681, 3682, 3684, 3685, 3686, 3687, 3688, 3689, 3690, 3691);
    }

    @Test
    void playerOfTheOldQuest_shouldGoOnGathering() {
        startedAt(5);
        bag.with(ORB, 1).with(RECIPE_1, 1).with(RECIPE_2, 1);
        haveAllIngredientsBut(AMBER_SCALE);

        play.talk(player, matild);
        play.kill(player, AMBER_BASILISK);
        play.talk(player, matild);

        assertThat(bag.has(player, AMBER_SCALE)).isTrue();
        assertThat(play.pagesOf(player)).containsExactly("30738-08.html", "30738-09.html");
    }

    @Test
    void secondWish_shouldWait_forWhoLeftInTheMiddleOfTheFirst() {
        readyToWish();
        play.click(player, matild, WISDOM);
        WorldLoopExtension.runInPass(() -> Lives.end(player));
        WorldLoopExtension.runInPass(() -> Lives.begin(player));
        bag.with(POTION, 1);

        play.click(player, matild, LOVE);
        play.pass(CEREMONY);

        assertThat(play.pagesOf(player)).last().isEqualTo("30738-20.html");
        assertThat(bag.count(player, POTION)).isEqualTo(1);
        assertThat(guests).isEmpty();
    }

    @Test
    void guest_shouldRewardItsCaller_whoGathersForTheNextPotion() {
        callGuests(LOVE, 1);
        startedAt(4);

        guests.forEach(guest -> play.kill(player, guest));

        assertThat(bag.count(player, SCROLL)).isEqualTo(1);
    }

    private static String pageOf(String wish) {
        return "30738-" + (Integer.parseInt(wish) + 9) + ".html";
    }

    private void readyToWish() {
        startedAt(5);
        bag.with(ORB, 1).with(POTION, 1);
    }

    /** @param draw of the outcomes of the wish, two of love and three of wealth and of power */
    private void callGuests(String wish, int draw) {
        readyToWish();
        when(random.nextInt(LOVE.equals(wish) ? 2 : 3)).thenReturn(draw);
        play.click(player, matild, wish);
        play.pass(CEREMONY);
        assertThat(guests).isNotEmpty();
    }

    private void killTheLast() {
        play.kill(player, guests.getLast());
    }

    private void haveAllIngredientsBut(int missing) {
        Arrays.stream(INGREDIENTS)
                .filter(ingredient -> ingredient != missing)
                .forEach(ingredient -> bag.with(ingredient, 1));
    }

    private void together(Player killer, Player... members) {
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(members)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
    }

    private Player player(int handle) {
        final Player made = play.player();
        when(made.getObjectId()).thenReturn(handle);
        WorldLoopExtension.runInPass(() -> Lives.begin(made));
        return made;
    }

    private void giveUp() {
        WorldLoopExtension.runInPass(() -> player.getQuestState(NAME).exitQuest(true));
    }

    private void clickTwice(String link) {
        play.click(player, matild, link);
        play.click(player, matild, link);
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
