/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00169_OffspringOfNightmares;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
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

/** What Vlasty pays for the perfect skull. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00169_OffspringOfNightmaresTest {
    private static final int BONE_GAITERS = 31;
    private static final int CRACKED_SKULL = 1030;
    private static final int PERFECT_SKULL = 1031;

    private final HeldItems items = new HeldItems();
    private final MockedStatic<ScriptManager> scripts = mockStatic(ScriptManager.class);
    private final Q00169_OffspringOfNightmares quest = mock(Q00169_OffspringOfNightmares.class, CALLS_REAL_METHODS);
    private final QuestState progress = mock(QuestState.class);
    private Player player;

    @BeforeEach
    void bringTheSkull() {
        scripts.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
        items.adena();
        items.template(BONE_GAITERS, "is_stackable", true);
        items.template(CRACKED_SKULL, "is_stackable", true);
        items.template(PERFECT_SKULL, "is_stackable", true);
        player = items.player(80, 80, 1_000);
        when(player.getQuestState(anyString())).thenReturn(progress);
        doAnswer(_ -> {
                    when(progress.isCond(2)).thenReturn(false);
                    return null;
                })
                .when(progress)
                .exitQuest(false, true);
        WorldLoopExtension.runInPass(() -> Quest.giveItems(player, PERFECT_SKULL, 1));
    }

    @AfterEach
    void close() {
        scripts.close();
        items.close();
    }

    @Test
    void vlasty_shouldPayOnce() {
        when(progress.isCond(2)).thenReturn(true);

        assertThat(click()).isEqualTo("30145-07.html");
        assertThat(click()).isNull();

        assertThat(gaiters()).isEqualTo(1);
        verify(player, times(1)).addExpAndSp(anyDouble(), anyDouble());
    }

    @Test
    void vlasty_shouldPayNothing_beforeTheHuntIsOver() {
        assertThat(click()).isNull();

        assertThat(gaiters()).isZero();
        verify(player, never()).addExpAndSp(anyDouble(), anyDouble());
    }

    private String click() {
        return WorldLoopExtension.callInPass(() -> quest.onEvent("30145-07.html", mock(Npc.class), player));
    }

    private long gaiters() {
        return WorldLoopExtension.callInPass(() -> player.getInventory().getInventoryItemCount(BONE_GAITERS, -1));
    }
}
