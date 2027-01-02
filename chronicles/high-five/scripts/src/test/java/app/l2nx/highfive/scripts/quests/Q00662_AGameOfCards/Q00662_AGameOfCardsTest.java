/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00662_AGameOfCards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestCounter;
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
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00662_AGameOfCardsTest {
    private static final String NAME = "Q00662_AGameOfCards";
    private static final int KLUMP = 30845;
    private static final int RED_GEM = 8765;
    private static final long BET = 50;
    private static final int PLAY_CARDS = 1;
    private static final int CARDS = 5;
    private static final String DEAL = "30845-11.html";
    private static final String NO_PAIR = "30845-19.html";

    private final Bag bag = spy(new Bag());
    private final Quests quests = new Quests();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void playTheQuest() {
        doAnswer(call -> bag.with(call.getArgument(1), call.<Long>getArgument(2)))
                .when(bag)
                .reward(any(), anyInt(), anyLong());
        play = new ScriptPlay(new Q00662_AGameOfCards(quests, bag));
        player = play.player();
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void klump_shouldTakeTheBetOnce_andLeadBackToTheOpenRound() {
        bag.with(RED_GEM, 2 * BET);
        play.startQuest(player, NAME, PLAY_CARDS);

        play.click(player, KLUMP, DEAL);
        play.click(player, KLUMP, "turncard1");
        play.talk(player, KLUMP);
        play.click(player, KLUMP, DEAL);
        play.click(player, KLUMP, "playagain");

        assertThat(play.pagesOf(player))
                .containsExactly(DEAL, "30845-12.html", "30845-11a.html", "30845-11a.html", "30845-11a.html");
        assertThat(bag.content()).isEqualTo(Map.of(RED_GEM, BET));
    }

    @Test
    void klump_shouldPayARoundOnce() {
        play.startQuest(player, NAME, PLAY_CARDS);

        winARound();
        final Map<Integer, Long> prize = bag.content();
        final int pages = play.pagesOf(player).size();
        turnAllCards();

        assertThat(prize).isNotEmpty().doesNotContainKey(RED_GEM);
        assertThat(bag.content()).isEqualTo(prize);
        assertThat(play.pagesOf(player)).hasSize(pages);
    }

    private static List<Arguments> klump_shouldPayForTheHand() {
        return List.of(
                Arguments.of(List.of(7, 7, 7, 7, 7), "30845-13.html", Map.of(8868, 43L, 959, 3L, 729, 1L)),
                Arguments.of(List.of(7, 7, 2, 7, 7), "30845-14.html", Map.of(959, 2L, 951, 2L)),
                Arguments.of(List.of(7, 2, 7, 2, 7), "30845-15.html", Map.of(729, 1L, 947, 2L, 955, 1L)),
                Arguments.of(List.of(7, 2, 7, 3, 7), "30845-16.html", Map.of(951, 2L)),
                Arguments.of(List.of(7, 2, 7, 3, 2), "30845-17.html", Map.of(951, 1L)),
                Arguments.of(List.of(7, 2, 4, 3, 2), "30845-18.html", Map.of(956, 2L)),
                Arguments.of(List.of(7, 2, 4, 3, 14), NO_PAIR, Map.of()));
    }

    @ParameterizedTest(name = "the cards {0}")
    @MethodSource
    void klump_shouldPayForTheHand(List<Integer> cards, String page, Map<Integer, Long> prize) {
        play.startQuest(player, NAME, PLAY_CARDS);
        WorldLoopExtension.runInPass(() -> {
            for (int card = 0; card < CARDS; card++) {
                quests.byName(player, NAME).set(QuestCounter.named("card" + (card + 1)), cards.get(card));
            }
        });

        turnAllCards();

        assertThat(play.pagesOf(player)).last().isEqualTo(page);
        assertThat(bag.content()).isEqualTo(prize);
    }

    @Test
    void klump_shouldNotDeal_withoutTheWholeBet() {
        bag.with(RED_GEM, BET - 1);
        play.startQuest(player, NAME, PLAY_CARDS);

        play.click(player, KLUMP, DEAL);
        turnAllCards();

        assertThat(play.pagesOf(player)).isEmpty();
        assertThat(bag.content()).isEqualTo(Map.of(RED_GEM, BET - 1));
    }

    @Test
    void klump_shouldNotDeal_beforeTheQuestIsTaken() {
        bag.with(RED_GEM, BET);
        when(player.getLevel()).thenReturn(61);

        play.talk(player, KLUMP);
        play.click(player, KLUMP, DEAL);

        assertThat(play.pagesOf(player)).containsExactly("30845-01.htm");
        assertThat(bag.content()).isEqualTo(Map.of(RED_GEM, BET));
    }

    private void winARound() {
        for (int round = 0; round < 100; round++) {
            bag.with(RED_GEM, BET);
            play.click(player, KLUMP, DEAL);
            turnAllCards();
            if (!NO_PAIR.equals(play.pagesOf(player).getLast())) {
                return;
            }
        }
        throw new AssertionError("no round of a hundred was won");
    }

    private void turnAllCards() {
        for (int card = 1; card <= CARDS; card++) {
            play.click(player, KLUMP, "turncard" + card);
        }
    }
}
