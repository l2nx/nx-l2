/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances.HallOfErosionDefence;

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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.GraciaSeedsConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.QuestGuard;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.script.ScriptPlay;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

// The constructor registers the script with the engine; the mock runs the real handlers without it.
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class HallOfErosionDefenceTest {
    private static final int SEED = 32541;
    private static final int LIVING_TUMOR = 18708;
    private static final int TUMORS = 4;
    private static final int HALL = 120;
    private static final Duration LENGTH_OF_A_RUN = Duration.ofMinutes(20);
    private static final Duration UNTIL_THE_TUMORS_REVIVE = Duration.ofSeconds(181);

    // A loop per test: a run leaves its timers scheduled.
    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final HallOfErosionDefence script = mock(HallOfErosionDefence.class, CALLS_REAL_METHODS);
    private final InstanceManager manager = mock(InstanceManager.class);
    private final Map<Integer, Player> online = new HashMap<>();
    private final Map<Npc, InstanceWorld> worldOf = new IdentityHashMap<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private MockedStatic<Reentries> reentries;
    private final Map<Integer, Integer> livingTumors = new HashMap<>();

    @BeforeEach
    void stubTheWorld() {
        GraciaSeedsConfig.EROSION_DEFENCE_UNDEAD_INTERVAL = 60;
        when(manager.getWorld(any(Npc.class))).thenAnswer(call -> worldOf.get(call.<Npc>getArgument(0)));
        when(manager.timersOf(anyInt())).thenAnswer(_ -> ScriptPlay.timers().with(Lives.begin()));
        final MockedStatic<InstanceManager> instances = mockStatic(InstanceManager.class);
        instances.when(InstanceManager::getInstance).thenReturn(manager);
        statics.add(instances);
        reentries = mockStatic(Reentries.class);
        statics.add(reentries);

        final MockedStatic<World> world = mockStatic(World.class);
        world.when(() -> World.getPlayer(anyInt())).thenAnswer(call -> online.get(call.<Integer>getArgument(0)));
        statics.add(world);

        statics.add(mockStatic(Quest.class, call -> {
            if (!call.getMethod().getName().equals("addSpawn")) {
                return RETURNS_DEFAULTS.answer(call);
            }
            return spawn(call.getArgument(0), call.getArgument(call.getArguments().length - 1));
        }));
        doAnswer(call -> spawn(call.getArgument(0), call.getArgument(2)))
                .when(script)
                .addSpawn(anyInt(), any(), anyInt());
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    @Test
    void runTumors_shouldReviveTheTumorsOfARun_whenAnotherRunHasEnded() {
        final HallOfErosionDefence.HEDWorld first = newRun(1);
        final HallOfErosionDefence.HEDWorld second = newRun(2);

        WorldLoopExtension.runInPass(() -> {
            script.new FinishTask(first).run();
            script.runTumors(second);
        });
        LOOP.passAfter(UNTIL_THE_TUMORS_REVIVE);

        assertThat(livingTumors).containsEntry(2, TUMORS);
    }

    @Test
    void finish_shouldCountOnlyForWhoIsStillInside() {
        final HallOfErosionDefence.HEDWorld run = newRun(1);
        final QuestState ofTheDefender = join(run, 1, 1);
        final QuestState ofTheOneWhoLeft = join(run, 2, 0);

        WorldLoopExtension.runInPass(() -> script.new FinishTask(run).run());

        verify(ofTheDefender).set("defenceDone", 1);
        verify(ofTheOneWhoLeft, never()).set(anyString(), anyInt());
    }

    @Test
    void finish_shouldCountForNobody_whenASeedWasKilled() {
        final HallOfErosionDefence.HEDWorld run = newRun(1);
        final QuestState progress = join(run, 1, 1);
        final Npc seed = spawn(SEED, 1);
        worldOf.put(seed, run);

        WorldLoopExtension.runInPass(() -> {
            script.onKill(seed, null, false);
            script.new FinishTask(run).run();
        });

        verify(progress, never()).set(anyString(), anyInt());
    }

    @Test
    void enterInstance_shouldForbidAnotherRun_whenTheRunIsAbandoned() {
        enter();

        LOOP.passAfter(Duration.ofMinutes(1));

        reentries.verify(() -> Reentries.lockAll(any()));
    }

    @Test
    void enterInstance_shouldForbidAnotherRun_whenTheRunIsPlayedToTheEnd() {
        final Player player = enter();

        LOOP.passAfter(LENGTH_OF_A_RUN);

        verify(player.getQuestState("")).set("defenceDone", 1);
        reentries.verify(() -> Reentries.lockAll(any()));
    }

    @Test
    void run_shouldDoNothingMore_whenItsInstanceIsClosed() {
        enter();
        LOOP.passAfter(UNTIL_THE_TUMORS_REVIVE);
        when(manager.getInstance(1)).thenReturn(null);
        // Each task that is planned runs once more, those of the tumors after a minute.
        playSeconds(61);
        clearInvocations(manager);

        playSeconds(120);

        verifyNoInteractions(manager);
    }

    private static void playSeconds(int seconds) {
        for (int second = 0; second < seconds; second++) {
            LOOP.passAfter(Duration.ofSeconds(1));
        }
    }

    /** As a game master, who needs no command channel. */
    private Player enter() {
        final int instanceId = 1;
        final Instance instance = mock(Instance.class);
        when(instance.getId()).thenReturn(instanceId);
        when(manager.createDynamicInstance(HALL)).thenReturn(instance);
        when(manager.getInstance(instanceId)).thenReturn(instance);
        final QuestState progress = mock(QuestState.class);
        when(progress.isCond(1)).thenReturn(true);
        final Player player = mock(Player.class);
        when(player.isGM()).thenReturn(true);
        when(player.getObjectId()).thenReturn(1);
        when(player.getInstanceId()).thenReturn(instanceId);
        when(player.getQuestState(anyString())).thenReturn(progress);
        online.put(1, player);
        WorldLoopExtension.runInPass(() -> script.enterInstance(player, new int[3]));
        return player;
    }

    private HallOfErosionDefence.HEDWorld newRun(int instanceId) {
        final Instance instance = mock(Instance.class);
        when(instance.getId()).thenReturn(instanceId);
        when(manager.getInstance(instanceId)).thenReturn(instance);
        final HallOfErosionDefence.HEDWorld run = script.new HEDWorld();
        WorldLoopExtension.runInPass(() -> run.setInstance(instance));
        return run;
    }

    private QuestState join(InstanceWorld run, int objectId, int instanceId) {
        final QuestState progress = mock(QuestState.class);
        when(progress.isCond(1)).thenReturn(true);
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(objectId);
        when(player.getInstanceId()).thenReturn(instanceId);
        when(player.getQuestState(anyString())).thenReturn(progress);
        online.put(objectId, player);
        WorldLoopExtension.runInPass(() -> run.addAllowed(player));
        return progress;
    }

    private Npc spawn(int npcId, int instanceId) {
        if (npcId == LIVING_TUMOR) {
            livingTumors.merge(instanceId, 1, Integer::sum);
        }
        final Attackable npc = npcId == SEED ? mock(QuestGuard.class) : mock(Attackable.class);
        when(npc.getId()).thenReturn(npcId);
        when(npc.asAttackable()).thenReturn(npc);
        when(npc.getSpawn()).thenReturn(mock(Spawn.class));
        return npc;
    }
}
