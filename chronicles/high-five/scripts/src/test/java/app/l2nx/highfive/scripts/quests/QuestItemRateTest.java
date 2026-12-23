/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.Q00042_HelpTheUncle.Q00042_HelpTheUncle;
import app.l2nx.highfive.scripts.quests.Q00223_TestOfTheChampion.Q00223_TestOfTheChampion;
import app.l2nx.highfive.scripts.quests.Q00224_TestOfSagittarius.Q00224_TestOfSagittarius;
import app.l2nx.highfive.scripts.quests.Q00225_TestOfTheSearcher.Q00225_TestOfTheSearcher;
import app.l2nx.highfive.scripts.quests.Q00330_AdeptOfTaste.Q00330_AdeptOfTaste;
import app.l2nx.highfive.scripts.quests.Q00413_PathOfTheShillienOracle.Q00413_PathOfTheShillienOracle;
import app.l2nx.highfive.scripts.quests.Q00415_PathOfTheOrcMonk.Q00415_PathOfTheOrcMonk;
import app.l2nx.highfive.scripts.quests.Q00637_ThroughOnceMore.Q00637_ThroughOnceMore;
import app.l2nx.highfive.scripts.quests.Q10273_GoodDayToFly.Q10273_GoodDayToFly;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

/** With a rate the trophies come several at a time, and their count may pass the number the quest asks for. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class QuestItemRateTest {
    private static final int MAP_PIECE = 7548;
    private static final int MAP = 7549;
    private static final int HUNTERS_1ST_RUNE = 3298;
    private static final int ANT_GUARD = 20086;
    private static final int NECRO_HEART = 8066;
    private static final int LEATHER_POUCH_4TH = 1607;
    private static final int LEATHER_POUCH_4TH_FULL = 1608;
    private static final int MARK_OF_FLIGHT = 13856;
    private static final int IRON_ROSE_RING = 3279;
    private static final int BLOODY_AXE_HEAD = 3290;
    private static final int BLOODY_AXE_ELITE = 20780;
    private static final int JAXS_DIARY = 2800;
    private static final int TORN_MAP_PIECE = 2801;
    private static final int SOLTS_MAP = 2803;
    private static final int ROAD_SCAVENGER = 20551;
    private static final int SIDRAS_LETTER = 1262;
    private static final int BLANK_SHEET = 1263;
    private static final int BLOODY_RUNE = 1264;
    private static final int DARK_SUCCUBUS = 20776;
    private static final int JONAS = 30469;
    private static final List<Integer> COOKS_LIST_AND_FIVE_INGREDIENTS = List.of(1420, 1424, 1429, 1433, 1437, 1441);
    private static final int[] POUCH_MONSTERS = {20014, 20017, 20024, 20359};

    private final float rate = RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER;
    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 80, 1_000);
    private final QuestState progress = mock(QuestState.class);
    private final Map<Integer, EtcItem> templates = new HashMap<>();
    private int step;
    private int memoState;

    @BeforeEach
    void startTheQuest() {
        when(player.getQuestState(anyString())).thenReturn(progress);
        when(progress.isStarted()).thenReturn(true);
        when(progress.isCond(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) == step);
        when(progress.isMemoState(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) == memoState);
        doAnswer(call -> step = call.getArgument(0)).when(progress).setCond(anyInt(), anyBoolean());
        doAnswer(call -> memoState = call.getArgument(0)).when(progress).setMemoState(anyInt());
    }

    @AfterEach
    void close() {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = rate;
        items.close();
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void helpTheUncle_shouldGoOn_onceTheMapPiecesAreEnough(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        questItems(MAP_PIECE, MAP);
        final Quest quest = mock(Q00042_HelpTheUncle.class, CALLS_REAL_METHODS);
        step = 2;

        final int kills = killUntil(quest, 0, 3, 30);
        final String page =
                WorldLoopExtension.callInPass(() -> quest.onEvent("30828-06.html", mock(Npc.class), player));

        assertThat(kills).isEqualTo(Math.ceilDiv(30, multiplier));
        assertThat(page).isEqualTo("30828-06.html");
        assertThat(step).isEqualTo(4);
        assertThat(count(MAP)).as("maps the trader gives").isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void testOfSagittarius_shouldGoOn_onceTheRunesAreEnough(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        questItems(HUNTERS_1ST_RUNE);
        final Quest quest = mock(Q00224_TestOfSagittarius.class, CALLS_REAL_METHODS);
        step = 3;
        memoState = 3;

        final int kills = killUntil(quest, ANT_GUARD, 4, 10);

        assertThat(kills).isEqualTo(Math.ceilDiv(10, multiplier));
        assertThat(memoState).isEqualTo(4);
    }

    /** One heart a kill, not from each. */
    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void throughOnceMore_shouldGoOn_onceTheHeartsAreEnough(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        questItems(NECRO_HEART);
        when(progress.getState()).thenReturn(State.STARTED);
        step = 1;

        killUntil(mock(Q00637_ThroughOnceMore.class, CALLS_REAL_METHODS), 0, 2, 200);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void pathOfTheOrcMonk_shouldFillThePouch_withTheTrophiesOfFourKinds(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        questItems(LEATHER_POUCH_4TH, LEATHER_POUCH_4TH_FULL, 1609, 1610, 1611, 1612);
        hold(LEATHER_POUCH_4TH);
        final Quest quest = mock(Q00415_PathOfTheOrcMonk.class, CALLS_REAL_METHODS);
        step = 11;

        // Each kind until it gives no more, then the next one, and once more around.
        for (int kill = 0; (kill < 32) && (step != 12); kill++) {
            kill(quest, POUCH_MONSTERS[(kill / 4) % POUCH_MONSTERS.length]);
        }

        assertThat(step).isEqualTo(12);
        assertThat(count(LEATHER_POUCH_4TH_FULL)).as("full pouches").isEqualTo(1);
    }

    /** Each sheet a talk gives makes one kill count. */
    @ParameterizedTest
    @ValueSource(ints = {1, 3, 5})
    void pathOfTheShillienOracle_shouldGetFiveSheets_andGoOnWithTheLast(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        questItems(SIDRAS_LETTER, BLANK_SHEET, BLOODY_RUNE);
        hold(SIDRAS_LETTER);
        final Quest quest = mock(Q00413_PathOfTheShillienOracle.class, CALLS_REAL_METHODS);

        WorldLoopExtension.callInPass(() -> quest.onEvent("30377-02.html", mock(Npc.class), player));
        assertThat(count(BLANK_SHEET)).isEqualTo(5);

        assertThat(killUntil(quest, DARK_SUCCUBUS, 3, 5)).isEqualTo(5);
        assertThat(count(BLOODY_RUNE)).isEqualTo(5L * multiplier);
    }

    /** The cook counts the dishes, and he has given one. */
    @ParameterizedTest
    @ValueSource(ints = {1, 3, 5})
    void adeptOfTaste_shouldGoOnWithOneDish(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        questItems(IntStream.rangeClosed(1420, 1457).toArray());
        COOKS_LIST_AND_FIVE_INGREDIENTS.forEach(this::hold);
        final Npc cook = mock(Npc.class);
        when(cook.getId()).thenReturn(JONAS);
        final Quest quest = mock(Q00330_AdeptOfTaste.class, CALLS_REAL_METHODS);

        final List<String> pages;
        try (MockedStatic<HtmCache> cache = mockStatic(HtmCache.class)) {
            cache.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
            pages = WorldLoopExtension.callInPass(
                    () -> List.of(quest.onTalk(cook, player), quest.onTalk(cook, player)));
        }

        assertThat(IntStream.rangeClosed(1442, 1446).mapToLong(this::count).sum())
                .as("dishes")
                .isEqualTo(1);
        assertThat(pages.getLast()).isEqualTo("30469-06.html");
    }

    private void hold(int id) {
        WorldLoopExtension.runInPass(() -> items.hold(player.getInventory(), templates.get(id), 1));
    }

    private long count(int id) {
        return WorldLoopExtension.<Long>callInPass(() -> player.getInventory().getInventoryItemCount(id, -1));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void goodDayToFly_shouldGoOn_onceTheMarksAreEnough(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        questItems(MARK_OF_FLIGHT);
        step = 1;

        assertThat(killUntil(mock(Q10273_GoodDayToFly.class, CALLS_REAL_METHODS), 0, 2, 5))
                .isEqualTo(Math.ceilDiv(5, multiplier));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void testOfTheChampion_shouldGoOn_onceTheHeadsAreEnough(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        questItems(IRON_ROSE_RING, BLOODY_AXE_HEAD);
        hold(IRON_ROSE_RING);

        assertThat(killUntil(mock(Q00223_TestOfTheChampion.class, CALLS_REAL_METHODS), BLOODY_AXE_ELITE, 3, 10))
                .isEqualTo(Math.ceilDiv(10, multiplier));
    }

    /** Three pieces and one kill more. */
    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void testOfTheSearcher_shouldPieceTheMapTogether(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        questItems(JAXS_DIARY, TORN_MAP_PIECE, SOLTS_MAP);
        hold(JAXS_DIARY);
        final Quest quest = mock(Q00225_TestOfTheSearcher.class, CALLS_REAL_METHODS);

        for (int i = 0; i < 4; i++) {
            kill(quest, ROAD_SCAVENGER);
        }

        assertThat(count(SOLTS_MAP)).isEqualTo(1);
    }

    private void questItems(int... ids) {
        for (int id : ids) {
            templates.put(id, items.template(id, "is_stackable", true, "is_questitem", true));
        }
    }

    private int killUntil(Quest quest, int npcId, int nextStep, int mostKills) {
        int kills = 0;
        while ((step != nextStep) && (kills < mostKills)) {
            kill(quest, npcId);
            kills++;
        }
        assertThat(step).as("the step after %d kills", kills).isEqualTo(nextStep);
        return kills;
    }

    private void kill(Quest quest, int npcId) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(npcId);
        when(npc.isScriptValue(1)).thenReturn(true);
        WorldLoopExtension.runInPass(() -> quest.onKill(npc, player, false));
    }
}
