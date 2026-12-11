/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.StringStringHolder;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class InstanceManagerTest {
    private static final int INSTANCE_NAMES = 160;

    @Nested
    class Load {
        @Test
        void load_shouldListEachInstanceNameOnce_whenReloaded() {
            final List<StringStringHolder> actual = WorldLoopExtension.callInPass(() -> {
                final InstanceManager manager = new InstanceManager();
                manager.load();
                manager.load();
                return List.copyOf(manager.getInstanceTemplateNames());
            });

            assertThat(actual).hasSize(INSTANCE_NAMES).doesNotHaveDuplicates();
        }
    }

    @Nested
    class GetInstanceTemplateNames {
        @Test
        void getInstanceTemplateNames_shouldBeReadOnly() {
            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> {
                        final InstanceManager manager = new InstanceManager();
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
                final InstanceManager manager = new InstanceManager();
                final Map<Integer, Instance> instances = manager.getInstances();
                manager.createDynamicInstance(0);
                return instances;
            });

            assertThat(actual).isEmpty();
        }

        @Test
        void getInstances_shouldBeReadOnly() {
            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() -> {
                        final InstanceManager manager = new InstanceManager();
                        manager.getInstances().put(1, new Instance(1));
                    }))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class GetAllInstanceTimes {
        @Test
        void getAllInstanceTimes_shouldLetTheCallerDeleteTimes_whileItWalksThem() {
            final Player player = mock(Player.class);
            final Map<Integer, Long> stored = new HashMap<>(Map.of(80, 1L, 81, 2L, 82, 3L));
            when(player.getInstanceTimes()).thenReturn(stored);

            WorldLoopExtension.runInPass(() -> {
                final InstanceManager manager = new InstanceManager();
                for (int id : manager.getAllInstanceTimes(player).keySet()) {
                    manager.deleteInstanceTime(player, id);
                }
            });

            assertThat(stored).isEmpty();
        }

        @Test
        void getAllInstanceTimes_shouldBeReadOnly() {
            final Player player = mock(Player.class);
            when(player.getInstanceTimes()).thenReturn(new HashMap<>(Map.of(80, 1L)));

            assertThatThrownBy(() -> WorldLoopExtension.runInPass(() ->
                            new InstanceManager().getAllInstanceTimes(player).remove(80)))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }
}
