/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00663_SeductiveWhispers;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00663_SeductiveWhispersTest {
    private static final String NAME = "Q00663_SeductiveWhispers";
    private static final int WILBERT = 30846;
    private static final int HUNGERED_CORPSE = 20954;
    private static final int SPIRIT_BEAD = 8766;
    private static final long BET = 50;
    private static final int COLLECT_AND_PLAY = 1;

    private static final String BEGIN_ROUND = "30846-09.html";
    private static final String DRAW = "30846-14.html";
    private static final String LET_WILBERT_DRAW = "30846-19.html";
    private static final String PLAY_ON = "30846-20.html";
    private static final String TAKE_THE_PRIZE = "30846-21.html";
    private static final String WON = "30846-13.html";
    private static final String LOST = "30846-19.html";
    private static final String WON_THE_LAST_ROUND = "30846-14.html";
    private static final String NEXT_ROUND = "30846-09a.html";

    private static final int PLAYER_DRAWS = 2;
    private static final int ROUND_WON = 4;
    private static final int WINS_BEFORE_THE_LAST = 7;
    private static final int ADENA = 57;
    /** Enough to see each of eighteen things. */
    private static final int DRAWS = 1_000;

    private final Bag bag = new Bag();
    private final Quests quests = new Quests();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void playTheQuest() {
        play = new ScriptPlay(new Q00663_SeductiveWhispers(quests, bag));
        player = play.player();
        play.startQuest(player, NAME, COLLECT_AND_PLAY);
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void wilbert_shouldTakeTheBetOnce_whileTheRoundIsOpen() {
        bag.with(SPIRIT_BEAD, 2 * BET);

        play.click(player, WILBERT, BEGIN_ROUND);
        play.click(player, WILBERT, BEGIN_ROUND);
        play.talk(player, WILBERT);

        assertThat(play.pagesOf(player)).startsWith(BEGIN_ROUND).endsWith("30846-11.html");
        assertThat(bag.content()).isEqualTo(Map.of(SPIRIT_BEAD, BET));
    }

    @Test
    void wilbert_shouldNotPlay_withoutTheWholeBet() {
        bag.with(SPIRIT_BEAD, BET - 1);

        play.click(player, WILBERT, BEGIN_ROUND);
        play.click(player, WILBERT, DRAW);
        play.click(player, WILBERT, TAKE_THE_PRIZE);

        assertThat(play.pagesOf(player)).startsWith("30846-10.html").doesNotContain(DRAW, TAKE_THE_PRIZE);
        assertThat(bag.content()).isEqualTo(Map.of(SPIRIT_BEAD, BET - 1));
    }

    @Test
    void wilbert_shouldPayThePrizeOnce() {
        playUntil(WON);

        play.click(player, WILBERT, TAKE_THE_PRIZE);
        final Map<Integer, Long> prize = bag.content();
        play.click(player, WILBERT, TAKE_THE_PRIZE);
        play.click(player, WILBERT, PLAY_ON);
        play.click(player, WILBERT, DRAW);

        assertThat(prize).isNotEmpty();
        assertThat(bag.content()).isEqualTo(prize);
    }

    private static List<Arguments> wilbert_shouldPayForTheWins() {
        return List.of(
                Arguments.of(1, Map.of(ADENA, 40_000L)),
                Arguments.of(2, Map.of(ADENA, 80_000L)),
                Arguments.of(3, Map.of(ADENA, 110_000L, 955, 1L)),
                Arguments.of(4, Map.of(ADENA, 199_000L, 951, 1L)),
                Arguments.of(7, Map.of(ADENA, 1_284_000L, 947, 2L, 948, 2L)));
    }

    @ParameterizedTest(name = "{0} wins")
    @MethodSource
    void wilbert_shouldPayForTheWins(int wins, Map<Integer, Long> prize) {
        takeThePrizeAfter(wins);

        assertThat(bag.content()).isEqualTo(prize);
    }

    @Test
    void fiveWins_shouldGiveOneOfTheRecipes() {
        final List<Integer> recipes = IntStream.concat(
                        IntStream.rangeClosed(4963, 4972), IntStream.rangeClosed(5000, 5007))
                .boxed()
                .toList();

        final Map<Integer, Long> counts = drawPrizesAfter(5, 388_000);

        assertThat(counts).containsOnlyKeys(recipes);
        assertThat(counts.values()).containsOnly(1L);
    }

    @Test
    void sixWins_shouldGiveTheParts_ofOneOfTheWeapons() {
        final Map<Integer, Long> parts = new HashMap<>();
        IntStream.rangeClosed(4104, 4113).forEach(part -> parts.put(part, 12L));
        IntStream.rangeClosed(4114, 4121).forEach(part -> parts.put(part, 13L));

        assertThat(drawPrizesAfter(6, 675_000)).isEqualTo(parts);
    }

    @Test
    void nextRound_shouldCostNothing_andPutThePrizeAtStake() {
        playUntil(WON);

        play.click(player, WILBERT, PLAY_ON);
        play.click(player, WILBERT, TAKE_THE_PRIZE);
        play.click(player, WILBERT, BEGIN_ROUND);

        assertThat(play.pagesOf(player)).last().isEqualTo(NEXT_ROUND);
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void lastRound_shouldPayAtOnce_andEndTheGame() {
        for (int attempt = 0; attempt < 100 && bag.content().isEmpty(); attempt++) {
            set("wins", WINS_BEFORE_THE_LAST);
            set("phase", PLAYER_DRAWS);
            play.click(player, WILBERT, DRAW);
        }
        final Map<Integer, Long> prize = bag.content();
        assertThat(prize).isEqualTo(Map.of(ADENA, 2_384_000L, 729, 1L, 730, 2L));
        assertThat(play.pagesOf(player)).last().isEqualTo(WON_THE_LAST_ROUND);

        play.click(player, WILBERT, DRAW);
        play.click(player, WILBERT, TAKE_THE_PRIZE);
        play.click(player, WILBERT, BEGIN_ROUND);

        assertThat(play.pagesOf(player)).last().isEqualTo("30846-10.html");
        assertThat(bag.content()).isEqualTo(prize);
    }

    @Test
    void newGame_shouldBeginWithAnEmptyTable() {
        playUntil(LOST);

        bag.with(SPIRIT_BEAD, 1);
        play.click(player, WILBERT, "30846-22.html");

        assertThat(play.pagesOf(player)).last().isEqualTo("30846-22.html");
        assertThat(get("cardOnTable")).isZero();
    }

    @Test
    void beads_shouldFallOnlyBetweenGames() {
        play.kill(player, HUNGERED_CORPSE);
        assertThat(bag.content()).isEqualTo(Map.of(SPIRIT_BEAD, 1L));

        bag.with(SPIRIT_BEAD, BET - 1);
        play.click(player, WILBERT, BEGIN_ROUND);
        play.kill(player, HUNGERED_CORPSE);

        assertThat(bag.content()).isEmpty();
    }

    /** What was drawn, each with its count in one prize; the adena is the same every time. */
    private Map<Integer, Long> drawPrizesAfter(int wins, long adena) {
        final Map<Integer, Long> drawn = new HashMap<>();
        for (int draw = 0; draw < DRAWS; draw++) {
            takeThePrizeAfter(wins);
            assertThat(bag.take(player, ADENA, adena)).isTrue();
            assertThat(bag.content()).hasSize(1).doesNotContainKey(ADENA);
            bag.content().forEach((item, count) -> {
                assertThat(drawn.getOrDefault(item, count)).isEqualTo(count);
                drawn.put(item, count);
                bag.takeAll(player, item);
            });
        }
        return drawn;
    }

    private void takeThePrizeAfter(int wins) {
        set("wins", wins);
        set("phase", ROUND_WON);
        play.click(player, WILBERT, TAKE_THE_PRIZE);
    }

    /** Pays a bet for each game and leaves the bag empty. */
    private void playUntil(String end) {
        for (int game = 0; game < 100; game++) {
            drop();
            bag.with(SPIRIT_BEAD, BET);
            play.click(player, WILBERT, BEGIN_ROUND);
            String page;
            do {
                play.click(player, WILBERT, DRAW);
                page = play.pagesOf(player).getLast();
                if (!WON.equals(page)) {
                    play.click(player, WILBERT, LET_WILBERT_DRAW);
                    page = play.pagesOf(player).getLast();
                }
            } while (!WON.equals(page) && !LOST.equals(page));
            if (end.equals(page)) {
                return;
            }
        }
        throw new AssertionError("no game of a hundred ended with " + end);
    }

    /** A game that is over or not begun. */
    private void drop() {
        set("phase", 0);
        set("wins", 0);
    }

    private void set(String counter, int value) {
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).set(QuestCounter.named(counter), value));
    }

    private int get(String counter) {
        return WorldLoopExtension.callInPass(() -> quests.byName(player, NAME).get(QuestCounter.named(counter)));
    }
}
