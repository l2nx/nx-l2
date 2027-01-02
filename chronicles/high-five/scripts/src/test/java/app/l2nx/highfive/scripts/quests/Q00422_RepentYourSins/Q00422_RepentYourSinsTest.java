/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00422_RepentYourSins;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pvp.Kills;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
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
class Q00422_RepentYourSinsTest {
    private static final String NAME = "Q00422_RepentYourSins";
    private static final int PUSHKIN = 30300;
    private static final int PIOTUR = 30597;
    private static final int KATARI = 30668;
    private static final int JUDGE = 30981;

    private static final int FORGED = 4330;
    private static final int MANUAL = 4331;
    /** Those that call the sin eater. */
    private static final int COLLAR = 4425;
    /** Those that are left. */
    private static final int OLD_MANACLES = 4426;

    private static final int SILVER = 1873;
    private static final int ADAMANTITE = 1877;
    private static final int COKES = 1879;
    private static final int STEEL = 1880;
    private static final int FRAME = 1892;

    private static final String PUT_IN_MANACLES = "30981-11.html";
    private static final String RELEASE = "30981-15t.html";
    private static final String QUIT = "30981-18.html";
    private static final String NOTHING_HERE = "noquest.htm";

    private final Bag bag = spy(new Bag());
    private final RandomGenerator random = mock(RandomGenerator.class);
    private final Quests quests = new Quests();
    private MockedStatic<ClockBridge> clock;
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        clock = mockStatic(ClockBridge.class, CALLS_REAL_METHODS);
        clock.when(ClockBridge::random).thenReturn(random);
        play = new ScriptPlay(new Q00422_RepentYourSins(quests, bag));
        player = play.player();
        when(player.getLevel()).thenReturn(40);
        haveMurdered(5);
    }

    @AfterEach
    void tearDown() {
        play.close();
        clock.close();
    }

    @ParameterizedTest(name = "{0} murders")
    @CsvSource({"0, 30981-01.htm, 30981-01.htm", "1, 30981-02.htm, 30981-05.htm"})
    void judge_shouldOfferPenitence_toAMurderer(int murders, String offer, String answer) {
        haveMurdered(murders);

        play.talk(player, JUDGE);
        play.click(player, JUDGE, "ACCEPT");

        assertThat(play.pagesOf(player)).containsExactly(offer, answer);
    }

    @ParameterizedTest(name = "level {0}: the NPC {3}")
    @CsvSource({
        "1, 30981-03.htm, 2, 30668, 20039, 4326, 10",
        "20, 30981-03.htm, 2, 30668, 20039, 4326, 10",
        "21, 30981-04.htm, 3, 30597, 20494, 4327, 10",
        "30, 30981-04.htm, 3, 30597, 20494, 4327, 10",
        "31, 30981-05.htm, 4, 30612, 20193, 4328, 1",
        "40, 30981-05.htm, 4, 30612, 20193, 4328, 1",
        "41, 30981-06.htm, 5, 30718, 20561, 4329, 3",
        "85, 30981-06.htm, 5, 30718, 20561, 4329, 3"
    })
    void judge_shouldSendToTheErrandOfTheLevel(
            int level, String sent, int step, int helped, int monster, int trophy, int count) {
        when(player.getLevel()).thenReturn(level);
        play.click(player, JUDGE, "ACCEPT");
        play.click(player, JUDGE, "ACCEPT");
        play.talk(player, JUDGE);
        assertThat(step()).isEqualTo(step);
        play.kill(player, monster);
        assertThat(bag.content()).isEmpty();

        play.talk(player, helped);
        assertThat(step()).isEqualTo(step + 4);
        killOften(monster, count + 1);
        assertThat(bag.content()).isEqualTo(Map.of(trophy, (long) count));
        assertThat(bag.chanceOf(trophy)).isEqualTo(1);
        bag.take(player, trophy, 1);
        play.talk(player, helped);
        play.talk(player, JUDGE);
        assertThat(step()).isEqualTo(step + 4);
        play.kill(player, monster);
        play.talk(player, helped);
        assertThat(step()).isEqualTo(step + 8);
        play.talk(player, helped);
        play.kill(player, monster);
        assertThat(bag.content()).isEmpty();
        play.talk(player, JUDGE);
        play.talk(player, helped);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        sent,
                        "30981-07.html",
                        helped + "-01.html",
                        helped + "-02.html",
                        "30981-07.html",
                        helped + "-03.html",
                        helped + "-04.html",
                        "30981-08.html",
                        helped + "-04.html");
        assertThat(bag.content()).isEqualTo(Map.of(MANUAL, 1L));
        assertThat(step()).isEqualTo(14);
    }

    @Test
    void whoWasNotHelped_shouldNotThank() {
        when(player.getLevel()).thenReturn(20);
        play.click(player, JUDGE, "ACCEPT");
        advanceTo(14);

        play.talk(player, PIOTUR);
        play.talk(player, KATARI);

        assertThat(play.pagesOf(player)).endsWith(NOTHING_HERE, "30668-04.html");
    }

    @ParameterizedTest(name = "one of the item {0} is missing")
    @ValueSource(ints = {SILVER, ADAMANTITE, COKES, STEEL, FRAME})
    void pushkin_shouldForgeManaclesOnce_onlyOfAllOfIt(int missing) {
        startedAt(14);
        bag.with(MANUAL, 1)
                .with(SILVER, 10)
                .with(ADAMANTITE, 2)
                .with(COKES, 10)
                .with(STEEL, 5)
                .with(FRAME, 1);
        bag.take(player, missing, 1);
        final Map<Integer, Long> before = bag.content();
        play.talk(player, JUDGE);
        play.talk(player, PUSHKIN);
        assertThat(bag.content()).isEqualTo(before);

        bag.with(missing, 1);
        talkTwice(PUSHKIN);
        play.talk(player, JUDGE);

        assertThat(bag.content()).isEqualTo(Map.of(FORGED, 1L));
        assertThat(step()).isEqualTo(15);
        assertThat(play.pagesOf(player))
                .containsExactly("30981-09.html", "30300-02.html", "30300-01.html", "30300-03.html", "30981-10.html");
    }

    @Test
    void lostManual_shouldBeGivenAgainByTheJudge() {
        startedAt(14);

        play.talk(player, PUSHKIN);
        talkTwice(JUDGE);

        assertThat(bag.content()).isEqualTo(Map.of(MANUAL, 1L));
        assertThat(play.pagesOf(player)).containsExactly(NOTHING_HERE, "30981-08.html", "30981-09.html");
    }

    @Test
    void lostManacles_shouldBeGivenAgainByPushkin() {
        startedAt(15);

        play.talk(player, JUDGE);
        assertThat(bag.content()).isEmpty();
        talkTwice(PUSHKIN);
        play.talk(player, JUDGE);

        assertThat(bag.content()).isEqualTo(Map.of(FORGED, 1L));
        assertThat(step()).isEqualTo(15);
        assertThat(play.pagesOf(player))
                .containsExactly("30981-09.html", "30300-03.html", "30300-03.html", "30981-10.html");
    }

    @ParameterizedTest(name = "at step {0} for the item {1}")
    @CsvSource({"15, 4330", "10, 4426", "16, 4426"})
    void judge_shouldGiveTheSinEaterOnce(int step, int manacles) {
        startedAt(step);
        play.click(player, JUDGE, PUT_IN_MANACLES);
        assertThat(bag.content()).isEmpty();
        bag.with(manacles, 1);

        clickTwice(JUDGE, PUT_IN_MANACLES);
        assertThat(bag.content()).isEqualTo(Map.of(COLLAR, 1L));
        assertThat(step()).isEqualTo(16);
        bag.with(OLD_MANACLES, 1);
        play.click(player, JUDGE, PUT_IN_MANACLES);

        assertThat(bag.content()).isEqualTo(Map.of(COLLAR, 1L, OLD_MANACLES, 1L));
        assertThat(play.pagesOf(player)).containsExactly(NOTHING_HERE, PUT_IN_MANACLES, NOTHING_HERE, NOTHING_HERE);
    }

    @ParameterizedTest(name = "a sin eater of level {0}")
    @CsvSource({"0, 30981-12.html, noquest.htm", "40, 30981-12.html, noquest.htm", "41, 30981-13.html, 30981-15.html"})
    void sinEater_shouldHaveToOutgrowTheLevelOfThePlayer(int level, String page, String release) {
        haveMurdered(1);
        withASinEater(level);

        play.talk(player, JUDGE);
        play.talk(player, PUSHKIN);
        play.click(player, JUDGE, "30981-14.html");
        play.click(player, JUDGE, RELEASE);

        assertThat(play.pagesOf(player)).endsWith(page, "30300-03.html", "30981-14.html", release);
        assertThat(murders()).isEqualTo(level == 41 ? 0 : 1);
        assertThat(bag.has(player, COLLAR)).isEqualTo(level != 41);
    }

    @Test
    void sinEater_shouldBeSentAwayFirst() {
        final Item collar = withASinEater(41);
        when(player.hasSummon()).thenReturn(true);

        clickTwice(JUDGE, RELEASE);
        assertThat(bag.content()).isEqualTo(Map.of(COLLAR, 1L));
        assertThat(murders()).isEqualTo(5);
        when(player.hasSummon()).thenReturn(false);
        play.click(player, JUDGE, RELEASE);

        verify(bag).take(player, collar);
        assertThat(play.pagesOf(player)).endsWith(RELEASE, RELEASE, "30981-16.html");
        assertThat(murders()).isEqualTo(4);
    }

    /** One more for each level the sin eater has gained above the player, who had level 40 at the beginning. */
    @ParameterizedTest(name = "sin eater {0}, player {1}, a draw of {3} out of {2}")
    @CsvSource({
        "41, 40, 1, 0, 19",
        "42, 40, 2, 0, 19",
        "42, 40, 2, 1, 18",
        "50, 40, 10, 9, 10",
        "50, 39, 10, 9, 10",
        "50, 43, 7, 6, 13",
        "45, 45, 1, 0, 19",
        "45, 50, 1, 0, 19"
    })
    void judge_shouldForgiveAsManyMurdersAsDrawn(int level, int levelOfThePlayer, int bound, int draw, int left) {
        haveMurdered(20);
        withASinEater(level);
        when(player.getLevel()).thenReturn(levelOfThePlayer);
        when(random.nextInt(bound)).thenReturn(draw);

        clickTwice(JUDGE, RELEASE);

        verify(random).nextInt(bound);
        assertThat(murders()).isEqualTo(left);
        assertThat(bag.content()).isEqualTo(Map.of(OLD_MANACLES, 1L));
        assertThat(step()).isEqualTo(16);
        assertThat(play.pagesOf(player)).endsWith("30981-16.html", NOTHING_HERE);
    }

    @ParameterizedTest(name = "{0} murders, 3 forgiven")
    @CsvSource({"0, 0, 30981-15.html", "2, 0, 30981-15.html", "3, 0, 30981-15.html", "4, 1, 30981-16.html"})
    void quest_shouldEnd_withTheLastMurder(int murders, int left, String page) {
        withASinEater(43);
        haveMurdered(murders);
        when(random.nextInt(3)).thenReturn(2);

        play.click(player, JUDGE, RELEASE);

        assertThat(play.pagesOf(player)).last().isEqualTo(page);
        assertThat(murders()).isEqualTo(left);
        assertThat(bag.content()).isEqualTo(Map.of(OLD_MANACLES, 1L));
    }

    @Test
    void forgivenPlayer_shouldReadTheRefusal_untilTheNextMurder() {
        haveMurdered(1);
        withASinEater(41);
        clickTwice(JUDGE, RELEASE);
        play.talk(player, JUDGE);
        haveMurdered(1);
        play.talk(player, JUDGE);
        play.click(player, JUDGE, "ACCEPT");

        assertThat(play.pagesOf(player)).endsWith("30981-15.html", "30981-01.htm", "30981-02.htm", "30981-05.htm");
        assertThat(bag.content()).isEqualTo(Map.of(OLD_MANACLES, 1L));
    }

    @Test
    void penitent_shouldGoOnWithTheOldManacles() {
        withASinEater(41);
        play.click(player, JUDGE, RELEASE);
        when(player.getLevel()).thenReturn(42);

        play.talk(player, PUSHKIN);
        play.talk(player, JUDGE);
        play.click(player, JUDGE, "30981-17.html");
        play.click(player, JUDGE, PUT_IN_MANACLES);
        final Item collar = sinEaterOf(42);
        play.talk(player, JUDGE);
        when(collar.getEnchantLevel()).thenReturn(43);
        play.click(player, JUDGE, RELEASE);

        assertThat(play.pagesOf(player))
                .endsWith(
                        "30300-03.html",
                        "30981-16t.html",
                        "30981-17.html",
                        PUT_IN_MANACLES,
                        "30981-12.html",
                        "30981-16.html");
        assertThat(murders()).isEqualTo(3);
    }

    @Test
    void penitent_shouldBeAbleToQuit_butNotWithTheSinEater() {
        withASinEater(41);
        play.click(player, JUDGE, QUIT);
        assertThat(step()).isEqualTo(16);
        play.click(player, JUDGE, RELEASE);

        clickTwice(JUDGE, QUIT);
        play.talk(player, JUDGE);

        assertThat(play.pagesOf(player)).endsWith(NOTHING_HERE, "30981-16.html", QUIT, "30981-02.htm");
        assertThat(murders()).isEqualTo(4);
        assertThat(bag.content()).isEqualTo(Map.of(OLD_MANACLES, 1L));
    }

    /** The sin eater has died for good, or the old manacles were sold. */
    @Test
    void whoHasNoManaclesLeft_shouldHaveNewOnesMade() {
        startedAt(16);

        talkTwice(JUDGE);

        assertThat(bag.content()).isEqualTo(Map.of(MANUAL, 1L));
        assertThat(step()).isEqualTo(14);
        assertThat(play.pagesOf(player)).containsExactly("30981-08.html", "30981-09.html");
    }

    @ParameterizedTest(name = "step {0}, NPC {1}")
    @CsvSource({
        "2, 30668, 30668-01.html, 6",
        "3, 30597, 30597-01.html, 7",
        "4, 30612, 30612-01.html, 8",
        "5, 30718, 30718-01.html, 9",
        "6, 30668, 30668-02.html, 6",
        "7, 30597, 30597-02.html, 7",
        "8, 30612, 30612-02.html, 8",
        "9, 30718, 30718-02.html, 9",
        "10, 30981, 30981-08.html, 14",
        "11, 30981, 30981-08.html, 14",
        "12, 30981, 30981-08.html, 14",
        "13, 30981, 30981-08.html, 14",
        "14, 30981, 30981-08.html, 14",
        "15, 30300, 30300-03.html, 15",
        "16, 30981, 30981-08.html, 14"
    })
    void whoHasOnlyTheStep_shouldBeLedOn(int step, int npc, String page, int next) {
        startedAt(step);

        play.talk(player, npc);

        assertThat(play.pagesOf(player)).containsExactly(page);
        assertThat(step()).isEqualTo(next);
    }

    @Test
    void stranger_shouldGetNoTrophy() {
        play.kill(player, 20039);

        assertThat(bag.content()).isEmpty();
    }

    /** Given to a player of level 40. */
    private Item withASinEater(int level) {
        startedAt(15);
        bag.with(FORGED, 1);
        play.click(player, JUDGE, PUT_IN_MANACLES);
        return sinEaterOf(level);
    }

    /** The manacles have this level as long as they are in the bag. */
    private Item sinEaterOf(int level) {
        final Item collar = mock(Item.class);
        when(collar.getId()).thenReturn(COLLAR);
        when(collar.getEnchantLevel()).thenReturn(level);
        doAnswer(_ -> bag.has(player, COLLAR) ? collar : null).when(bag).find(player, COLLAR);
        return collar;
    }

    private void haveMurdered(int murders) {
        WorldLoopExtension.runInPass(() -> Kills.setMurders(player, murders));
    }

    private int murders() {
        return WorldLoopExtension.callInPass(() -> Kills.murders(player));
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private void advanceTo(int step) {
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).advanceQuietlyTo(step));
    }

    private int step() {
        return play.stepOf(player, NAME);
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
