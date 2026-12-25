/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.StringStringHolder;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class InstanceManagerTest {
    @Nested
    class GetInstanceTemplateNames {
        @Test
        void getInstanceTemplateNames_shouldBeReadOnly() {
            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> {
                        final InstanceManager manager = new InstanceManager(ScriptPlay.timers());
                        manager.load();
                        manager.getInstanceTemplateNames()
                                .add(StringStringHolder.builder()
                                        .string1("0")
                                        .string2("Added")
                                        .build());
                    }))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class GetInstances {
        @Test
        void getInstances_shouldReturnACopy_whenAnInstanceIsCreatedAfterwards() {
            final Map<Integer, Instance> actual = WorldLoopExtension.callInPass(() -> {
                final InstanceManager manager = new InstanceManager(ScriptPlay.timers());
                final Map<Integer, Instance> instances = manager.getInstances();
                manager.createDynamicInstance(0);
                return instances;
            });

            assertThat(actual).isEmpty();
        }

        @Test
        void getInstances_shouldBeReadOnly() {
            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> {
                        final InstanceManager manager = new InstanceManager(ScriptPlay.timers());
                        manager.getInstances().put(1, new Instance(1));
                    }))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    /** Its number 0 stands for no instance. */
    @Nested
    class OpenWorld {
        private static final int PLAYER = 5;

        @Test
        void openWorld_shouldBeNoInstance() {
            WorldLoopExtension.runInPass(() -> {
                final InstanceManager manager = new InstanceManager(ScriptPlay.timers());
                manager.load();

                assertThat(manager.getInstance(0)).isNull();
                assertThat(manager.findByPlayer(PLAYER)).isNull();
                assertThat(manager.createInstanceFromTemplate(0, 0)).isFalse();
            });
        }

        @Test
        void findByPlayer_shouldFindTheInstanceThePlayerIsIn() {
            WorldLoopExtension.runInPass(() -> {
                final InstanceManager manager = new InstanceManager(ScriptPlay.timers());
                manager.load();
                final Instance made = manager.createDynamicInstance(0);
                made.addPlayer(PLAYER);

                assertThat(manager.findByPlayer(PLAYER)).isSameAs(made);
            });
        }
    }

    @Nested
    class CreateDynamicInstance {
        private static final int KAMALOKA = 134;

        @Test
        void createDynamicInstance_shouldBeWhatItsTemplateSays() {
            WorldLoopExtension.runInPass(() -> {
                final InstanceManager manager = new InstanceManager(ScriptPlay.timers());
                manager.load();

                final Instance made = manager.createDynamicInstance(KAMALOKA);

                assertThat(made.getTemplateId()).isEqualTo(KAMALOKA);
                assertThat(made.isSummonAllowed()).isFalse();
                assertThat(made.getInstanceEndTime() - made.getInstanceStartTime())
                        .isEqualTo(Duration.ofMinutes(45).plusSeconds(15).toMillis());
            });
        }

        @Test
        void createDynamicInstance_shouldStayOutOfReachOfATaskOfAnInstanceThatIsGone() {
            final InstanceManager manager =
                    WorldLoopExtension.callInPass(() -> new InstanceManager(ScriptPlay.timers()));
            final int gone = WorldLoopExtension.callInPass(
                    () -> manager.createDynamicInstance(0).getId());
            WorldLoopExtension.runInPass(() -> manager.destroyInstance(gone));
            final Instance next = WorldLoopExtension.callInPass(() -> manager.createDynamicInstance(0));

            WorldLoopExtension.runInPass(() -> manager.destroyInstance(gone));

            assertThat(WorldLoopExtension.callInPass(() -> manager.getInstance(next.getId())))
                    .isSameAs(next);
        }

        @Test
        void createDynamicInstance_shouldBeEmpty_whenThereIsNoSuchTemplate() {
            WorldLoopExtension.runInPass(() -> {
                final Instance made = new InstanceManager(ScriptPlay.timers()).createDynamicInstance(KAMALOKA);

                assertThat(made.getTemplateId()).isEqualTo(-1);
                assertThat(made.isSummonAllowed()).isTrue();
            });
        }
    }

    @Nested
    class TimersOf {
        private final Runnable planned = mock(Runnable.class);

        @ParameterizedTest(name = "closed before: {0}")
        @ValueSource(booleans = {true, false})
        void timersOf_shouldRunOnlyWhileTheInstanceIsOpen(boolean closed) {
            final InstanceManager manager =
                    WorldLoopExtension.callInPass(() -> new InstanceManager(ScriptPlay.timers()));
            final InstanceWorld run = run(manager);
            WorldLoopExtension.runInPass(
                    () -> manager.timersOf(run.getInstanceId()).after(Duration.ofMinutes(1), planned));

            if (closed) {
                WorldLoopExtension.runInPass(() -> manager.destroyInstance(run.getInstanceId()));
            }
            WorldLoopExtension.passAfter(Duration.ofMinutes(1));

            verify(planned, times(closed ? 0 : 1)).run();
        }

        @Test
        void timersOf_shouldBeginNone_whenTheInstanceIsClosed() {
            final InstanceManager manager =
                    WorldLoopExtension.callInPass(() -> new InstanceManager(ScriptPlay.timers()));
            final InstanceWorld run = run(manager);
            WorldLoopExtension.runInPass(() -> {
                final int id = run.getInstanceId();
                manager.destroyInstance(id);
                manager.timersOf(id).after(Duration.ofMinutes(1), planned);
            });

            WorldLoopExtension.passAfter(Duration.ofMinutes(1));

            verify(planned, never()).run();
        }

        private static InstanceWorld run(InstanceManager manager) {
            return WorldLoopExtension.callInPass(() -> {
                final InstanceWorld run = new InstanceWorld();
                run.setInstance(manager.createDynamicInstance(0));
                manager.addWorld(run);
                return run;
            });
        }
    }

    @Nested
    class DestroyInstance {
        private static final int HANDLE = 7;

        private final Player player = mock(Player.class);
        private InstanceManager manager;
        private int id;

        @BeforeEach
        void setUp() {
            WorldLoopExtension.runInPass(() -> {
                manager = new InstanceManager(ScriptPlay.timers());
                id = manager.createDynamicInstance(0).getId();
                manager.getInstance(id).addPlayer(HANDLE);
            });
            when(player.getInstanceId()).thenReturn(id);
        }

        private void destroy() {
            WorldLoopExtension.runInPass(() -> manager.destroyInstance(id));
        }

        private boolean exists() {
            return WorldLoopExtension.callInPass(() -> manager.getInstance(id)) != null;
        }

        @Test
        void destroyInstance_shouldSendItsPlayersOut() {
            try (MockedStatic<World> world = mockStatic(World.class)) {
                world.when(() -> World.getPlayer(HANDLE)).thenReturn(player);

                destroy();

                verify(player).setInstanceId(0);
                assertThat(exists()).isFalse();
            }
        }

        @Test
        void destroyInstance_shouldKeepItUntilTheLastPlayerIsOut() {
            try (MockedStatic<World> world = mockStatic(World.class);
                    BusyMassWork others = new BusyMassWork()) {
                world.when(() -> World.getPlayer(HANDLE)).thenReturn(player);

                destroy();
                destroy();
                assertThat(exists()).isTrue();
                verify(player, never()).setInstanceId(anyInt());

                when(player.getInstanceId()).thenReturn(0);
                others.end();
                assertThat(exists()).isFalse();
            }
        }

        /** One is killed before its turn to leave, and a script sends the next one. */
        @Test
        void destroyInstance_shouldTakeAlongWhoIsSpawnedWhileTheOthersLeave() {
            final Npc next = mock(Npc.class);
            try (BusyMassWork others = new BusyMassWork()) {
                destroy();
                WorldLoopExtension.runInPass(() -> manager.getInstance(id).addNpc(next));

                others.end();

                verify(next).deleteMe();
                assertThat(exists()).isFalse();
            }
        }
    }
}
