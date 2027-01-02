/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00344_1000YearsTheEndOfLamentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.spy;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00344_1000YearsTheEndOfLamentationTest {
    private static final String NAME = "Q00344_1000YearsTheEndOfLamentation";
    private static final int GILMORE = 30754;
    private static final int KAIEN = 30623;
    private static final int ADENA = 57;
    private static final int ARTICLES = 4269;
    private static final int OLD_KEY = 4270;
    private static final int OLD_HILT = 4271;
    private static final int TOTEM_NECKLACE = 4272;
    private static final int CRUCIFIX = 4273;
    private static final int COLLECT = 1;
    private static final int DELIVER = 2;
    /** The rarest reward comes once in a hundred. */
    private static final int DELIVERIES = 2_000;

    private final Bag bag = spy(new Bag());
    private final Quests quests = new Quests();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void playTheQuest() {
        doAnswer(call -> bag.with(call.getArgument(1), call.<Long>getArgument(2)))
                .when(bag)
                .reward(any(), anyInt(), anyLong());
        play = new ScriptPlay(new Q00344_1000YearsTheEndOfLamentation(quests, bag));
        player = play.player();
    }

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void gilmore_shouldRecogniseOneRelic_amongAThousandArticles() {
        final Map<Integer, String> stories = Map.of(
                OLD_KEY, "30754-10.html",
                OLD_HILT, "30754-11.html",
                TOTEM_NECKLACE, "30754-12.html",
                CRUCIFIX, "30754-13.html");
        bag.with(ARTICLES, 1000);
        play.startQuest(player, NAME, COLLECT);

        play.click(player, GILMORE, "30754-08.html");
        play.click(player, GILMORE, "relic_info");

        assertThat(bag.content()).hasSize(1).containsValue(1L);
        final int relic = bag.content().keySet().iterator().next();
        assertThat(play.pagesOf(player)).containsExactly("30754-09.html", stories.get(relic));
        assertThat(play.stepOf(player, NAME)).isEqualTo(DELIVER);
    }

    @Test
    void gilmore_shouldPayForEachArticle() {
        // Five times in a thousand a relic comes instead of the adena.
        for (int attempt = 0; attempt < 10 && bag.count(player, ADENA) == 0; attempt++) {
            bag.takeAll(player, OLD_KEY, OLD_HILT, TOTEM_NECKLACE, CRUCIFIX);
            play.startQuest(player, NAME, COLLECT);
            bag.with(ARTICLES, 5);
            play.click(player, GILMORE, "30754-08.html");
        }
        play.click(player, GILMORE, "30754-08.html");

        assertThat(play.pagesOf(player)).endsWith("30754-08.html", "30754-07.html");
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 300L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(COLLECT);
    }

    @ParameterizedTest(name = "the relic {1} for the NPC {2}")
    @CsvSource({
        "1, 4271, 30623, 30754-11.html",
        "2, 4270, 30756, 30754-10.html",
        "3, 4272, 30704, 30754-12.html",
        "4, 4273, 30857, 30754-13.html"
    })
    void descendant_shouldPayForTheRelicOnce(int number, int relic, int descendant, String story) {
        bag.with(relic, 1);
        play.startQuest(player, NAME, DELIVER);
        rememberTheRelic(number);

        play.click(player, GILMORE, "relic_info");
        play.talk(player, GILMORE);
        play.talk(player, descendant);
        play.talk(player, descendant);

        assertThat(play.pagesOf(player))
                .containsExactly(story, "30754-14.html", descendant + "-01.html", descendant + "-02.html");
        assertThat(bag.content()).hasSize(1).doesNotContainKey(relic);
        assertThat(play.stepOf(player, NAME)).isEqualTo(COLLECT);
    }

    private static List<Arguments> descendant_shouldGiveEachOfTheRewards() {
        return List.of(
                Arguments.of(1, OLD_HILT, 30623, Set.of(1874, 1887, 951, 133)),
                Arguments.of(2, OLD_KEY, 30756, Set.of(1879, 951, 885)),
                Arguments.of(3, TOTEM_NECKLACE, 30704, Set.of(1882, 1881, 191)),
                Arguments.of(4, CRUCIFIX, 30857, Set.of(1875, 952, 2437)));
    }

    @ParameterizedTest(name = "the relic {1} for the NPC {2}")
    @MethodSource
    void descendant_shouldGiveEachOfTheRewards(int number, int relic, int descendant, Set<Integer> rewards) {
        play.startQuest(player, NAME, DELIVER);
        rememberTheRelic(number);

        for (int delivery = 0; delivery < DELIVERIES; delivery++) {
            bag.with(relic, 1);
            play.talk(player, descendant);
        }

        assertThat(bag.content()).containsOnlyKeys(rewards);
    }

    @Test
    void gilmore_shouldSendBackToTheHunt_whoHasLostTheRelic() {
        play.startQuest(player, NAME, DELIVER);
        rememberTheRelic(1);

        play.talk(player, KAIEN);
        play.talk(player, GILMORE);
        play.talk(player, GILMORE);

        assertThat(play.pagesOf(player)).containsExactly("30623-02.html", "30754-15.html", "30754-05.html");
        assertThat(bag.content()).isEmpty();
        assertThat(play.stepOf(player, NAME)).isEqualTo(COLLECT);
    }

    private void rememberTheRelic(int number) {
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).set(QuestCounter.named("memoState"), number));
    }
}
