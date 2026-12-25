/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.village_master.ClassTransfer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PlayerClass;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.Items.Exchanged;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestProgress;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.quests.Q00063_PathOfTheWarder.Q00063_PathOfTheWarder;
import app.l2nx.highfive.subclass.ClassTransfers;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClassTransferTest {
    private static final int DRIKUS = 30_505;
    private static final int KARIA = 30_681;
    private static final int YENICHE = 32_193;
    private static final int MARK_OF_RAIDER = 1_592;
    private static final int MARK_OF_CHALLENGER = 2_627;
    private static final int MARK_OF_GLORY = 3_203;
    private static final int MARK_OF_CHAMPION = 3_276;
    private static final int STEELRAZOR_EVALUATION = 9_772;
    private static final int COUPON_D = 8_869;
    private static final int COUPON_C = 8_870;

    private final Quests quests = mock(Quests.class);
    private final Bag bag = new Bag();
    private Items items = bag;

    @ParameterizedTest(name = "level {0}, {1} marks: {2}")
    @CsvSource({"19, 1, 30505-11.htm", "19, 0, 30505-12.htm", "20, 0, 30505-13.htm"})
    void master_shouldSayWhatIsMissing_andTakeNothing(int level, int marks, String page) {
        if (marks > 0) {
            bag.with(MARK_OF_RAIDER, marks);
        }
        final Map<Integer, Long> before = bag.content();

        assertThat(ask(DRIKUS, PlayerClass.ORC_FIGHTER, level, PlayerClass.ORC_RAIDER))
                .isEqualTo(new Outcome(List.of(page), false));
        assertThat(bag.content()).isEqualTo(before);
    }

    @Test
    void master_shouldTakeAllMarks_andGiveCouponsOnce() {
        bag.with(MARK_OF_RAIDER, 3);

        assertThat(ask(DRIKUS, PlayerClass.ORC_FIGHTER, 20, PlayerClass.ORC_RAIDER))
                .isEqualTo(new Outcome(List.of("30505-14.htm"), true));
        assertThat(bag.content()).isEqualTo(Map.of(COUPON_D, 15L));
    }

    @Test
    void secondTransfer_shouldAskForEveryMark() {
        bag.with(MARK_OF_CHALLENGER, 1).with(MARK_OF_GLORY, 1);

        assertThat(ask(KARIA, PlayerClass.ORC_RAIDER, 40, PlayerClass.DESTROYER))
                .isEqualTo(new Outcome(List.of("30513-23.htm"), false));

        bag.with(MARK_OF_CHAMPION, 1);

        assertThat(ask(KARIA, PlayerClass.ORC_RAIDER, 40, PlayerClass.DESTROYER))
                .isEqualTo(new Outcome(List.of("30513-22.htm"), true));
        assertThat(bag.content()).isEqualTo(Map.of(COUPON_C, 15L));
    }

    /** The page was opened before the transfer, or by a character that has changed its class since. */
    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "ORC_RAIDER, 30505-09.htm",
        "DESTROYER, 30505-10.htm",
        "TITAN, no-more-transfers.htm",
        "ORC_MAGE, 30505-06.htm"
    })
    void oldPage_shouldTransferNobodyElse(PlayerClass played, String page) {
        bag.with(MARK_OF_RAIDER, 1);

        assertThat(ask(DRIKUS, played, 85, PlayerClass.ORC_RAIDER)).isEqualTo(new Outcome(List.of(page), false));
        assertThat(bag.content()).isEqualTo(Map.of(MARK_OF_RAIDER, 1L));
    }

    @Test
    void fullBag_shouldKeepTheClass() {
        items = mock(Items.class);
        when(items.has(any(), eq(MARK_OF_RAIDER))).thenReturn(true);
        when(items.count(any(), eq(MARK_OF_RAIDER))).thenReturn(1L);
        when(items.exchange(any(), anyList(), anyList())).thenReturn(Exchanged.REFUSED);

        assertThat(ask(DRIKUS, PlayerClass.ORC_FIGHTER, 20, PlayerClass.ORC_RAIDER))
                .isEqualTo(new Outcome(List.of(), false));
    }

    @ParameterizedTest(name = "quest done: {0}, items {1}: {2}")
    @CsvSource({"false, 1, 32191-19.htm, false", "true, 0, 32191-20.htm, true", "true, 1, 32191-20.htm, true"})
    void kamael_shouldBeAskedForTheQuest_notForItsItem(boolean done, int held, String page, boolean transferred) {
        final QuestProgress progress = mock(QuestProgress.class);
        when(progress.isCompleted()).thenReturn(done);
        when(quests.of(any(), any())).thenAnswer(call -> {
            assertThat(call.<Class<?>>getArgument(1)).isEqualTo(Q00063_PathOfTheWarder.class);
            return progress;
        });
        if (held > 0) {
            bag.with(STEELRAZOR_EVALUATION, held);
        }

        assertThat(ask(YENICHE, PlayerClass.FEMALE_SOLDIER, 20, PlayerClass.WARDER))
                .isEqualTo(new Outcome(List.of(page), transferred));
        assertThat(bag.content()).isEqualTo(transferred ? Map.of(COUPON_D, 15L) : Map.of(STEELRAZOR_EVALUATION, 1L));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource({
        "30681, ORC_MONK, 30513-06.htm",
        "30681, ORC_MAGE, 30513-17.htm",
        "30681, DOMINATOR, no-more-transfers.htm",
        "30681, DUELIST, 30513-18.htm",
        "30677, DUELIST, 30512-07.htm",
        "32146, WARDER, 32145-04.htm",
        "32146, INSPECTOR, 32145-16.htm",
        "32146, FEMALE_SOULBREAKER, 32145-16.htm",
        "32146, TRICKSTER, 32145-04.htm",
        "32145, MALE_SOUL_HOUND, 32145-19.htm",
        "32145, INSPECTOR, 32145-17.htm"
    })
    void master_shouldGreetEachClassInItsWay(int master, PlayerClass played, String page) {
        try (ScriptPlay play = new ScriptPlay(new ClassTransfer(items, quests))) {
            final Player player = play.player();
            when(player.getPlayerClass()).thenReturn(played);

            play.talk(player, master);

            assertThat(play.pagesOf(player)).containsExactly(page);
        }
    }

    private record Outcome(List<String> pages, boolean transferred) {}

    private Outcome ask(int master, PlayerClass played, int level, PlayerClass wanted) {
        try (ScriptPlay play = new ScriptPlay(new ClassTransfer(items, quests));
                MockedStatic<ClassTransfers> transfers = mockStatic(ClassTransfers.class)) {
            final Player player = play.player();
            when(player.getPlayerClass()).thenReturn(played);
            when(player.getLevel()).thenReturn(level);
            final boolean[] transferred = new boolean[1];
            transfers
                    .when(() -> ClassTransfers.transfer(player, wanted.getId()))
                    .thenAnswer(_ -> transferred[0] = true);

            play.click(player, master, Integer.toString(wanted.getId()));

            if (!transferred[0]) {
                transfers.verify(() -> ClassTransfers.transfer(any(), anyInt()), never());
            }
            return new Outcome(play.pagesOf(player), transferred[0]);
        }
    }
}
