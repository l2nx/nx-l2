/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00129_PailakaDevilsLegacy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** What the adventurer behind Lematan pays. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00129_PailakaDevilsLegacyTest {
    private static final int ADVENTURER = 32511;
    private static final int ISLE = 7;
    private static final int BRACELET = 13295;
    private static final int SCROLL_OF_ESCAPE = 736;

    private final HeldItems items = new HeldItems();
    private final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
    private final MockedStatic<SkillData> skills = mockStatic(SkillData.class);
    private final MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
    private final Q00129_PailakaDevilsLegacy quest = mock(Q00129_PailakaDevilsLegacy.class, CALLS_REAL_METHODS);
    private final Npc adventurer = mock(Npc.class);
    private final QuestState progress = mock(QuestState.class);
    private Player player;

    @BeforeEach
    void enterTheIsle() {
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        skills.when(SkillData::getInstance).thenReturn(mock(SkillData.class));
        final InstanceManager manager = mock(InstanceManager.class);
        managers.when(InstanceManager::getInstance).thenReturn(manager);
        final Instance isle = mock(Instance.class);
        when(manager.getInstance(ISLE)).thenReturn(isle);
        when(isle.containsPlayer(anyInt())).thenReturn(true);
        when(adventurer.getId()).thenReturn(ADVENTURER);
        when(adventurer.getInstanceId()).thenReturn(ISLE);
        items.template(BRACELET);
        items.template(SCROLL_OF_ESCAPE, "is_stackable", true);
        player = items.player(80, 80, 1_000);
        when(player.getQuestState(anyString())).thenReturn(progress);
        doAnswer(_ -> {
                    when(progress.isStarted()).thenReturn(false);
                    when(progress.isCompleted()).thenReturn(true);
                    return null;
                })
                .when(progress)
                .exitQuest(false, true);
    }

    @AfterEach
    void close() {
        managers.close();
        skills.close();
        pages.close();
        items.close();
    }

    @Test
    void adventurer_shouldPayOnce() {
        when(progress.isStarted()).thenReturn(true);

        talk();
        talk();

        assertThat(scrolls()).isEqualTo(1);
        verify(player, times(1)).addExpAndSp(anyDouble(), anyDouble());
    }

    @Test
    void adventurer_shouldPayNothing_withoutTheQuest() {
        talk();

        assertThat(scrolls()).isZero();
        verify(player, never()).addExpAndSp(anyDouble(), anyDouble());
    }

    private void talk() {
        WorldLoopExtension.runInPass(() -> quest.onTalk(adventurer, player));
    }

    private long scrolls() {
        return WorldLoopExtension.callInPass(() -> player.getInventory().getInventoryItemCount(SCROLL_OF_ESCAPE, -1));
    }
}
