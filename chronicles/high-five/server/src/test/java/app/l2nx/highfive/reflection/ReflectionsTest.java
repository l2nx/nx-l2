/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ReflectionsTest {
    private static final int TEMPLATE = 3049;
    private static final int REFLECTION = 300_001;

    @Test
    void open_shouldMakeAReflectionTheServerKnows_withNobodyInIt() {
        final InstanceManager manager = mock(InstanceManager.class);
        final Instance made = mock(Instance.class);
        when(made.getId()).thenReturn(REFLECTION);
        when(manager.createDynamicInstance(TEMPLATE)).thenReturn(made);

        final InstanceWorld opened = WorldLoopExtension.callInPass(() -> {
            try (MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class)) {
                managers.when(InstanceManager::getInstance).thenReturn(manager);
                return new Reflections().open(TEMPLATE);
            }
        });

        verify(manager).addWorld(opened);
        WorldLoopExtension.runInPass(() -> {
            assertThat(opened.getInstanceId()).isEqualTo(REFLECTION);
            assertThat(opened.getAllowed()).isEmpty();
        });
    }
}
