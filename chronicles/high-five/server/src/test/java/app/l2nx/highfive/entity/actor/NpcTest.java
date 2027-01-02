/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.item.enums.ShotType;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.entity.zone.ZoneRegion;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventDispatcher;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSee;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.raidboss.RaidBossSpawnManager;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.taskmanagers.CreatureSeeTaskManager;
import app.l2nx.highfive.taskmanagers.RespawnTaskManager;
import app.l2nx.highfive.teleport.ArrivalProtection;
import app.l2nx.highfive.util.StatSet;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class NpcTest {
    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @Nested
    class ScheduleDespawn {
        private final List<Npc> deleted = new ArrayList<>();
        private Npc npc;

        @BeforeEach
        void buildTheNpc() {
            npc = WorldLoopExtension.callInPass(() -> new Npc(TestAttackable.template()) {
                @Override
                public boolean deleteMe() {
                    return deleted.add(this);
                }
            });
        }

        @ParameterizedTest(name = "{0} s, then {1} s")
        @CsvSource({"1, 5", "5, 1"})
        void scheduleDespawn_shouldDeleteTheNpcOnce_atTheEarliest(int first, int second) {
            WorldLoopExtension.runInPass(
                    () -> npc.scheduleDespawn(first * 1_000L).scheduleDespawn(second * 1_000L));

            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            assertThat(deleted).containsExactly(npc);

            WorldLoopExtension.passAfter(Duration.ofSeconds(5));
            assertThat(deleted).containsExactly(npc);
        }

        @Test
        void onDecay_shouldLeaveNoTimerBehind(Loop world) {
            final int before = WorldLoopExtension.callInPass(
                    () -> world.timers(TimeBase.GAME).size());
            WorldLoopExtension.runInPass(() -> npc.scheduleDespawn(180_000));

            decay();

            assertThat(WorldLoopExtension.callInPass(
                            () -> world.timers(TimeBase.GAME).size()))
                    .isEqualTo(before);
        }

        @Test
        void onDecay_shouldForgetTheDespawn_whenTheSameNpcComesBack() {
            WorldLoopExtension.runInPass(() -> npc.scheduleDespawn(5_000));

            decay();
            WorldLoopExtension.runInPass(() -> npc.setDecayed(false));
            WorldLoopExtension.passAfter(Duration.ofSeconds(5));

            assertThat(deleted).isEmpty();
        }

        private void decay() {
            try (MockedStatic<ZoneManager> zones = mockStatic(ZoneManager.class);
                    MockedStatic<WalkingManager> walking = mockStatic(WalkingManager.class)) {
                zones.when(ZoneManager::getInstance).thenReturn(mock(ZoneManager.class));
                walking.when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));
                WorldLoopExtension.runInPass(npc::onDecay);
            }
        }
    }

    @Nested
    class RechargeShots {
        @ParameterizedTest(name = "{0}, a roll of {1}: {2}")
        @CsvSource({"SOULSHOTS, 29, true", "SOULSHOTS, 30, false", "SPIRITSHOTS, 29, true", "SPIRITSHOTS, 30, false"})
        void rechargeShots_shouldChargeByTheChanceOfTheData(ShotType shot, int roll, boolean expected) {
            final NpcTemplate template = new NpcTemplate(new StatSet(Map.of(
                    "id", TestAttackable.NPC_ID, "baseHpMax", 1_000, "soulShotChance", 30, "spiritShotChance", 30)));
            template.setSkills(Map.of());
            template.setParameters(new StatSet());
            final RandomGenerator dice = mock(RandomGenerator.class);
            when(dice.nextInt(100)).thenReturn(roll);

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                final Npc npc = new Npc(template);
                ReflectionTestUtils.setField(npc, "soulshotamount", 1);
                ReflectionTestUtils.setField(npc, "spiritshotamount", 1);
                try (MockedStatic<ClockBridge> clock = mockStatic(ClockBridge.class);
                        MockedStatic<Replication> _ = mockStatic(Replication.class)) {
                    clock.when(ClockBridge::random).thenReturn(dice);
                    npc.rechargeShots(shot == ShotType.SOULSHOTS, shot == ShotType.SPIRITSHOTS);
                }
                return npc.isChargedShot(shot);
            });

            assertThat(actual).isEqualTo(expected);
        }
    }

    @Nested
    class InAnInstance {
        private final List<MockedStatic<?>> statics = new ArrayList<>();
        private Instance instance;

        @BeforeEach
        void openTheInstance() {
            final ZoneManager zones = mock(ZoneManager.class);
            when(zones.getRegion(any())).thenReturn(mock(ZoneRegion.class));
            open(ZoneManager.class).when(ZoneManager::getInstance).thenReturn(zones);
            open(WalkingManager.class).when(WalkingManager::getInstance).thenReturn(mock(WalkingManager.class));
            open(RaidBossSpawnManager.class)
                    .when(RaidBossSpawnManager::getInstance)
                    .thenReturn(mock(RaidBossSpawnManager.class));
            open(RespawnTaskManager.class)
                    .when(RespawnTaskManager::getInstance)
                    .thenReturn(mock(RespawnTaskManager.class));
            instance = WorldLoopExtension.callInPass(
                    () -> new InstanceManager(ScriptPlay.timers()).createDynamicInstance(0));
        }

        @AfterEach
        void close() {
            statics.forEach(MockedStatic::close);
        }

        private <T> MockedStatic<T> open(Class<T> type) {
            final MockedStatic<T> opened = mockStatic(type);
            statics.add(opened);
            return opened;
        }

        private Npc enter() {
            final Npc npc = new Npc(TestAttackable.template());
            npc.setInstanceId(instance.getId());
            Health.fillHpMp(npc);
            return npc;
        }

        private List<Npc> alive() {
            final List<Npc> alive = new ArrayList<>();
            instance.collectNpcs(Npc.class, true, alive);
            return alive;
        }

        @Test
        void deleteMe_shouldTakeTheNpcOffTheInstance() {
            WorldLoopExtension.runInPass(() -> {
                final Npc first = enter();
                final Npc second = enter();
                assertThat(alive()).containsExactly(first, second);

                first.deleteMe();
                assertThat(instance.getNpc(TestAttackable.NPC_ID)).isSameAs(second);
                assertThat(alive()).containsExactly(second);

                second.deleteMe();
                assertThat(instance.getNpc(TestAttackable.NPC_ID)).isNull();
            });
        }

        @Test
        void onDecay_shouldTakeTheBodyOffTheInstance() {
            WorldLoopExtension.runInPass(() -> {
                final Npc body = enter();
                Health.setHp(body, 0);
                body.vitals().setDead(true);
                assertThat(instance.getNpcs()).containsExactly(body);

                body.onDecay();

                assertThat(instance.getNpcs()).isEmpty();
            });
        }

        @Test
        void onDecay_shouldEndTheWatchForCreatures() {
            final CreatureSeeTaskManager watchers = mock(CreatureSeeTaskManager.class);
            open(CreatureSeeTaskManager.class)
                    .when(CreatureSeeTaskManager::getInstance)
                    .thenReturn(watchers);
            final int watchingKind = 18_660;
            WorldLoopExtension.runInPass(() -> {
                Npc.addCreatureSeeId(watchingKind);
                final Npc npc = new Npc(TestAttackable.template()) {
                    @Override
                    public int getId() {
                        return watchingKind;
                    }
                };
                npc.setInstanceId(instance.getId());
                npc.spawnMe(83_400, 147_900, -3_400);
                verify(watchers).add(npc);

                npc.onDecay();

                verify(watchers).remove(npc);
            });
        }

        @Test
        void onDecay_shouldKeepTheNpcOnTheInstance_whenItWaitsForItsRespawn() throws ReflectiveOperationException {
            final Spawn spawn = new Spawn(TestAttackable.template());
            WorldLoopExtension.runInPass(() -> {
                spawn.setInstanceId(instance.getId());
                spawn.setXYZ(83_400, 147_900, -3_400);
                spawn.setAmount(1);
                spawn.setRespawnDelay(25);
                final Npc npc = spawn.doSpawn();

                npc.onDecay();
                assertThat(spawn.isRespawnScheduled()).isTrue();
                assertThat(instance.getNpcs()).containsExactly(npc);

                instance.removeNpcs();
                assertThat(spawn.isRespawnEnabled()).isFalse();
            });
        }
    }

    @Nested
    class BusyMessage {
        @Test
        void getBusyMessage_shouldAnswerNull_whenNoneWasSet() {

            final String actual =
                    WorldLoopExtension.callInPass(() -> new Npc(TestAttackable.template()).getBusyMessage());

            assertThat(actual).isNull();
        }
    }

    @Nested
    class ToString {
        @Test
        void toString_shouldNameTheNpc_whenCalledOffTheLoop() {
            final Npc npc = npcOnTheLoop();
            final int objectId = WorldLoopExtension.callInPass(npc::getObjectId);

            final String actual = npc.toString();

            assertThat(actual).startsWith("Npc:").contains("(" + TestAttackable.NPC_ID + ")[" + objectId + "]");
        }

        @Test
        void toString_shouldNameTheAttackable_whenCalledOffTheLoop() {
            final Npc attackable = WorldLoopExtension.callInPass(TestAttackable::new);

            final String actual = attackable.toString();

            assertThat(actual).startsWith("TestAttackable:").contains("(" + TestAttackable.NPC_ID + ")");
        }
    }

    private static Npc npcOnTheLoop() {
        final Npc npc = WorldLoopExtension.callInPass(() -> new Npc(TestAttackable.template()));
        assertThat(npc).as("npc built on the loop").isNotNull();
        return npc;
    }

    @Nested
    class SeenCreatures {
        @Test
        void updateSeenCreatures_shouldNoticeWhoHasEntered_onceTheyAct() {
            final Player player = WorldTestObjects.player(7);
            final WorldRegion region = mock(WorldRegion.class);
            when(region.areNeighborsActive()).thenReturn(true);
            final EventDispatcher scripts = mock(EventDispatcher.class);
            when(scripts.hasListener(any(), any())).thenReturn(true);

            WorldLoopExtension.runInPass(() -> {
                final Npc npc = new Npc(TestAttackable.template()) {
                    @Override
                    public boolean isSpawned() {
                        return true;
                    }

                    @Override
                    public WorldRegion getWorldRegion() {
                        return region;
                    }
                };
                ReflectionTestUtils.setField(npc, "seenCreatures", new ObjectOpenHashSet<Creature>());
                try (MockedStatic<World> world = mockStatic(World.class);
                        MockedStatic<EventDispatcher> events = mockStatic(EventDispatcher.class)) {
                    events.when(EventDispatcher::getInstance).thenReturn(scripts);
                    world.when(() -> World.forEachVisibleObjectInRange(eq(npc), eq(Creature.class), anyInt(), any()))
                            .thenAnswer(call -> {
                                call.<Consumer<Creature>>getArgument(3).accept(player);
                                return null;
                            });
                    ArrivalProtection.SPAWN.begin(player);
                    npc.updateSeenCreatures();
                    verify(scripts, never()).notifyEventAsync(any(), any());

                    ArrivalProtection.SPAWN.end(player);
                    npc.updateSeenCreatures();
                    npc.updateSeenCreatures();
                    verify(scripts).notifyEventAsync(new OnCreatureSee(npc, player), npc);
                }
            });
        }
    }
}
