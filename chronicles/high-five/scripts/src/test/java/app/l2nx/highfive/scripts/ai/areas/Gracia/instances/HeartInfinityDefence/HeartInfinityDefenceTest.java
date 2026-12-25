/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HeartInfinityDefence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.AttackableAI;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

// The constructor registers the script with the engine; the mock runs the real handlers without it.
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class HeartInfinityDefenceTest {
    private static final int SOUL_DEVOURER = 22523;
    private static final int LIVING_TUMOR = 18708;
    private static final int HEART = 122;
    private static final int INSTANCE = 1;
    private static final int LENGTH_OF_A_RUN = 25 * 60;
    private static final int FIRST_DEVOURER = 21;
    private static final int TUMORS_REVIVED = 201;

    // A loop per test: a run leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final HeartInfinityDefence script = mock(HeartInfinityDefence.class, CALLS_REAL_METHODS);
    private final InstanceManager manager = mock(InstanceManager.class);
    private final QuestState progress = mock(QuestState.class);
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final List<Npc> livingTumors = new ArrayList<>();
    private final List<Integer> calls = new ArrayList<>();
    private Attackable devourer;
    private int second;

    @BeforeEach
    void enter() {
        final Player player = mock(Player.class);
        when(player.isGM()).thenReturn(true);
        when(player.getObjectId()).thenReturn(1);
        when(player.getInstanceId()).thenReturn(INSTANCE);
        when(player.getQuestState(anyString())).thenReturn(progress);
        when(progress.isCond(1)).thenReturn(true);
        final Instance instance = mock(Instance.class);
        when(instance.getId()).thenReturn(INSTANCE);
        when(manager.createDynamicInstance(HEART)).thenReturn(instance);
        when(manager.getInstance(INSTANCE)).thenReturn(instance);

        when(manager.timersOf(anyInt())).thenAnswer(_ -> ScriptPlay.timers().with(Lives.begin()));
        final MockedStatic<InstanceManager> instances = mockStatic(InstanceManager.class);
        instances.when(InstanceManager::getInstance).thenReturn(manager);
        statics.add(instances);
        final MockedStatic<WalkingManager> routes = mockStatic(WalkingManager.class);
        routes.when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));
        statics.add(routes);
        statics.add(mockStatic(Reentries.class));
        statics.add(mockStatic(Doors.class));
        statics.add(mockStatic(Health.class));
        final MockedStatic<World> world = mockStatic(World.class);
        world.when(() -> World.getPlayer(1)).thenReturn(player);
        statics.add(world);
        statics.add(mockStatic(
                Quest.class,
                call -> call.getMethod().getName().equals("addSpawn")
                        ? spawn(call.getArgument(0))
                        : RETURNS_DEFAULTS.answer(call)));
        doAnswer(call -> spawn(call.getArgument(0))).when(script).addSpawn(anyInt(), any(), anyInt());

        WorldLoopExtension.runInPass(() -> script.enterInstance(player, new int[3]));
        final ArgumentCaptor<InstanceWorld> run = ArgumentCaptor.forClass(InstanceWorld.class);
        verify(manager).addWorld(run.capture());
        when(manager.getWorld(any(Npc.class))).thenReturn(run.getValue());
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    @Test
    void devourers_shouldComeMoreSlowly_whileATumorIsDead() {
        playUntil(TUMORS_REVIVED);
        WorldLoopExtension.runInPass(() -> script.onKill(livingTumors.getFirst(), null, false));
        playUntil(600);

        // The one at 261 was planned before the death; the tumor is dead from 201 to 381.
        assertThat(calls).containsExactly(21, 81, 141, 201, 261, 331, 401, 461, 521, 581);
    }

    @ParameterizedTest
    @CsvSource({"19, true", "20, false"})
    void defence_shouldBeLost_whenTheTwentiethDevourerHasReachedEkimus(int arrived, boolean won) {
        playUntil(FIRST_DEVOURER);
        for (int i = 0; i < arrived; i++) {
            WorldLoopExtension.runInPass(() -> script.onEnterZone(devourer, null));
        }
        playUntil(LENGTH_OF_A_RUN);

        verify(progress, won ? times(1) : never()).set("defenceDone", 1);
    }

    @Test
    void run_shouldDoNothingMore_whenItsInstanceIsClosed() {
        playUntil(TUMORS_REVIVED);
        when(manager.getInstance(INSTANCE)).thenReturn(null);
        // Each task that is planned runs once more, the one of the Devourers after a minute.
        playUntil(TUMORS_REVIVED + 61);
        clearInvocations(manager);

        playUntil(TUMORS_REVIVED + 181);

        assertThat(calls).containsExactly(21, 81, 141, 201);
        verifyNoInteractions(manager);
    }

    private void playUntil(int end) {
        while (second < end) {
            second++;
            LOOP.passAfter(Duration.ofSeconds(1));
        }
    }

    private Npc spawn(int npcId) {
        final Attackable npc = mock(Attackable.class);
        when(npc.getId()).thenReturn(npcId);
        when(npc.isAttackable()).thenReturn(true);
        when(npc.asAttackable()).thenReturn(npc);
        when(npc.getSpawn()).thenReturn(mock(Spawn.class));
        when(npc.getAI()).thenReturn(mock(AttackableAI.class));
        if (npcId == LIVING_TUMOR) {
            livingTumors.add(npc);
        } else if (npcId == SOUL_DEVOURER) {
            devourer = npc;
            calls.add(second);
        }
        return npc;
    }
}
