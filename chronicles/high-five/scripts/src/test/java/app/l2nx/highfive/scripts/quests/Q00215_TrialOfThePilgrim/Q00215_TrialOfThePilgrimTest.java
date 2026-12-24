/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00215_TrialOfThePilgrim;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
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
class Q00215_TrialOfThePilgrimTest {
    private static final String NAME = "Q00215_TrialOfThePilgrim";
    private static final int ANDELLIA = 30362;
    private static final int GERALD = 30650;
    private static final int DORF = 30651;
    private static final int URUHA = 30652;
    private static final int LAVA_SALAMANDER = 27116;
    private static final int ADENA = 57;
    private static final int ESSENCE_OF_FLAME = 2725;
    private static final int GREY_BADGE = 2727;
    private static final int BOOK_OF_DARKNESS = 2731;
    private static final int TAG_OF_RUMOR = 2733;
    private static final String DONATE = "30650-02.html";
    private static final String BURN_THE_BOOK = "30362-05.html";

    private final Bag bag = new Bag();
    private final ScriptPlay play = new ScriptPlay(new Q00215_TrialOfThePilgrim(new Quests(), bag));
    private final Player player = play.player();

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void gerald_shouldTakeTheDonationOnce_andGiveItBackOnce() {
        bag.with(ADENA, 200_000).with(TAG_OF_RUMOR, 1);
        play.startQuest(player, NAME, 7);

        play.click(player, GERALD, DONATE);
        play.click(player, GERALD, DONATE);
        assertThat(bag.count(player, ADENA)).isEqualTo(100_000);

        play.talk(player, DORF);
        play.talk(player, GERALD);
        play.talk(player, GERALD);

        assertThat(play.pagesOf(player)).startsWith(DONATE, "30651-02.html", "30650-04.html");
        assertThat(play.stepOf(player, NAME)).isEqualTo(8);
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 200_000L, GREY_BADGE, 1L));
    }

    @Test
    void gerald_shouldGiveNothingBack_toWhoHasNotDonated() {
        bag.with(TAG_OF_RUMOR, 1);
        play.startQuest(player, NAME, 7);

        play.click(player, GERALD, DONATE);
        play.talk(player, DORF);
        play.talk(player, GERALD);

        assertThat(play.pagesOf(player)).startsWith("30650-03.html", "30651-01.html");
        assertThat(bag.content()).isEqualTo(Map.of(GREY_BADGE, 1L));
    }

    @Test
    void uruha_shouldNotGiveTheBookAgain_onceItIsBurnt() {
        play.startQuest(player, NAME, 15);

        play.talk(player, URUHA);
        assertThat(bag.content()).isEqualTo(Map.of(BOOK_OF_DARKNESS, 1L));

        play.click(player, ANDELLIA, BURN_THE_BOOK);
        play.talk(player, URUHA);

        assertThat(play.stepOf(player, NAME)).isEqualTo(16);
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void salamander_shouldGiveTheEssenceAgain_toWhoHasLostIt() {
        play.startQuest(player, NAME, 4);

        play.kill(player, LAVA_SALAMANDER);
        play.kill(player, LAVA_SALAMANDER);

        assertThat(bag.content()).isEqualTo(Map.of(ESSENCE_OF_FLAME, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(4);
    }

    @ParameterizedTest(name = "step {0}: the NPC {1} gives the item {2}")
    @CsvSource({"1, 30648, 2723", "5, 30649, 2724", "6, 30649, 2724", "7, 30550, 2733", "17, 30612, 2722"})
    void giver_shouldGiveTheItemAgain_butOnlyOne(int step, int giver, int item) {
        play.startQuest(player, NAME, step);

        play.talk(player, giver);
        play.talk(player, giver);

        assertThat(bag.content()).isEqualTo(Map.of(item, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(step);
    }
}
