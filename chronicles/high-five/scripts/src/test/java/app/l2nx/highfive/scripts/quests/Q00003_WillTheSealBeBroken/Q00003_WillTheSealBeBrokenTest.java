/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00003_WillTheSealBeBroken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.Race;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00003_WillTheSealBeBrokenTest {
    private static final String NAME = "Q00003_WillTheSealBeBroken";
    private static final int TALLOTH = 30141;
    private static final int OMEN_BEAST = 20031;
    private static final int STINK_ZOMBIE = 20046;
    private static final int LESSER_SUCCUBUS = 20048;
    private static final int OMEN_BEAST_EYE = 1081;
    private static final int TAINT_STONE = 1082;
    private static final int SUCCUBUS_BLOOD = 1083;
    private static final int ENCHANT = 956;

    private final Bag items = spy(new Bag());
    private final Quests quests = new Quests();
    private ScriptPlay play;
    private Player player;

    @BeforeEach
    void setUp() {
        play = new ScriptPlay(new Q00003_WillTheSealBeBroken(quests, items));
        player = player(Race.DARK_ELF, 16);
    }

    @AfterEach
    void tearDown() {
        play.close();
    }

    @Test
    void talk_shouldOfferTheQuest_whenThePlayerMeetsTheRequirements() {
        play.talk(player, TALLOTH);

        assertThat(play.pagesOf(player)).containsExactly("30141-02.htm");
    }

    @Test
    void start_shouldBeRefused_whenThePlayerIsNoDarkElf() {
        final Player elf = player(Race.ELF, 16);

        play.talk(elf, TALLOTH);
        play.click(elf, TALLOTH, "30141-03.htm");

        assertThat(play.pagesOf(elf)).containsExactly("30141-00.htm", "30141-00.htm");
        assertThat(isInTheLog(elf)).isFalse();
    }

    @Test
    void start_shouldBeRefused_whenTheLevelIsTooLow() {
        final Player novice = player(Race.DARK_ELF, 15);

        play.talk(novice, TALLOTH);
        play.click(novice, TALLOTH, "30141-03.htm");

        assertThat(play.pagesOf(novice)).containsExactly("30141-01.html", "30141-01.html");
        assertThat(isInTheLog(novice)).isFalse();
    }

    @Test
    void accept_shouldStartTheQuest() {
        start();

        assertThat(play.pagesOf(player)).containsExactly("30141-03.htm");
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
    }

    @Test
    void kill_shouldGiveItsItemOnce() {
        start();

        play.kill(player, OMEN_BEAST);
        play.kill(player, OMEN_BEAST);

        verify(items).giveQuestItem(player, OMEN_BEAST_EYE, 1);
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
    }

    @Test
    void kill_shouldGiveNothing_whenTheQuestIsNotStarted() {
        play.kill(player, OMEN_BEAST);

        verify(items, never()).giveQuestItem(any(), anyInt(), anyLong());
    }

    @Test
    void kill_shouldAdvanceTheQuest_withTheThirdItem() {
        start();

        collectAll();

        assertThat(items.content()).containsOnlyKeys(OMEN_BEAST_EYE, TAINT_STONE, SUCCUBUS_BLOOD);
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
    }

    @Test
    void talk_shouldRewardAndFinish_whenAllIsCollected() {
        start();
        collectAll();

        play.talk(player, TALLOTH);

        verify(items).give(player, ENCHANT, 1);
        verify(player.getInventory()).planTake(eq(OMEN_BEAST_EYE), eq(-1L), eq(true), any());
        verify(player.getInventory()).planTake(eq(TAINT_STONE), eq(-1L), eq(true), any());
        verify(player.getInventory()).planTake(eq(SUCCUBUS_BLOOD), eq(-1L), eq(true), any());
        assertThat(isCompleted()).isTrue();
        assertThat(play.pagesOf(player)).last().isEqualTo("30141-06.html");
    }

    @Test
    void link_shouldOpenItsPage_onlyWhileCollecting() {
        play.click(player, TALLOTH, "30141-05.html");
        start();
        play.click(player, TALLOTH, "30141-05.html");
        collectAll();
        play.click(player, TALLOTH, "30141-05.html");

        assertThat(play.pagesOf(player)).containsExactly("30141-03.htm", "30141-05.html");
    }

    private Player player(Race race, int level) {
        final Player created = play.player();
        when(created.getRace()).thenReturn(race);
        when(created.getLevel()).thenReturn(level);
        return created;
    }

    private void start() {
        play.click(player, TALLOTH, "30141-03.htm");
    }

    private void collectAll() {
        play.kill(player, OMEN_BEAST);
        play.kill(player, STINK_ZOMBIE);
        play.kill(player, LESSER_SUCCUBUS);
    }

    private boolean isCompleted() {
        return WorldLoopExtension.callInPass(() -> quests.byName(player, NAME).isCompleted());
    }

    private boolean isInTheLog(Player player) {
        return WorldLoopExtension.callInPass(() -> quests.byName(player, NAME).isInTheLog());
    }
}
