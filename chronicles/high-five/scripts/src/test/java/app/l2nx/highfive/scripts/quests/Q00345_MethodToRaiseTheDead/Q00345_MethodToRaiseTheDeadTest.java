/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00345_MethodToRaiseTheDead;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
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
class Q00345_MethodToRaiseTheDeadTest {
    private static final String NAME = "Q00345_MethodToRaiseTheDead";
    private static final int ROMAN = 30897;
    private static final int XENOVIA = 30912;
    private static final int DOROTHY = 30970;
    private static final int ORPHEUS = 30971;
    private static final int JAR = 30973;
    private static final int CROKIAN = 20789;
    private static final int WARRIOR = 20791;
    private static final int[] BONES = {4274, 4275, 4276, 4277, 4278};
    private static final int ARM_BONE = 4274;
    private static final int PIECES = 4280;
    private static final int POWDER = 4281;
    private static final int BILL = 4407;
    private static final int DIAMOND = 3456;
    private static final int ADENA = 57;
    private static final String NOTHING_HERE = "noquest.htm";

    private final Bag bag = new Bag();
    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Quests quests = new Quests();
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        play = new ScriptPlay(new Q00345_MethodToRaiseTheDead(quests, bag));
        player = play.player();
        when(player.getLevel()).thenReturn(35);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"34, 30970-04.htm", "35, 30970-01.htm"})
    void dorothy_shouldAsk_fromLevel35(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, DOROTHY);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "a roll of {0}")
    @CsvSource({
        "0, 4274, 4280",
        "5, 4274, 4280",
        "6, 4275, 4280",
        "11, 4275, 4280",
        "12, 4276, 4280",
        "17, 4276, 4280",
        "18, 4277, 4280",
        "23, 4277, 4280",
        "24, 4278, 4280",
        "29, 4278, 4280",
        "30, 4280, 4280",
        "60, 4280, 4280"
    })
    void crokian_shouldLeaveABone_andUselessPiecesInsteadOfASecondOne(int roll, int first, int second) {
        startedAt(1);
        whenDrawn(roll);

        play.kill(player, CROKIAN);
        assertThat(bag.content()).isEqualTo(Map.of(first, 1L));
        play.kill(player, WARRIOR);

        assertThat(bag.content()).isEqualTo(first == second ? Map.of(first, 2L) : Map.of(first, 1L, second, 1L));
        assertThat(bag.chanceOf(PIECES)).isEqualTo(1);
    }

    @ParameterizedTest(name = "a roll of {0}")
    @ValueSource(ints = {61, 99})
    void crokian_shouldLeaveNothing_fromARollOf61(int roll) {
        startedAt(1);
        whenDrawn(roll);

        play.kill(player, CROKIAN);

        assertThat(bag.content()).isEmpty();
    }

    @Test
    void crokian_shouldLeaveNothing_toAStranger_norToWhoHasAllBones() {
        play.kill(player, CROKIAN);
        startedAt(2);
        holdAllBones();

        play.kill(player, CROKIAN);
        goOnAt(3);
        play.kill(player, CROKIAN);

        assertThat(bag.content()).isEqualTo(bones());
    }

    @ParameterizedTest(name = "the step {0}")
    @ValueSource(ints = {2, 3})
    void lostBone_shouldBeFoundAgain_atTheNextSteps(int step) {
        startedAt(step);
        holdAllBones();
        bag.takeAll(player, ARM_BONE);

        play.talk(player, DOROTHY);
        play.kill(player, CROKIAN);
        play.talk(player, DOROTHY);

        assertThat(bag.content()).isEqualTo(bones());
        assertThat(play.pagesOf(player))
                .containsExactly("30970-05.html", step == 2 ? "30970-08.html" : "30970-09.html");
        assertThat(step()).isEqualTo(step);
    }

    @Test
    void bone_shouldGoToThePartyMember_whoSearchesForThem() {
        final Player killer = play.player();
        when(killer.getObjectId()).thenReturn(12);
        final Party party = mock(Party.class);
        doAnswer(call -> call.<List<Player>>getArgument(0).addAll(List.of(killer, player)))
                .when(party)
                .collectMembers(any());
        when(killer.getParty()).thenReturn(party);
        startedAt(1);

        play.kill(killer, CROKIAN);
        play.startQuest(killer, NAME, 6);
        play.kill(killer, CROKIAN);

        assertThat(bag.content()).isEqualTo(Map.of(ARM_BONE, 1L, PIECES, 1L));
    }

    @Test
    void dorothy_shouldTellHerStory_thenWaitForAllBones() {
        play.click(player, DOROTHY, "30970-02.htm");
        play.talk(player, DOROTHY);
        play.click(player, DOROTHY, "30970-03.html");
        play.talk(player, DOROTHY);
        holdAllBones();
        play.talk(player, DOROTHY);
        clickTwice(DOROTHY, "30970-07.html");
        play.talk(player, DOROTHY);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30970-02.htm",
                        "30970-03.html",
                        "30970-03.html",
                        "30970-05.html",
                        "30970-06.html",
                        "30970-07.html",
                        "30970-08.html");
        assertThat(step()).isEqualTo(2);
    }

    @ParameterizedTest(name = "without {0}")
    @ValueSource(ints = {4274, 4275, 4276, 4277, 4278})
    void dorothy_shouldNotGoOn_withoutEachOfTheBones(int missing) {
        startedAt(1);
        play.talk(player, DOROTHY);
        holdAllBones();
        bag.takeAll(player, missing);

        play.talk(player, DOROTHY);
        play.click(player, DOROTHY, "30970-07.html");

        assertThat(play.pagesOf(player)).containsExactly("30970-03.html", "30970-05.html", NOTHING_HERE);
        assertThat(step()).isEqualTo(1);
    }

    @Test
    void xenovia_shouldSellThePowderOnce_for1000() {
        startedAt(2);
        bag.with(ADENA, 999);

        play.talk(player, XENOVIA);
        play.click(player, XENOVIA, "30912-02.html");
        play.click(player, XENOVIA, "30912-05.html");
        play.click(player, XENOVIA, "30912-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 999L));
        assertThat(step()).isEqualTo(2);
        bag.with(ADENA, 1_002);
        clickTwice(XENOVIA, "30912-03.html");

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 1_001L, POWDER, 1L));
        assertThat(step()).isEqualTo(3);
        assertThat(play.pagesOf(player))
                .containsExactly("30912-01.html", "30912-02.html", "30912-05.html", "30912-04.html", "30912-03.html");
    }

    @Test
    void lostPowder_shouldBeGivenAgain_untilTheJarHasIt() {
        startedAt(3);
        holdAllBones();

        play.talk(player, XENOVIA);
        play.talk(player, XENOVIA);
        assertThat(bag.count(player, POWDER)).isEqualTo(1);
        play.talk(player, JAR);
        play.talk(player, XENOVIA);

        assertThat(bag.content()).isEmpty();
        assertThat(play.pagesOf(player))
                .containsExactly("30912-06.html", "30912-06.html", "30973-01.html", "30912-06.html");
    }

    @ParameterizedTest(name = "without {0}")
    @ValueSource(ints = {4274, 4275, 4276, 4277, 4278, 4281})
    void jar_shouldStaySilent_andTakeNothing_whenAnythingIsMissing(int missing) {
        startedAt(3);
        holdAllBones();
        bag.with(POWDER, 1);
        bag.takeAll(player, missing);
        final Map<Integer, Long> before = bag.content();

        play.talk(player, JAR);
        for (String link : List.of("30973-02.html", "30973-03.html", "30973-05.html", "30973-07.html")) {
            play.click(player, JAR, link);
        }

        assertThat(bag.content()).isEqualTo(before);
        assertThat(play.pagesOf(player))
                .containsExactly("30973-11.html", NOTHING_HERE, NOTHING_HERE, NOTHING_HERE, NOTHING_HERE);
        assertThat(step()).isEqualTo(3);
    }

    @ParameterizedTest(name = "a roll of {0}")
    @CsvSource({
        "0, 30973-02.html, 30973-08.html, 30973-03.html, 6",
        "39, 30973-02.html, 30973-08.html, 30973-03.html, 6",
        "40, 30973-04.html, 30973-09.html, 30973-05.html, 6",
        "79, 30973-04.html, 30973-09.html, 30973-05.html, 6",
        "80, 30973-06.html, 30973-10.html, 30973-07.html, 7",
        "99, 30973-06.html, 30973-10.html, 30973-07.html, 7"
    })
    void jar_shouldCallOneSpirit_whoAnswersOnlyToTheRightLink(
            int roll, String voice, String again, String explained, int step) {
        startedAt(3);
        holdAllBones();
        bag.with(POWDER, 1);
        whenDrawn(roll);

        play.talk(player, JAR);
        assertThat(bag.content()).isEmpty();
        whenDrawn(99 - roll);
        play.click(player, JAR, "30973-02.html");
        play.talk(player, JAR);
        play.talk(player, DOROTHY);
        assertThat(play.pagesOf(player)).containsExactly("30973-01.html", voice, again, "30970-10.html");
        List.of("30973-03.html", "30973-05.html", "30973-07.html").stream()
                .filter(link -> !link.equals(explained))
                .forEach(link -> play.click(player, JAR, link));
        assertThat(step()).isEqualTo(3);
        clickTwice(JAR, explained);
        play.talk(player, JAR);

        assertThat(step()).isEqualTo(step);
        assertThat(play.pagesOf(player))
                .endsWith("30970-10.html", NOTHING_HERE, NOTHING_HERE, explained, "30973-11.html");
    }

    @ParameterizedTest(name = "the step {0}, a roll of {1}, {2} pieces")
    @CsvSource({
        "6, 0, 0, 4407, 3, 5390, 30970-11.html",
        "6, 99, 2, 4407, 3, 5530, 30970-11.html",
        "7, 92, 0, 4407, 5, 3040, 30970-12.html",
        "7, 93, 3, 3456, 1, 3250, 30970-12.html"
    })
    void dorothy_shouldShareOnce_andAskAgain(
            int step, int roll, int pieces, int thing, long count, long adena, String page) {
        startedAt(step);
        if (pieces > 0) {
            bag.with(PIECES, pieces);
        }
        whenDrawn(roll);

        play.talk(player, DOROTHY);
        play.talk(player, DOROTHY);

        assertThat(bag.count(player, thing)).isEqualTo(count);
        assertThat(bag.count(player, thing == BILL ? DIAMOND : BILL)).isZero();
        assertThat(bag.count(player, ADENA)).isEqualTo(adena);
        assertThat(play.pagesOf(player)).containsExactly(page, "30970-01.htm");
    }

    @Test
    void orpheus_shouldPayForThePiecesOnce() {
        startedAt(1);
        play.talk(player, ORPHEUS);
        bag.with(PIECES, 3);

        play.talk(player, ORPHEUS);
        play.click(player, ORPHEUS, "30971-02.html");
        clickTwice(ORPHEUS, "30971-03.html");

        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 312L));
        assertThat(play.pagesOf(player))
                .containsExactly(NOTHING_HERE, "30971-01.html", "30971-02.html", "30971-03.html", NOTHING_HERE);
    }

    @Test
    void roman_shouldTradeForABill() {
        startedAt(1);

        play.talk(player, ROMAN);
        bag.with(BILL, 1);
        play.talk(player, ROMAN);

        assertThat(play.pagesOf(player)).containsExactly("30897-02.html", "30897-01.html");
    }

    @Test
    void givingUp_shouldLeaveTheOfferOpen_andForgetTheSpirit() {
        startedAt(3);
        holdAllBones();
        bag.with(POWDER, 1);
        play.talk(player, JAR);
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).drop());

        play.talk(player, DOROTHY);
        play.click(player, DOROTHY, "30970-02.htm");
        goOnAt(3);
        play.talk(player, JAR);

        assertThat(play.pagesOf(player))
                .containsExactly("30973-01.html", "30970-01.htm", "30970-02.htm", "30973-11.html");
    }

    private void holdAllBones() {
        for (int bone : BONES) {
            bag.with(bone, 1);
        }
    }

    private static Map<Integer, Long> bones() {
        final Map<Integer, Long> all = new TreeMap<>();
        for (int bone : BONES) {
            all.put(bone, 1L);
        }
        return all;
    }

    private void whenDrawn(int roll) {
        when(random.nextInt(100)).thenReturn(roll);
    }

    private void clickTwice(int npc, String link) {
        play.click(player, npc, link);
        play.click(player, npc, link);
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    /** With all that the quest has noted before. */
    private void goOnAt(int step) {
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).advanceQuietlyTo(step));
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
