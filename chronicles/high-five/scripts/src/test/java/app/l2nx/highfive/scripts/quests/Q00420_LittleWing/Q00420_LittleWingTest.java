/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.quests.Q00420_LittleWing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.NpcStringId;
import app.l2nx.highfive.chat.Speech;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.HashMap;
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
class Q00420_LittleWingTest {
    private static final String NAME = "Q00420_LittleWing";
    private static final int MARIA = 30608;
    private static final int CRONOS = 30610;
    private static final int BYRON = 30711;
    private static final int MIMYU = 30747;
    private static final int EXARION = 30748;
    private static final int ZWOV = 30749;
    private static final int SUZET = 30751;
    private static final int COOPER = 30829;

    private static final int COAL = 1870;
    private static final int CHARCOAL = 1871;
    private static final int SILVER_NUGGET = 1873;
    private static final int STONE_OF_PURITY = 1875;
    private static final int GEMSTONE_D = 2130;
    private static final int GEMSTONE_C = 2131;
    private static final int DUST = 3499;
    private static final int STONE = 3816;
    private static final int DELUXE_STONE = 3817;
    private static final int LIST = 3818;
    private static final int DELUXE_LIST = 3819;
    private static final int TOAD_SKIN = 3820;
    private static final int JUICE = 3821;
    private static final int EXARION_SCALE = 3822;
    private static final int EXARION_EGG = 3823;

    private static final int FLUTE_OF_WIND = 3500;
    private static final int HATCHLING_ARMOR = 3912;
    private static final int HATCHLING_FOOD = 4038;

    private static final int TOAD_LORD = 20231;
    private static final int LETO_WARRIOR = 20580;
    private static final int UNICORN = 20593;

    private static final String ORDINARY = "30610-05.html";
    private static final String DELUXE = "30610-06.html";
    private static final String NOTHING_HERE = "noquest.htm";

