/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.clock.FixedClockBinding;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.type.NpcSpawnTerritory;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.npc.MonsterSettings;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.Random;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** The rules no scene of {@link MonsterAtHomeTest} gets to. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.MONSTER")
class HomeTest {
    private static final int WALL = -9_999;

    private final Attackable npc = mock(Attackable.class);
    private final Spawn spawn = mock(Spawn.class);
    private final Home home = new Home(npc);
    private final ManualGameClock clock = new ManualGameClock(ClockBridgeExtension.WALL_START, ZoneOffset.UTC);
    private boolean wall;

    @BeforeEach
    void spawned() {
        when(npc.getSpawn()).thenReturn(spawn);
        when(spawn.getLocation()).thenReturn(new Location(0, 0, 0));
    }

    @Nested
    class PullToLeader {
        private final Attackable leader = mock(Attackable.class);
        private final NpcSpawnTerritory area = mock(NpcSpawnTerritory.class);

        @BeforeEach
        void raid() {
            final Spawn ofLeader = mock(Spawn.class);
            when(ofLeader.getSpawnTerritory()).thenReturn(area);
            when(leader.getSpawn()).thenReturn(ofLeader);
            when(npc.isRaidMinion()).thenReturn(true);
            when(npc.getLeader()).thenReturn(leader);
        }

        @Test
        void pullToLeader_shouldPullOnceInTwoMinutes_whenItStandsOutside() {
            play(home -> {
                home.pullToLeader();
                clock.advance(Duration.ofMillis(119_999));
                home.pullToLeader();
                verify(npc, never()).teleToLocation(any(ILocational.class), anyInt());

                clock.advance(Duration.ofMillis(1));
                home.pullToLeader();
                home.pullToLeader();
            });

            verify(npc, times(1)).teleToLocation(leader, 100);
            verify(npc).clearAggroList();
        }

        @Test
        void pullToLeader_shouldLeaveItAlone_whenItIsInTheAreaOfTheLeader() {
            when(area.isInsideZone(anyInt(), anyInt(), anyInt())).thenReturn(true);

            playTwoChecks();

            verify(npc, never()).teleToLocation(any(ILocational.class), anyInt());
        }

        @Test
        void pullToLeader_shouldLeaveItAlone_whenTheLeaderIsDead() {
            when(leader.isDead()).thenReturn(true);

            playTwoChecks();

            verify(npc, never()).teleToLocation(any(ILocational.class), anyInt());
        }

        private void playTwoChecks() {
            play(home -> {
                home.pullToLeader();
                clock.advance(Duration.ofMinutes(2));
                home.pullToLeader();
            });
        }
    }

    @Nested
    class HasStrayed {
        @Test
        void hasStrayed_shouldGoByTheChaseRangeOfTheSpawn() {
            when(spawn.getChaseRange()).thenReturn(5_000);

            when(npc.calculateDistance2D(any(ILocational.class))).thenReturn(5_000.0);
            assertThat(home.hasStrayed()).isFalse();
            when(npc.calculateDistance2D(any(ILocational.class))).thenReturn(5_001.0);
            assertThat(home.hasStrayed()).isTrue();
        }

        @Test
        void hasStrayed_shouldBeFalse_whenItIsFarFromThePointButInItsArea() {
            final NpcSpawnTerritory area = mock(NpcSpawnTerritory.class);
            when(area.isInsideZone(anyInt(), anyInt())).thenReturn(true);
            when(spawn.getSpawnTerritory()).thenReturn(area);
            when(npc.calculateDistance2D(any(ILocational.class))).thenReturn(1_000_000.0);

            assertThat(home.hasStrayed()).isFalse();
        }
    }

    @Test
    void wander_shouldGoToTheSpawn_whenItMayNotDrift() {
        when(spawn.getX()).thenReturn(70);
        final ChangedSetting<MonsterSettings> drift = ChangedSetting.of(GameSettings.MONSTER, "leash.drift=0");
        try {
            play(home -> assertThat(home.wander()).isEqualTo(new Location(70, 0, 0)));
        } finally {
            drift.close();
        }
    }

    @Test
    void wander_shouldStay_whenAWallTurnsItAwayFromItsArea() {
        final NpcSpawnTerritory area = mock(NpcSpawnTerritory.class);
        when(area.isInsideZone(anyInt(), anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) != WALL);
        when(spawn.getSpawnTerritory()).thenReturn(area);
        wall = true;

        play(home -> assertThat(home.wander()).isNull());
    }

    private void play(Consumer<Home> turn) {
        final GeoEngine geo = mock(GeoEngine.class);
        when(geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> new GeoPoint(
                        wall ? WALL : call.<Integer>getArgument(3), call.getArgument(4), call.getArgument(5)));
        try (FixedClockBinding _ = FixedClockBinding.bind(clock, () -> new Random(1))) {
            WorldLoopExtension.runInPass(() -> {
                Geo.bind(geo, null);
                try {
                    turn.accept(home);
                } finally {
                    Geo.bind(null, null);
                }
            });
        }
    }
}
