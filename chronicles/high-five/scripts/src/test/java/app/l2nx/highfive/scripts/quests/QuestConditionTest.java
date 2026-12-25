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
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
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
import app.l2nx.highfive.scripts.quests.Q00501_ProofOfClanAlliance.Q00501_ProofOfClanAlliance;
import app.l2nx.highfive.scripts.quests.Q00503_PursuitOfClanAmbition.Q00503_PursuitOfClanAmbition;
import app.l2nx.highfive.util.LocationUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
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

    @ParameterizedTest(name = "{0} at the stage {1}")
    @CsvSource({
        "30645-03.html, 1000",
        "30764-03.html, 4000",
        "30868-04.html, 7000",
        "30868-10.html, 8700",
        "30760-22.html, 9000"
    })
    void clanAmbition_shouldAnswerALinkOfTheLeader_onlyAtItsStage(String link, int stage) {
        final Quest quest = mock(Q00503_PursuitOfClanAmbition.class, CALLS_REAL_METHODS);
        final Npc npc = npc(1);
        when(player.isClanLeader()).thenReturn(true);

        leadTheClan(stage - 500);
        assertThat(WorldLoopExtension.<String>callInPass(() -> quest.onEvent(link, npc, player)))
                .isNull();
        assertThat(progress.memoState()).isEqualTo(stage - 500);

        leadTheClan(stage);
        assertThat(WorldLoopExtension.<String>callInPass(() -> quest.onEvent(link, npc, player)))
                .isEqualTo(link);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"30761-02.html, 2100, 30761-03.html", "30762-02.html, 2110, 30762-03.html"})
    void clanAmbition_shouldCallTheWyrmsOnce_whileTheCorpseLies(String link, int stage, String page) {
        final Quest quest = mock(Q00503_PursuitOfClanAmbition.class, CALLS_REAL_METHODS);
        doNothing().when(quest).startQuestTimer(any(), anyLong(), any(), any());
        final Npc corpse = npc(30_761);
        final int[] value = new int[1];
        when(corpse.isScriptValue(1)).thenAnswer(_ -> value[0] == 1);
        doAnswer(call -> value[0] = call.getArgument(0)).when(corpse).setScriptValue(anyInt());
        quests.when(() -> Quest.addAttackDesire(any(), any(), anyInt())).thenAnswer(_ -> null);
        final List<Integer> wyrms = new ArrayList<>();
        quests.when(() -> Quest.addSpawn(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyBoolean(), anyLong()))
                .thenAnswer(call -> {
                    wyrms.add(call.getArgument(0));
                    return null;
                });
        leadTheClan(stage);

        assertThat(WorldLoopExtension.<String>callInPass(() -> quest.onEvent(link, corpse, player)))
                .isEqualTo(page);
        assertThat(WorldLoopExtension.<String>callInPass(() -> quest.onEvent(link, corpse, player)))
                .isNull();
        assertThat(wyrms).hasSize(2);
    }

    /** The boxes of the last game still stand, so none is put out here. */
    @Test
    void clanAlliance_shouldBeginAnotherGame_onlyWhenItIsPaid() {
        final Quest quest = mock(Q00501_ProofOfClanAlliance.class, CALLS_REAL_METHODS);
        final Npc athrea = npc(30_758);
        final Function<String, String> click =
                link -> WorldLoopExtension.callInPass(() -> quest.onEvent(link, athrea, player));
        when(player.getAdena()).thenReturn(10_000L);
        quests.when(() -> Quest.takeItems(any(), eq(57), anyLong())).thenReturn(true);
        quests.when(() -> Quest.addSpawn(any(), anyInt(), any(), anyBoolean(), anyLong()))
                .thenAnswer(_ -> npc(27_173));
        leadTheClan(4);
        progress.set("flag", 1);

        assertThat(click.apply("30758-03.html")).isNull();
        assertThat(click.apply("30758-07.html")).isEqualTo("30758-07.html");
        assertThat(click.apply("30758-07.html")).isEqualTo("30758-07.html");
        quests.verify(() -> Quest.takeItems(player, 57, 10_000));
        when(athrea.getSummonedNpcCount()).thenReturn(4);
        assertThat(click.apply("30758-03.html")).isEqualTo("30758-03a.html");

        leadTheClan(5);
        assertThat(click.apply("30758-03.html")).isNull();
        assertThat(progress.memoState()).isEqualTo(5);
    }

    private void leadTheClan(int stage) {
        final Clan clan = mock(Clan.class);
        when(clan.getLeaderPlayer()).thenReturn(player);
        when(player.getClan()).thenReturn(clan);
        progress.set("memoState", stage);
    }
}
