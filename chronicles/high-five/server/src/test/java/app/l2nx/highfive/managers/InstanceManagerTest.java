/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.StringStringHolder;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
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
    class CreateDynamicInstance {
        private static final int KAMALOKA = 134;

        @Test
        void createDynamicInstance_shouldBeWhatItsTemplateSays() {
            WorldLoopExtension.runInPass(() -> {
                final InstanceManager manager = new InstanceManager();
                manager.load();

                final Instance made = manager.createDynamicInstance(KAMALOKA);

                assertThat(made.getTemplateId()).isEqualTo(KAMALOKA);
                assertThat(made.isSummonAllowed()).isFalse();
                assertThat(made.getInstanceEndTime() - made.getInstanceStartTime())
                        .isEqualTo(Duration.ofMinutes(45).plusSeconds(15).toMillis());
            });
        }

        @Test
        void createDynamicInstance_shouldBeEmpty_whenThereIsNoSuchTemplate() {
            WorldLoopExtension.runInPass(() -> {
                final Instance made = new InstanceManager().createDynamicInstance(KAMALOKA);

                assertThat(made.getTemplateId()).isEqualTo(-1);
                assertThat(made.isSummonAllowed()).isTrue();
            });
        }
    }
}
