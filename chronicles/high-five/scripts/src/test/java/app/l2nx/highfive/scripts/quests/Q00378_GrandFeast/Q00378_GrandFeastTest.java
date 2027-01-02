/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.l2nx.highfive.scripts.quests.Q00378_GrandFeast;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00378_GrandFeastTest {
    private static final String NAME = "Q00378_GrandFeast";
    private static final int RANSPO = 30594;
    private static final int SALAD = 1455;
    private static final int SAUCE = 1456;
    private static final int STEAK = 1457;
    private static final int SCORE = 4421;
    private static final int WINE_15 = 5956;
    private static final int WINE_30 = 5957;
    private static final int WINE_60 = 5958;
    private static final int DESSERT = 5959;
    private static final int ADENA = 57;

    private final Bag bag = new Bag();
    private final Quests quests = new Quests();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q00378_GrandFeast(quests, bag));
        player = play.player();
        when(player.getLevel()).thenReturn(20);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @ParameterizedTest(name = "level {0}")
    @CsvSource({"19, 30594-03.html", "20, 30594-01.htm"})
    void ranspo_shouldAsk_fromLevel20(int level, String page) {
        when(player.getLevel()).thenReturn(level);

        play.talk(player, RANSPO);

        assertThat(play.pagesOf(player)).containsExactly(page);
    }

    @ParameterizedTest(name = "the wine {0} with the recipe {2}")
    @CsvSource({
        "5956, 30594-05.html, 1455, 30594-14.html, 847, 1, 5700",
        "5956, 30594-05.html, 1456, 30594-15.html, 846, 2, 1200",
        "5956, 30594-05.html, 1457, 30594-16.html, 879, 1, 8100",
        "5957, 30594-06.html, 1455, 30594-14.html, 846, 2, 0",
        "5957, 30594-06.html, 1456, 30594-15.html, 879, 1, 6900",
        "5957, 30594-06.html, 1457, 30594-16.html, 910, 1, 0",
        "5958, 30594-07.html, 1455, 30594-14.html, 909, 1, 25400",
        "5958, 30594-07.html, 1456, 30594-15.html, 890, 2, 8500",
        "5958, 30594-07.html, 1457, 30594-16.html, 848, 1, 2200"
    })
    void feast_shouldBePaidOnce_byItsWineAndMainCourse(
            int wine, String wineLink, int recipe, String recipeLink, int jewel, long count, long adena) {
        // Two of each: a second try would find one.
        bag.with(wine, 2).with(SCORE, 2).with(recipe, 2).with(DESSERT, 2);

        play.click(player, RANSPO, "30594-02.htm");
        play.talk(player, RANSPO);
        clickTwice(wineLink);
        play.talk(player, RANSPO);
        clickTwice("30594-12.html");
        play.talk(player, RANSPO);
        clickTwice(recipeLink);
        assertThat(step()).isEqualTo(4);
        assertThat(bag.content()).isEqualTo(Map.of(wine, 1L, SCORE, 1L, recipe, 1L, DESSERT, 2L));
        play.talk(player, RANSPO);
        play.talk(player, RANSPO);

        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30594-02.htm",
                        "30594-04.html",
                        wineLink,
                        "30594-11.html",
                        "30594-12.html",
                        "30594-13.html",
                        recipeLink,
                        "30594-20.html",
                        "30594-01.htm");
        bag.takeAll(player, wine, SCORE, recipe);
        assertThat(bag.take(player, DESSERT, 1)).isTrue();
        assertThat(bag.content()).isEqualTo(adena == 0 ? Map.of(jewel, count) : Map.of(jewel, count, ADENA, adena));
    }

    @Test
    void ranspo_shouldTakeOnlyWhatIsNamed_andSayWhatIsMissing() {
        startedAt(1);
        bag.with(WINE_30, 1);
        play.click(player, RANSPO, "30594-05.html");
        play.click(player, RANSPO, "30594-07.html");
        play.click(player, RANSPO, "30594-09.html");
        assertThat(step()).isEqualTo(1);

        goOnAt(2);
        play.talk(player, RANSPO);
        play.click(player, RANSPO, "30594-12.html");
        assertThat(step()).isEqualTo(2);

        goOnAt(3);
        bag.with(SAUCE, 1);
        play.click(player, RANSPO, "30594-14.html");
        play.click(player, RANSPO, "30594-16.html");
        play.click(player, RANSPO, "30594-18.html");
        assertThat(step()).isEqualTo(3);

        goOnAt(4);
        play.talk(player, RANSPO);
        assertThat(step()).isEqualTo(4);

        assertThat(bag.content()).isEqualTo(Map.of(WINE_30, 1L, SAUCE, 1L));
        assertThat(play.pagesOf(player))
                .containsExactly(
                        "30594-08.html",
                        "30594-08.html",
                        "30594-09.html",
                        "30594-10.html",
                        "30594-10.html",
                        "30594-17.html",
                        "30594-17.html",
                        "30594-18.html",
                        "30594-19.html");
    }

    @ParameterizedTest(name = "the step {0}")
    @CsvSource({"1", "2", "3", "4"})
    void linksOfOtherSteps_shouldTakeNothing(int step) {
        startedAt(step);
        for (int item : List.of(WINE_15, WINE_30, WINE_60, SCORE, SALAD, SAUCE, STEAK)) {
            bag.with(item, 1);
        }
        final Map<Integer, Long> before = bag.content();

        if (step != 1) {
            List.of("30594-05.html", "30594-06.html", "30594-07.html").forEach(this::clickTwice);
        }
        if (step != 2) {
            clickTwice("30594-12.html");
        }
        if (step != 3) {
            List.of("30594-14.html", "30594-15.html", "30594-16.html").forEach(this::clickTwice);
        }

        assertThat(bag.content()).isEqualTo(before);
        assertThat(step()).isEqualTo(step);
        assertThat(play.pagesOf(player)).isEmpty();
    }

    @Test
    void secondFeast_shouldBePaidByItsOwnMenu() {
        prepare("30594-07.html", WINE_60, "30594-16.html", STEAK);
        prepare("30594-05.html", WINE_15, "30594-14.html", SALAD);

        assertThat(bag.content()).isEqualTo(Map.of(848, 1L, 847, 1L, ADENA, 7_900L));
    }

    @Test
    void feastOfTheOldQuest_shouldBePaidAsThePlainestOne() {
        startedAt(4);
        bag.with(DESSERT, 1);

        play.talk(player, RANSPO);

        assertThat(play.pagesOf(player)).containsExactly("30594-20.html");
        assertThat(bag.content()).isEqualTo(Map.of(847, 1L, ADENA, 5_700L));
    }

    @Test
    void givingUp_shouldLeaveTheOfferOpen() {
        startedAt(4);
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).drop());

        play.talk(player, RANSPO);

        assertThat(play.pagesOf(player)).containsExactly("30594-01.htm");
    }

    private void prepare(String wineLink, int wine, String recipeLink, int recipe) {
        bag.with(wine, 1).with(SCORE, 1).with(recipe, 1).with(DESSERT, 1);
        play.click(player, RANSPO, "30594-02.htm");
        play.click(player, RANSPO, wineLink);
        play.click(player, RANSPO, "30594-12.html");
        play.click(player, RANSPO, recipeLink);
        play.talk(player, RANSPO);
    }

    private void clickTwice(String link) {
        play.click(player, RANSPO, link);
        play.click(player, RANSPO, link);
    }

    private void startedAt(int step) {
        play.startQuest(player, NAME, step);
    }

    private void goOnAt(int step) {
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).advanceQuietlyTo(step));
    }

    private int step() {
        return play.stepOf(player, NAME);
    }
}
