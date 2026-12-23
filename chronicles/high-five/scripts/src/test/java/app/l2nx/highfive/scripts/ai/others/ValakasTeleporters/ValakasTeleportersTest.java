/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.others.ValakasTeleporters;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.zone.type.BossZone;
import app.l2nx.highfive.managers.GrandBossManager;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

// The constructor registers the script with the engine; the mock runs the real handlers without it.
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ValakasTeleportersTest {
    private static final int MOST = 200;
    private static final String FULL = "31385-03.htm";

    private final ValakasTeleporters script = mock(ValakasTeleporters.class, CALLS_REAL_METHODS);
    private final List<Player> inside = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void stubTheWorld() {
        final BossZone lair = mock(BossZone.class);
        when(lair.getPlayersInside()).thenReturn(inside);
        final GrandBossManager bosses = mock(GrandBossManager.class);
        when(bosses.getStatus(anyInt())).thenReturn(1);
        when(bosses.getZone(anyInt(), anyInt(), anyInt())).thenReturn(lair);
        final MockedStatic<GrandBossManager> bossManager = mockStatic(GrandBossManager.class);
        bossManager.when(GrandBossManager::getInstance).thenReturn(bosses);
        statics.add(bossManager);

        final ScriptManager scripts = mock(ScriptManager.class);
        when(scripts.getScript(anyString())).thenReturn(mock(Quest.class));
        final MockedStatic<ScriptManager> scriptManager = mockStatic(ScriptManager.class);
        scriptManager.when(ScriptManager::getInstance).thenReturn(scripts);
        statics.add(scriptManager);

        final QuestState mayEnter = mock(QuestState.class);
        when(mayEnter.getInt("allowEnter")).thenReturn(1);
        doReturn(mayEnter).when(script).getQuestState(any(), anyBoolean());
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    @Test
    void enter_shouldStayOpen_howeverManyHaveBeenThereBefore() {
        for (int visit = 0; visit <= MOST; visit++) {
            assertThat(enter()).isNotEqualTo(FULL);
        }
    }

    @Test
    void enter_shouldBeRefused_whileTheLairIsFull() {
        inside.addAll(Collections.nCopies(MOST, mock(Player.class)));

        assertThat(enter()).isEqualTo(FULL);

        inside.removeLast();
        assertThat(enter()).isNotEqualTo(FULL);
    }

    private String enter() {
        return WorldLoopExtension.callInPass(() -> script.onEvent("ENTER_LAIR", mock(Npc.class), mock(Player.class)));
    }
}
