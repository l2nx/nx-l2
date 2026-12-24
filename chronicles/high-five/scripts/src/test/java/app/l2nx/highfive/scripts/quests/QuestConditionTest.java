/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.Q00033_MakeAPairOfDressShoes.Q00033_MakeAPairOfDressShoes;
import app.l2nx.highfive.scripts.quests.Q00225_TestOfTheSearcher.Q00225_TestOfTheSearcher;
import app.l2nx.highfive.scripts.quests.Q00457_LostAndFound.Q00457_LostAndFound;
import app.l2nx.highfive.scripts.quests.Q00503_PursuitOfClanAmbition.Q00503_PursuitOfClanAmbition;
import app.l2nx.highfive.scripts.quests.Q10275_ContainingTheAttributePower.Q10275_ContainingTheAttributePower;
import app.l2nx.highfive.scripts.quests.Q10289_FadeToBlack.Q10289_FadeToBlack;
import app.l2nx.highfive.util.LocationUtil;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

/** Steps that asked for the wrong stage of their quest, or for the wrong thing. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("RatesConfig")
class QuestConditionTest {
    private final float rate = RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER;
    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 80, 1_000_000);
    private final QuestProgress progress = QuestProgress.of(player);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final MockedStatic<Quest> quests = mockStatic(Quest.class, CALLS_REAL_METHODS);

    @BeforeEach
    void setUp() {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = 1;
        statics.add(quests);
        final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
        statics.add(pages);
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        final MockedStatic<LocationUtil> places = mockStatic(LocationUtil.class);
        statics.add(places);
        places.when(() -> LocationUtil.checkIfInRange(anyInt(), any(), any(), anyBoolean()))
                .thenReturn(true);
        quests.when(() -> Quest.getRandom(100)).thenReturn(0);
        quests.when(() -> Quest.addSpawn(anyInt(), any())).thenReturn(null);
    }

    @AfterEach
    void close() {
        statics.forEach(MockedStatic::close);
        items.close();
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = rate;
    }

    private void hold(int itemId, long count) {
        WorldLoopExtension.runInPass(
                () -> items.hold(player.getInventory(), items.template(itemId, "is_stackable", true), count));
    }

    private long count(int itemId) {
        return WorldLoopExtension.<Long>callInPass(() -> player.getInventory().getInventoryItemCount(itemId, -1));
    }

    private static Npc npc(int id) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(id);
        return npc;
    }

    @Test
    void dressShoes_shouldTakeTheWholeThread() {
        final int leather = 1_882;
        final int thread = 1_868;
        hold(leather, 200);
        hold(thread, 600);
        hold(Inventory.ADENA_ID, 500_000);
        when(player.getAdena()).thenReturn(500_000L);

        final Quest quest = mock(Q00033_MakeAPairOfDressShoes.class, CALLS_REAL_METHODS);
        WorldLoopExtension.runInPass(() -> quest.onEvent("30838-09.html", null, player));

        assertThat(List.of(count(leather), count(thread))).containsExactly(0L, 0L);
        assertThat(progress.step()).isEqualTo(4);
    }

    @ParameterizedTest(name = "the kill after {0} totems leads to step {1}")
    @CsvSource({"8, 3", "9, 4"})
    void searcher_shouldGoOn_withTheTenthTotem(int held, int step) {
        final int totem = 2_787;
        hold(2_786, 1);
        hold(totem, held);
        progress.set("cond", 3);

        final Quest quest = mock(Q00225_TestOfTheSearcher.class, CALLS_REAL_METHODS);
        WorldLoopExtension.runInPass(() -> quest.onKill(npc(20_781), player, false));

        assertThat(count(totem)).isEqualTo(held + 1);
        assertThat(progress.step()).isEqualTo(step);
    }

    @ParameterizedTest(name = "completed {0}, may be done again {1}")
    @CsvSource({"false, false, 1", "true, false, 0", "true, true, 1"})
    void gumiel_shouldComeToWhoMayTakeTheQuest(boolean completed, boolean again, int spawns) {
        final QuestState state = player.getQuestState("any");
        when(state.isCompleted()).thenReturn(completed);
        when(state.isNowAvailable()).thenReturn(again);
        when(player.getLevel()).thenReturn(85);

        final Quest quest = mock(Q00457_LostAndFound.class, CALLS_REAL_METHODS);
        WorldLoopExtension.runInPass(() -> quest.onKill(npc(22_789), player, false));

        quests.verify(() -> Quest.addSpawn(eq(32_759), any()), times(spawns));
    }

    @ParameterizedTest(name = "stage {0}: {1}")
    @CsvSource({"1999, false", "2000, true", "2999, true", "3000, false"})
    void clanAmbition_shouldCollectEggs_onlyInTheStageOfTheEggs(int stage, boolean collects) {
        final int drake = 20_137;
        leadTheClan(stage);
        quests.when(() -> Quest.giveItemRandomly(any(), anyInt(), anyLong(), anyLong(), anyDouble(), anyBoolean()))
                .thenReturn(false);

        final Quest quest = mock(Q00503_PursuitOfClanAmbition.class, CALLS_REAL_METHODS);
        WorldLoopExtension.runInPass(() -> quest.onKill(npc(drake), player, false));

        quests.verify(
                () -> Quest.giveItemRandomly(any(), eq(3_841), anyLong(), anyLong(), anyDouble(), anyBoolean()),
                collects ? times(1) : never());
    }

    @ParameterizedTest(name = "stage {0} becomes {1}")
    @CsvSource({"5000, 5000", "8499, 8499", "8500, 8501", "8511, 8511"})
    void clanAmbition_shouldCountGraveGuards_onlyInTheStageOfTheGraves(int stage, int after) {
        final int graveGuard = 20_668;
        leadTheClan(stage);

        final Quest quest = mock(Q00503_PursuitOfClanAmbition.class, CALLS_REAL_METHODS);
        WorldLoopExtension.runInPass(() -> quest.onKill(npc(graveGuard), player, false));

        assertThat(progress.memoState()).isEqualTo(after);
    }

    private void leadTheClan(int stage) {
        final Clan clan = mock(Clan.class);
        when(clan.getLeaderPlayer()).thenReturn(player);
        when(player.getClan()).thenReturn(clan);
        progress.set("memoState", stage);
    }

    @ParameterizedTest(name = "step {0}: {1} pieces of water")
    @CsvSource({"2, 0", "3, 1", "5, 1", "8, 0"})
    void attributePower_shouldDropWater_onlyInItsSteps(int step, int pieces) {
        final int water = 13_861;
        items.template(water, "is_stackable", true);
        progress.set("cond", step);
        quests.when(() -> Quest.getItemEquipped(any(), anyInt())).thenReturn(13_845);

        final Quest quest = mock(Q10275_ContainingTheAttributePower.class, CALLS_REAL_METHODS);
        WorldLoopExtension.runInPass(() -> quest.onKill(npc(27_380), player, false));

        assertThat(count(water)).isEqualTo(pieces);
    }

    @ParameterizedTest(name = "choice {0}: recipe {1}")
    @CsvSource({"23, 15787", "24, 15788", "25, 15789"})
    void fadeToBlack_shouldGiveTheRecipeOfTheChoice(String choice, int recipe) {
        hold(15_527, 1);
        progress.set("cond", 3);
        quests.when(() -> Quest.rewardItems(any(), anyInt(), anyLong())).thenAnswer(_ -> null);
        quests.when(() -> Quest.addExpAndSp(any(), anyLong(), anyInt())).thenAnswer(_ -> null);

        final Quest quest = mock(Q10289_FadeToBlack.class, CALLS_REAL_METHODS);
        WorldLoopExtension.runInPass(() -> quest.onEvent(choice, null, player));

        quests.verify(() -> Quest.rewardItems(player, recipe, 1));
    }
}
