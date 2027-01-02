/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00458_PerfectForm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.intThat;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestCounter;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00458_PerfectFormTest {
    private static final String NAME = "Q00458_PerfectForm";
    private static final int KELLEYIA = 32768;
    private static final int GOLDEN_SPICE_CRATE = 15482;
    private static final int CRYSTAL_SPICE_CRATE = 15483;

    private final Bag bag = spy(new Bag());
    private final Quests quests = new Quests();
    private final ScriptPlay play = new ScriptPlay(new Q00458_PerfectForm(quests, bag));

    @AfterEach
    void close() {
        play.close();
    }

    @ParameterizedTest(name = "without the kills of {0} the challenge goes on")
    @ValueSource(ints = {18878, 18885, 18892, 18899})
    void challenge_shouldEnd_withTenOfEveryKind(int missing) {
        final Player player = hunter();

        IntStream.of(18878, 18885, 18892, 18899)
                .filter(beast -> beast != missing)
                .forEach(beast -> kill(player, beast, false, 0, 10));
        kill(player, missing, false, 0, 9);
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);

        // The second form of the beast counts as the same kind.
        kill(player, missing + 1, false, 0, 1);

        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
    }

    @Test
    void overhits_shouldBeCounted_critical_andInARow() {
        final Player player = hunter();

        // Critical from a fifth of the health beyond the death.
        kill(player, 18878, true, 200, 3);
        kill(player, 18878, true, 199, 2);
        assertThat(count(player, "overhitsTotal")).isEqualTo(5);
        assertThat(count(player, "overhitsCritical")).isEqualTo(3);
        assertThat(count(player, "overhitsConsecutive")).isEqualTo(5);

        kill(player, 18878, false, 0, 1);
        kill(player, 18878, true, 0, 1);

        assertThat(count(player, "overhitsTotal")).isEqualTo(6);
        assertThat(count(player, "overhitsConsecutive")).isEqualTo(1);
    }

    @Test
    void kill_shouldNotCount_beyondTheTenthOfItsKind() {
        final Player player = hunter();

        kill(player, 18878, true, 0, 12);

        assertThat(count(player, "18879")).isEqualTo(10);
        assertThat(count(player, "overhitsTotal")).isEqualTo(10);
    }

    @ParameterizedTest(name = "{0} {1} opens {2}")
    @CsvSource({
        "overhitsTotal, 35, results1, 32768-14a.html",
        "overhitsTotal, 34, results1, 32768-14b.html",
        "overhitsTotal, 10, results1, 32768-14b.html",
        "overhitsTotal, 9, results1, 32768-14c.html",
        "overhitsCritical, 30, results2, 32768-15a.html",
        "overhitsCritical, 29, results2, 32768-15b.html",
        "overhitsCritical, 5, results2, 32768-15b.html",
        "overhitsCritical, 4, results2, 32768-15c.html",
        "overhitsConsecutive, 20, results3, 32768-16a.html",
        "overhitsConsecutive, 19, results3, 32768-16b.html",
        "overhitsConsecutive, 7, results3, 32768-16b.html",
        "overhitsConsecutive, 6, results3, 32768-16c.html"
    })
    void kelleyia_shouldJudge(String counter, int value, String link, String page) {
        play.write(page, page + " %number%");
        final Player player = judged(counter, value);

        play.click(player, KELLEYIA, link);

        assertThat(play.pagesOf(player)).containsExactly(page + " " + value);
    }

    @ParameterizedTest(name = "{0} in a row pay {3} of an item from {1}")
    @CsvSource({"20, 10373, 10381, 1", "19, 10397, 10405, 5", "7, 10397, 10405, 5", "6, 10397, 10405, 2"})
    void kelleyia_shouldPayOnce(int inARow, int firstId, int lastId, long count) {
        final Player player = judged("overhitsConsecutive", inARow);
        doNothing().when(bag).reward(any(), anyInt(), anyLong());

        play.click(player, KELLEYIA, "32768-17.html");
        play.click(player, KELLEYIA, "32768-17.html");
        play.talk(player, KELLEYIA);

        verify(bag, times(1)).reward(eq(player), intThat(id -> id >= firstId && id <= lastId), eq(count));
        assertThat(bag.count(player, GOLDEN_SPICE_CRATE)).isEqualTo(inARow < 7 ? 10 : 0);
        assertThat(bag.count(player, CRYSTAL_SPICE_CRATE)).isEqualTo(inARow < 7 ? 10 : 0);
        assertThat(play.pagesOf(player)).containsExactly("32768-17.html", "32768-18.htm");
    }

    @Test
    void kelleyia_shouldNotPay_beforeTheChallengeIsComplete() {
        final Player player = hunter();

        play.click(player, KELLEYIA, "32768-17.html");

        verify(bag, never()).reward(any(), anyInt(), anyLong());
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
    }

    @Test
    void kelleyia_shouldOffer_fromTheLevelOn_andAskToGoOn() {
        final Player low = player(81);
        final Player high = player(82);

        play.talk(low, KELLEYIA);
        play.talk(high, KELLEYIA);
        for (String page : new String[] {
            "32768-02.html",
            "32768-03.html",
            "32768-04.html",
            "32768-05.html",
            "32768-06.htm",
            "32768-07.htm",
            "32768-08.htm",
            "32768-09.htm",
            "32768-10.htm"
        }) {
            play.click(high, KELLEYIA, page);
        }
        play.talk(high, KELLEYIA);
        kill(high, 18878, false, 0, 1);
        play.talk(high, KELLEYIA);

        assertThat(play.pagesOf(low)).containsExactly("32768-00.htm");
        assertThat(play.pagesOf(high))
                .hasSize(12)
                .startsWith("32768-01.htm", "32768-02.html")
                .endsWith("32768-10.htm", "32768-11.html", "32768-12.html");
    }

    private void kill(Player player, int beastId, boolean overhit, double damage, int times) {
        final Attackable beast = play.npc(beastId);
        when(beast.isOverhit()).thenReturn(overhit);
        when(beast.getMaxHp()).thenReturn(1_000);
        when(beast.getOverhitDamage()).thenReturn(damage);
        for (int kill = 0; kill < times; kill++) {
            play.kill(player, beast);
        }
    }

    private Player hunter() {
        final Player player = player(82);
        play.startQuest(player, NAME, 1);
        return player;
    }

    private Player judged(String counter, int value) {
        final Player player = player(82);
        play.startQuest(player, NAME, 2);
        WorldLoopExtension.runInPass(() -> quests.byName(player, NAME).set(QuestCounter.named(counter), value));
        return player;
    }

    private int count(Player player, String counter) {
        return WorldLoopExtension.callInPass(() -> quests.byName(player, NAME).get(QuestCounter.named(counter)));
    }

    private Player player(int level) {
        final Player player = play.player();
        when(player.getLevel()).thenReturn(level);
        return player;
    }
}
