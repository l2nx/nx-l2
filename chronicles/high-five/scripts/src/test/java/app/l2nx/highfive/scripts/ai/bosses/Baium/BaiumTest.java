/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.bosses.Baium;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.GrandBoss;
import app.l2nx.highfive.entity.zone.type.NoRestartZone;
import app.l2nx.highfive.interfaces.IPositionable;
import app.l2nx.highfive.managers.GrandBossManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDeath;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.variables.NpcVariables;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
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
class BaiumTest {
    private static final int BAIUM = 29020;
    private static final int ALIVE = 0;
    private static final int DEAD = 3;

    private final Baium script = mock(Baium.class, CALLS_REAL_METHODS);
    private final GrandBoss baium = mock(GrandBoss.class);
    private final GrandBossManager bosses = mock(GrandBossManager.class);
    private final StatSet saved = new StatSet();
    private final Queue<Timer> timers = new ArrayDeque<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private int status = ALIVE;

    @BeforeEach
    void stubTheWorld() {
        final NpcVariables variables = new NpcVariables();
        when(baium.getVariables()).thenReturn(variables);
        doAnswer(start -> timers.add(new Timer(start.getArgument(0), start.getArgument(2), start.getArgument(3))))
                .when(script)
                .startQuestTimer(anyString(), anyLong(), any(), any());
        doNothing().when(script).cancelQuestTimers(anyString());

        when(bosses.getStatus(BAIUM)).thenAnswer(_ -> status);
        doAnswer(set -> status = set.getArgument(1)).when(bosses).setStatus(eq(BAIUM), anyInt());
        when(bosses.getStatSet(BAIUM)).thenReturn(saved);
        final MockedStatic<GrandBossManager> bossManager = mockStatic(GrandBossManager.class);
        bossManager.when(GrandBossManager::getInstance).thenReturn(bosses);
        statics.add(bossManager);

        final ZoneManager zones = mock(ZoneManager.class);
        final NoRestartZone rim = mock(NoRestartZone.class);
        when(zones.getZoneById(anyInt(), any())).thenReturn(rim);
        final MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        statics.add(zoneManager);

        final MockedStatic<Quest> quests = mockStatic(Quest.class);
        quests.when(() -> Quest.addSpawn(eq(BAIUM), any(IPositionable.class), anyBoolean(), anyLong()))
                .thenReturn(baium);
        quests.when(() -> Quest.addSpawn(anyInt(), any(IPositionable.class), anyBoolean(), anyLong(), anyBoolean()))
                .thenAnswer(_ -> mock(Attackable.class));
        statics.add(quests);
    }

    @AfterEach
    void closeStatics() {
        statics.forEach(MockedStatic::close);
    }

    @Test
    void onEvent_shouldLetHimFight_whenTheWakerLeftTheWorldAtOnce() {
        final Player waker = mock(Player.class);
        when(waker.getObjectId()).thenReturn(268_400_001);

        WorldLoopExtension.runInPass(() -> script.onEvent("WAKE_UP", mock(Npc.class), waker));
        playTheTimersWithoutThePlayers("SOCIAL_ACTION", "PLAYER_PORT", "PLAYER_KILL", "SPAWN_ARCHANGEL");

        verify(baium).disableCoreAI(false);
    }

    @Test
    void onDeathOfBaium_shouldRecordTheDeathAndTheReturn_whenNoPlayerInTheZoneKilledHim() {
        WorldLoopExtension.runInPass(() -> die(mock(Creature.class)));

        assertThat(status).isEqualTo(DEAD);
        assertThat(saved.getLong("respawn_time")).isPositive();
        assertThat(timers).extracting(Timer::name).contains("CLEAR_STATUS", "CLEAR_ZONE");
    }

    private void die(Creature killer) {
        script.onDeathOfBaium(new OnCreatureDeath(killer, baium));
    }

    private void playTheTimersWithoutThePlayers(String... names) {
        for (String name : names) {
            final List<Timer> due = timers.stream()
                    .filter(timer -> timer.name().equals(name) && (timer.player() == null))
                    .toList();
            timers.removeIf(timer -> timer.name().equals(name));
            WorldLoopExtension.runInPass(() -> due.forEach(timer -> script.onEvent(name, timer.npc(), null)));
        }
    }

    private record Timer(String name, Npc npc, Player player) {}
}
