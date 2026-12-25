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

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.config.RatesSettings;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.Q00503_PursuitOfClanAmbition.Q00503_PursuitOfClanAmbition;
import app.l2nx.highfive.util.LocationUtil;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
@ResourceLock("GameSettings.RATES")
class QuestConditionTest {
    private final ChangedSetting<RatesSettings> rateSettings = ChangedSetting.of(GameSettings.RATES, new String[0]);
    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 80, 1_000_000);
    private final QuestProgress progress = QuestProgress.of(player);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final MockedStatic<Quest> quests = mockStatic(Quest.class, CALLS_REAL_METHODS);

    @BeforeEach
    void setUp() {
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
        rateSettings.close();
    }

    private static Npc npc(int id) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(id);
        return npc;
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
}
