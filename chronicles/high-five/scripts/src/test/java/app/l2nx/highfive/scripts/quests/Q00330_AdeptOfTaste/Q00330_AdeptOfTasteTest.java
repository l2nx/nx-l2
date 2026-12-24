/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00330_AdeptOfTaste;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00330_AdeptOfTasteTest {
    private static final String NAME = "Q00330_AdeptOfTaste";
    private static final int ROLLANT = 30069;
    private static final int JONAS = 30469;
    private static final int MONSTER_EYE_SEARCHER = 20265;
    private static final int INGREDIENT_LIST = 1420;
    private static final int[] FIVE_PLAIN_INGREDIENTS = {1424, 1429, 1433, 1437, 1441};
    private static final int CREATURE_BOOK = 1439;
    private static final int BODY_OF_MONSTER_EYE = 1440;
    private static final int MONSTER_EYE_MEAT = 1441;

    private final Bag bag = new Bag();
    private final ScriptPlay play = new ScriptPlay(new Q00330_AdeptOfTaste(new Quests(), bag));
    private final Player player = play.player();

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void jonas_shouldCookOneDish_ofFiveIngredients() {
        play.startQuest(player, NAME, 1);
        bag.give(player, INGREDIENT_LIST, 1);
        IntStream.of(FIVE_PLAIN_INGREDIENTS).forEach(ingredient -> bag.give(player, ingredient, 1));

        play.talk(player, JONAS);
        play.talk(player, JONAS);

        assertThat(play.pagesOf(player)).hasSize(2).first().asString().isIn("30469-05t1.html", "30469-05t2.html");
        assertThat(play.pagesOf(player)).last().isEqualTo("30469-06.html");
        assertThat(bag.content()).hasSize(1).containsAnyOf(Map.entry(1442, 1L), Map.entry(1443, 1L));
    }

    @Test
    void rollant_shouldMakeMeat_ofThirtyMonsterEyes() {
        play.startQuest(player, NAME, 1);
        play.talk(player, ROLLANT);

        for (int kill = 0; kill < 200; kill++) {
            play.kill(player, MONSTER_EYE_SEARCHER);
        }

        assertThat(bag.content()).isEqualTo(Map.of(CREATURE_BOOK, 1L, BODY_OF_MONSTER_EYE, 30L));

        play.talk(player, ROLLANT);

        assertThat(play.pagesOf(player)).containsExactly("30069-01.html", "30069-03.html");
        assertThat(bag.content()).isEqualTo(Map.of(MONSTER_EYE_MEAT, 1L));
    }
}