    private final Bag bag = spy(new Bag());
    private final Speech speech = mock(Speech.class);
    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Quests quests = new Quests();
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        play = new ScriptPlay(new Q00420_LittleWing(quests, bag, speech));
        player = play.player();
        when(player.getLevel()).thenReturn(35);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"34, 30829-03.html, 30829-03.html", "35, 30829-01.htm, 30829-02.htm"})
    void cooper_shouldSendToCronos_fromLevel35(int level, String offer, String answer) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, COOPER);
        play.click(player, COOPER, "30829-02.htm");

        assertThat(play.pagesOf(player)).containsExactly(offer, answer);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"30610-05.html, 3818", "30610-06.html, 3819"})
    void cronos_shouldGiveTheListOfTheChosenStone_andGiveALostOneAgain(String choice, int list) {
        play.click(player, COOPER, "30829-02.htm");
        play.talk(player, COOPER);
        play.talk(player, CRONOS);
        play.click(player, CRONOS, "30610-02.html");
        play.click(player, CRONOS, "30610-03.html");
        play.click(player, CRONOS, "30610-04.html");
        clickTwice(CRONOS, choice);
        assertThat(bag.content()).isEqualTo(Map.of(list, 1L));
        assertThat(step()).isEqualTo(2);

        bag.takeAll(player, list);
        talkTwice(CRONOS);

        assertThat(bag.content()).isEqualTo(Map.of(list, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30829-02.htm",
                        "30829-04.html",
                        "30610-01.html",
                        "30610-02.html",
                        "30610-03.html",
                        "30610-04.html",
                        choice,
                        "30610-07.html",
                        "30610-07.html");
    }

    @ParameterizedTest(name = "{0}: {1} skins")
    @CsvSource({"30610-05.html, 10", "30610-06.html, 20"})
    void toadLord_shouldGiveAsManySkinsAsTheStoneNeeds(String choice, int skins) {
        choose(choice);

        killOften(TOAD_LORD, skins + 1);
        assertThat(bag.count(player, TOAD_SKIN)).isEqualTo(skins);
        assertThat(bag.chanceOf(TOAD_SKIN)).isEqualTo(0.3);
        bag.take(player, TOAD_SKIN, 1);
        killOften(TOAD_LORD, 2);

        assertThat(bag.count(player, TOAD_SKIN)).isEqualTo(skins);
    }

    @ParameterizedTest(name = "one of the item {0} is missing")
    @ValueSource(ints = {COAL, CHARCOAL, GEMSTONE_D, SILVER_NUGGET, TOAD_SKIN})
    void maria_shouldMakeAnOrdinaryStone_onlyOfAllOfIt(int missing) {
        choose(ORDINARY);
        bag.with(COAL, 10)
                .with(CHARCOAL, 10)
                .with(GEMSTONE_D, 1)
                .with(SILVER_NUGGET, 3)
                .with(TOAD_SKIN, 10);

        haveItMade(missing, "30608-02.html", "30608-03.html");

        assertThat(bag.content()).isEqualTo(Map.of(STONE, 1L));
    }

    @ParameterizedTest(name = "one of the item {0} is missing")
    @ValueSource(ints = {COAL, CHARCOAL, GEMSTONE_C, STONE_OF_PURITY, SILVER_NUGGET, TOAD_SKIN})
    void maria_shouldMakeADeluxeStone_onlyOfAllOfIt(int missing) {
        choose(DELUXE);
        bag.with(COAL, 10)
                .with(CHARCOAL, 10)
                .with(GEMSTONE_C, 1)
                .with(STONE_OF_PURITY, 1)
                .with(SILVER_NUGGET, 5)
                .with(TOAD_SKIN, 20);

        haveItMade(missing, "30608-04.html", "30608-05.html");

        assertThat(bag.content()).isEqualTo(Map.of(DELUXE_STONE, 1L));
    }

    private void haveItMade(int missing, String ready, String made) {
        bag.take(player, missing, 1);
        final Map<Integer, Long> before = bag.content();
        play.talk(player, MARIA);
        play.click(player, MARIA, made);
        assertThat(bag.content()).isEqualTo(before);
        assertThat(step()).isEqualTo(2);

        bag.with(missing, 1);
        play.talk(player, MARIA);
        clickTwice(MARIA, made);
        play.talk(player, MARIA);

        assertThat(step()).isEqualTo(3);
        assertThat(play.pagesOf(player)).endsWith("30608-01.html", "30608-01.html", ready, made, "30608-06.html");
    }

    @ParameterizedTest(name = "chosen {0}, clicked {1}")
    @CsvSource({"30610-05.html, 30608-05.html", "30610-06.html, 30608-03.html"})
    void maria_shouldNotMakeTheOtherStone(String choice, String link) {
        choose(choice);
        bag.with(COAL, 10)
                .with(CHARCOAL, 10)
                .with(GEMSTONE_C, 1)
                .with(GEMSTONE_D, 1)
                .with(STONE_OF_PURITY, 1)
                .with(SILVER_NUGGET, 5)
                .with(TOAD_SKIN, 20);
        final Map<Integer, Long> before = bag.content();

        play.click(player, MARIA, link);

        assertThat(play.pagesOf(player)).last().isEqualTo(NOTHING_HERE);
        assertThat(bag.content()).isEqualTo(before);
        assertThat(step()).isEqualTo(2);
    }

    @ParameterizedTest(name = "the stone {0}")
    @CsvSource({"3816, 30711-03.html, 30711-07.html", "3817, 30711-04.html, 30711-08.html"})
    void byron_shouldSendToTheValley_withTheStone(int stone, String sent, String again) {
        startedAt(3);
        play.click(player, BYRON, "30711-02.html");
        play.click(player, BYRON, "30711-03.html");
        assertThat(step()).isEqualTo(3);
        bag.with(stone, 1);

        play.talk(player, CRONOS);
        play.talk(player, BYRON);
        play.click(player, BYRON, "30711-02.html");
        clickTwice(BYRON, "30711-03.html");
        play.talk(player, BYRON);
        play.talk(player, CRONOS);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        NOTHING_HERE,
                        NOTHING_HERE,
                        "30610-08.html",
                        "30711-01.html",
                        "30711-02.html",
                        sent,
                        again,
                        "30610-09.html");
        assertThat(step()).isEqualTo(4);
    }

    @ParameterizedTest(name = "the creature {0}")
    @ValueSource(
            ints = {
                20589, 20590, 20591, 20592, 20593, 20594, 20595, 20596, 20597, 20598, 20599, 27185, 27186, 27187, 27188,
                27189
            })
    void bloodOfTheValley_shouldBreakTheDeluxeStone_threeTimesInTen(int creature) {
        startedAt(4);
        bag.with(DELUXE_STONE, 1);
        final Attackable npc = play.npc(creature);

        whenDrawn(100, 30);
        play.attack(player, npc, false);
        assertThat(bag.content()).isEqualTo(Map.of(DELUXE_STONE, 1L));
        verifyNoInteractions(speech);
        whenDrawn(100, 29);
        play.attack(player, npc, true);
        play.attack(player, npc, false);

        assertThat(bag.content()).isEmpty();
        verify(speech, times(1)).say(npc, NpcStringId.THE_STONE_THE_ELVEN_STONE_BROKE);
    }

    @Test
    void ordinaryStone_shouldNotBreak() {
        startedAt(4);
        bag.with(STONE, 1);

        play.attack(player, play.npc(UNICORN), false);

        assertThat(bag.content()).isEqualTo(Map.of(STONE, 1L));
    }

    @Test
    void blowOfAStranger_shouldBreakNothing() {
        bag.with(DELUXE_STONE, 1);

        play.attack(player, play.npc(UNICORN), false);

        assertThat(bag.content()).isEqualTo(Map.of(DELUXE_STONE, 1L));
        verifyNoInteractions(speech);
    }

    @ParameterizedTest(name = "broken at step {0}, then {1}")
    @CsvSource({
        "3, 30610-12.html, 3818, 3816, 30711-05.html, 30711-07.html",
        "4, 30610-12.html, 3818, 3816, 30711-05.html, 30711-07.html",
        "3, 30610-13.html, 3819, 3817, 30711-06.html, 30711-08.html",
        "4, 30610-13.html, 3819, 3817, 30711-06.html, 30711-08.html"
    })
    void cronos_shouldLetWhoHasNoStoneMakeAnother(
            int step, String choice, int list, int stone, String welcome, String again) {
        choose(DELUXE);
        bag.takeAll(player, DELUXE_LIST);
        startedAt(step);
        set("stone", 2);

        play.talk(player, BYRON);
        play.talk(player, CRONOS);
        clickTwice(CRONOS, choice);
        assertThat(step()).isEqualTo(2);
        assertThat(bag.content()).isEqualTo(Map.of(list, 1L));
        play.talk(player, BYRON);
        startedAt(3, "stoneBefore", 2);
        bag.with(stone, 1);
        clickTwice(CRONOS, choice);
        play.talk(player, CRONOS);
        assertThat(step()).isEqualTo(3);
        play.talk(player, BYRON);
        assertThat(step()).isEqualTo(4);
        play.talk(player, BYRON);

        assertThat(play.pagesOf(player))
                .endsWith(
                        "30711-09.html",
                        "30610-10.html",
                        choice,
                        "30711-10.html",
                        NOTHING_HERE,
                        NOTHING_HERE,
                        "30610-14.html",
                        welcome,
                        again);
    }

    @Test
    void remadeStone_shouldLeadToTheValleyAgain() {
        choose(DELUXE);
        bag.takeAll(player, DELUXE_LIST);
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).advanceQuietlyTo(4));
        play.click(player, CRONOS, "30610-12.html");
        bag.with(COAL, 10)
                .with(CHARCOAL, 10)
                .with(GEMSTONE_D, 1)
                .with(SILVER_NUGGET, 3)
                .with(TOAD_SKIN, 10);

        play.click(player, MARIA, "30608-03.html");
        play.talk(player, CRONOS);
        play.talk(player, BYRON);
        play.talk(player, MIMYU);
        play.click(player, MIMYU, "30747-02.html");

        assertThat(play.pagesOf(player))
                .endsWith("30608-03.html", "30610-14.html", "30711-05.html", "30747-01.html", "30747-02.html");
        assertThat(bag.content()).isEmpty();
        assertThat(step()).isEqualTo(5);
    }

    @Test
    void mimyu_shouldTakeTheOrdinaryStone_andGiveTheJuiceOnce() {
        startedAt(4, "stone", 1);
        play.talk(player, MIMYU);
        clickTwice(MIMYU, "30747-02.html");
        assertThat(step()).isEqualTo(4);
        bag.with(STONE, 1);

        play.talk(player, MIMYU);
        play.click(player, MIMYU, "30747-04.html");
        clickTwice(MIMYU, "30747-02.html");
        assertThat(bag.content()).isEmpty();
        play.talk(player, MIMYU);
        play.click(player, MIMYU, "30747-05.html");
        clickTwice(MIMYU, "30747-07.html");
        play.talk(player, MIMYU);
        play.talk(player, CRONOS);

        assertThat(bag.content()).isEqualTo(Map.of(JUICE, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        NOTHING_HERE,
                        NOTHING_HERE,
                        NOTHING_HERE,
                        "30747-01.html",
                        NOTHING_HERE,
                        "30747-02.html",
                        "30747-05.html",
                        "30747-05.html",
                        "30747-07.html",
                        NOTHING_HERE,
                        "30747-09.html",
                        "30610-11.html");
    }

    @Test
    void mimyu_shouldGiveHerDustOnce_forTheDeluxeStone() {
        startedAt(4, "stone", 2);
        bag.with(DELUXE_STONE, 1);

        play.talk(player, MIMYU);
        play.click(player, MIMYU, "30747-02.html");
        assertThat(bag.content()).isEqualTo(Map.of(DELUXE_STONE, 1L));
        clickTwice(MIMYU, "30747-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(DUST, 1L));
        play.talk(player, MIMYU);
        play.click(player, MIMYU, "30747-06.html");
        clickTwice(MIMYU, "30747-08.html");
        bag.takeAll(player, JUICE);
        play.talk(player, MIMYU);
        play.click(player, MIMYU, "30747-08.html");
        // The stone is hers: nobody makes another one for more dust.
        clickTwice(CRONOS, "30610-13.html");

        assertThat(bag.content()).isEqualTo(Map.of(DUST, 1L, JUICE, 1L));
        assertThat(step()).isEqualTo(5);
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30747-03.html",
                        NOTHING_HERE,
                        "30747-04.html",
                        "30747-06.html",
                        "30747-06.html",
                        "30747-08.html",
                        NOTHING_HERE,
                        "30747-06.html",
                        "30747-08.html");
    }

    @ParameterizedTest(name = "the drake {0}, its eggs with {3}")
    @CsvSource({
        "30748, 3822, 3823, 20580, 02, 03, 04, 05",
        "30749, 3824, 3825, 20233, 02, 03, 04, 05",
        "30750, 3826, 3827, 20551, 02, 03, 05, 06",
        "30751, 3828, 3829, 20270, 03, 04, 05, 06",
        "30752, 3830, 3831, 20202, 02, 03, 04, 05"
    })
    void drake_shouldGiveOneEgg_forTwenty(
            int drake, int scale, int egg, int thief, String sends, String waits, String thanks, String parts) {
        startedAt(5);
        play.talk(player, drake);
        play.click(player, drake, page(drake, sends));
        assertThat(step()).isEqualTo(5);
        bag.with(JUICE, 1);
        play.talk(player, drake);
        clickTwice(drake, page(drake, sends));
        assertThat(bag.content()).isEqualTo(Map.of(scale, 1L));
        assertThat(step()).isEqualTo(6);
        bag.takeAll(player, scale);
        talkTwice(drake);
        assertThat(bag.content()).isEqualTo(Map.of(scale, 1L));

        List.of(20202, 20233, 20270, 20551, 20580).stream()
                .filter(monster -> monster != thief)
                .forEach(monster -> play.kill(player, monster));
        assertThat(bag.content()).isEqualTo(Map.of(scale, 1L));
        killOften(thief, 21);
        assertThat(bag.content()).isEqualTo(Map.of(scale, 1L, egg, 20L));
        assertThat(bag.chanceOf(egg)).isEqualTo(0.5);
        play.talk(player, MIMYU);
        bag.take(player, egg, 1);
        play.talk(player, MIMYU);
        play.talk(player, drake);
        play.click(player, drake, page(drake, "05"));
        assertThat(step()).isEqualTo(6);
        play.kill(player, thief);

        play.talk(player, drake);
        if (drake == 30750) {
            assertThat(bag.count(player, egg)).isEqualTo(20);
            assertThat(play.pagesOf(player)).last().isEqualTo("30750-04.html");
            clickTwice(drake, "30750-05.html");
        }
        assertThat(play.pagesOf(player)).last().isEqualTo(page(drake, thanks));
        play.talk(player, drake);
        assertThat(bag.content()).isEqualTo(Map.of(egg, 1L));
        assertThat(step()).isEqualTo(7);
        bag.takeAll(player, egg);
        play.talk(player, MIMYU);
        talkTwice(drake);
        play.talk(player, MIMYU);

        assertThat(bag.content()).isEqualTo(Map.of(egg, 1L));
        assertThat(play.pagesOf(player))
                .startsWith(NOTHING_HERE, NOTHING_HERE, page(drake, "01"), page(drake, sends), page(drake, waits))
                .containsSubsequence("30747-10.html", "30747-09.html", page(drake, waits))
                .endsWith(page(drake, parts), "30747-09.html", page(drake, parts), page(drake, parts), "30747-11.html");
    }

    private static String page(int npc, String number) {
        return npc + "-" + number + ".html";
    }

    @Test
    void suzet_shouldAskForAPromise() {
        startedAt(5);

        play.click(player, SUZET, "30751-02.html");

        assertThat(play.pagesOf(player)).containsExactly("30751-02.html");
    }

    @Test
    void otherDrake_shouldGiveNothing_toWhoHelpsExarion() {
        startedAt(6, "thief", LETO_WARRIOR);

        play.talk(player, ZWOV);
        assertThat(bag.content()).isEmpty();
        startedAt(7, "thief", LETO_WARRIOR);
        play.talk(player, ZWOV);

        assertThat(bag.content()).isEmpty();
    }

    @ParameterizedTest(name = "the egg {0} and a draw of {1}")
    @CsvSource({
        "3823, 0, 3500",
        "3823, 49, 3500",
        "3823, 50, 3501",
        "3823, 84, 3501",
        "3823, 85, 3502",
        "3823, 99, 3502",
        "3829, 54, 3500",
        "3829, 55, 3501",
        "3829, 89, 3501",
        "3829, 90, 3502",
        "3827, 59, 3500",
        "3827, 60, 3501",
        "3827, 94, 3501",
        "3827, 95, 3502",
        "3831, 64, 3500",
        "3831, 65, 3501",
        "3831, 99, 3501",
        "3825, 69, 3500",
        "3825, 70, 3501",
        "3825, 99, 3501"
    })
    void mimyu_shouldHatchTheEgg_forOneFlute(int egg, int draw, int flute) {
        startedAt(7, "stone", 1);
        bag.with(egg, 1);
        whenDrawn(100, draw);

        clickTwice(MIMYU, "30747-12.html");
        play.talk(player, MIMYU);
        play.talk(player, COOPER);

        assertThat(rewards()).isEqualTo(Map.of(flute, 1L));
        assertThat(play.pagesOf(player)).containsExactly("30747-16.html", NOTHING_HERE, "30829-01.htm");
    }

    @ParameterizedTest(name = "the egg {0} and a draw of {1}")
    @CsvSource({
        "3823, 44, 3500", "3823, 45, 3501", "3823, 74, 3501", "3823, 75, 3502",
        "3829, 49, 3500", "3829, 50, 3501", "3829, 79, 3501", "3829, 80, 3502",
        "3827, 54, 3500", "3827, 55, 3501", "3827, 84, 3501", "3827, 85, 3502",
        "3831, 59, 3500", "3831, 60, 3501", "3831, 89, 3501", "3831, 90, 3502",
        "3825, 64, 3500", "3825, 65, 3501", "3825, 94, 3501", "3825, 95, 3502"
    })
    void whoKeepsTheDust_shouldGetOneFlute(int egg, int draw, int flute) {
        startedAt(7, "stone", 2);
        bag.with(egg, 1).with(DUST, 1);
        whenDrawn(100, draw);

        clickTwice(MIMYU, "30747-12.html");
        assertThat(step()).isEqualTo(8);
        play.talk(player, MIMYU);
        clickTwice(MIMYU, "30747-13.html");
        play.click(player, MIMYU, "30747-15.html");
        play.talk(player, COOPER);

        assertThat(rewards()).isEqualTo(Map.of(flute, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly("30747-12.html", "30747-12.html", "30747-12.html", "30747-13.html", "30829-01.htm");
    }

    @ParameterizedTest(name = "draws of {0} and {1}")
    @CsvSource({
        "0, 44, 3912, 1, 3500, 30747-14.html",
        "4, 45, 3912, 1, 3501, 30747-14.html",
        "5, 75, 4038, 20, 3502, 30747-15.html",
        "99, 0, 4038, 20, 3500, 30747-15.html"
    })
    void whoGivesTheDust_shouldGetArmorOrFoodBesideTheFlute(
            int thanks, int hatching, int gift, long count, int flute, String page) {
        startedAt(8, "stone", 2);
        bag.with(EXARION_EGG, 1).with(DUST, 1);
        when(random.nextInt(100)).thenReturn(thanks, hatching);

        clickTwice(MIMYU, "30747-15.html");
        play.talk(player, COOPER);

        assertThat(bag.count(player, gift)).isEqualTo(count);
        assertThat(bag.count(player, flute)).isOne();
        assertThat(bag.count(player, DUST)).isZero();
        assertThat(bag.has(player, gift == HATCHLING_ARMOR ? HATCHLING_FOOD : HATCHLING_ARMOR))
                .isFalse();
        assertThat(play.pagesOf(player)).containsExactly(page, "30829-01.htm");
    }

    /** The dust can be sold and bought: it counts only for whoever has given Mimyu a deluxe stone. */
    @Test
    void boughtDust_shouldNotChangeTheDraw() {
        startedAt(7, "stone", 1);
        bag.with(EXARION_EGG, 1).with(DUST, 1);
        whenDrawn(100, 45);

        play.click(player, MIMYU, "30747-12.html");

        assertThat(play.pagesOf(player)).containsExactly("30747-16.html");
        assertThat(bag.count(player, FLUTE_OF_WIND)).isOne();
    }

    @ParameterizedTest(name = "at step {0}")
    @ValueSource(ints = {7, 8})
    void whoHasSoldTheDust_shouldStillGetTheFlute(int step) {
        startedAt(step, "stone", 2);
        bag.with(EXARION_EGG, 1);
        whenDrawn(100, 49);

        play.click(player, MIMYU, "30747-15.html");
        assertThat(bag.has(player, FLUTE_OF_WIND)).isFalse();
        play.click(player, MIMYU, step == 7 ? "30747-12.html" : "30747-13.html");

        assertThat(bag.count(player, FLUTE_OF_WIND)).isOne();
    }

    @ParameterizedTest(name = "at step {0}")
    @CsvSource({"7, 30747-12.html, 30747-11.html", "8, 30747-13.html, 30747-12.html"})
    void lostEgg_shouldBeAskedForAgain_andEndNothing(int step, String link, String ready) {
        startedAt(step, "thief", LETO_WARRIOR);

        play.talk(player, MIMYU);
        play.click(player, MIMYU, link);
        play.click(player, MIMYU, "30747-12.html");
        assertThat(step()).isEqualTo(step);
        assertThat(bag.content()).isEmpty();
        talkTwice(EXARION);
        assertThat(bag.content()).isEqualTo(Map.of(EXARION_EGG, 1L));
        play.talk(player, MIMYU);
        play.click(player, MIMYU, link);

        assertThat(play.pagesOf(player))
                .startsWith("30747-09.html", NOTHING_HERE)
                .contains(ready);
        assertThat(bag.count(player, FLUTE_OF_WIND)).isOne();
    }

    @ParameterizedTest(name = "step {0}, NPC {1}")
    @CsvSource({
        "1, 30610, 30610-01.html, 0",
        "2, 30610, 30610-07.html, 3818",
        "2, 30608, 30608-01.html, 0",
        "3, 30610, 30610-10.html, 0",
        "3, 30711, 30711-09.html, 0",
        "4, 30610, 30610-10.html, 0",
        "4, 30711, 30711-09.html, 0",
        "5, 30747, 30747-05.html, 0",
        "6, 30748, 30748-03.html, 3822",
        "7, 30752, 30752-05.html, 3831",
        "8, 30749, 30749-05.html, 3825"
    })
    void whoHasOnlyTheStep_shouldBeLedOn(int step, int npc, String page, int given) {
        startedAt(step);

        talkTwice(npc);

        assertThat(play.pagesOf(player)).containsExactly(page, page);
        assertThat(bag.content()).isEqualTo(given == 0 ? Map.of() : Map.of(given, 1L));
    }

    @Test
    void whoHasOnlyTheStepAndAScale_shouldFindTheEggsOfItsDrake() {
        startedAt(6);
        bag.with(EXARION_SCALE, 1);

        killOften(LETO_WARRIOR, 20);
        play.talk(player, EXARION);

        assertThat(bag.content()).isEqualTo(Map.of(EXARION_EGG, 1L));
        assertThat(step()).isEqualTo(7);
    }

    @Test
    void whoHasOnlyTheStep_shouldFindTheEggsOfTheDrakeTheyAsk() {
        startedAt(6);
        play.kill(player, LETO_WARRIOR);
        assertThat(bag.content()).isEmpty();

        play.talk(player, EXARION);
        killOften(LETO_WARRIOR, 20);
        play.talk(player, EXARION);

        assertThat(bag.content()).isEqualTo(Map.of(EXARION_EGG, 1L));
        assertThat(step()).isEqualTo(7);
    }

    @ParameterizedTest(name = "at step {0} the monster {1}")
    @CsvSource({"2, 20231, 3820, 10", "6, 20580, 3823, 20"})
    void trophy_shouldGoToTheMemberWhoStillNeedsIt_whoeverKills(int step, int monster, int trophy, long enough) {
        startedAt(step, "thief", LETO_WARRIOR);
        final Player stranger = play.player();
        when(stranger.getObjectId()).thenReturn(12);
        final Player sated = play.player();
        when(sated.getObjectId()).thenReturn(13);
        play.startQuest(sated, NAME, step);
        WorldLoopExtension.runInPass(() -> quests.byName(sated, NAME).set(QuestCounter.named("thief"), LETO_WARRIOR));
        doReturn(enough).when(bag).count(sated, trophy);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(stranger, sated, player)))
                .when(party)
                .collectMembers(any());
        when(stranger.getParty()).thenReturn(party);
        when(sated.getParty()).thenReturn(party);

        play.kill(stranger, monster);
        play.kill(sated, monster);

        verify(bag, times(2))
                .collect(eq(player), any(), eq(trophy), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
        verify(bag, never())
                .collect(eq(sated), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
        verify(bag, never())
                .collect(eq(stranger), any(), anyInt(), anyLong(), anyLong(), anyLong(), anyDouble(), anyBoolean());
    }

    @Test
    void whoGaveUp_shouldBeginAnew_withTheOtherStone() {
        choose(DELUXE);
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).drop());
        bag.takeAll(player, DELUXE_LIST);

        play.talk(player, COOPER);
        choose(ORDINARY);

        assertThat(play.pagesOf(player)).endsWith("30829-01.htm", "30829-02.htm", ORDINARY);
        assertThat(bag.content()).isEqualTo(Map.of(LIST, 1L));
    }

    /** The bag of a test keeps the quest items the end takes away. */
    private Map<Integer, Long> rewards() {
        final Map<Integer, Long> content = new HashMap<>(bag.content());
        content.keySet().removeIf(item -> (item == DUST) || ((item >= STONE) && (item <= 3831)));
        return content;
    }

    private void choose(String stone) {
        play.click(player, COOPER, "30829-02.htm");
        play.click(player, CRONOS, stone);
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private void startedAt(int step, String counter, int value) {
        startedAt(step);
        set(counter, value);
    }

    private void set(String counter, int value) {
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).set(QuestCounter.named(counter), value));
    }

    private int step() {
        return play.stepOf(player, NAME);
    }

    private void whenDrawn(int bound, int draw) {
        when(random.nextInt(bound)).thenReturn(draw);
    }

    private void killOften(int monster, int times) {
        for (int kill = 0; kill < times; kill++) {
            play.kill(player, monster);
        }
    }

    private void talkTwice(int npc) {
        play.talk(player, npc);
        play.talk(player, npc);
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }
}
