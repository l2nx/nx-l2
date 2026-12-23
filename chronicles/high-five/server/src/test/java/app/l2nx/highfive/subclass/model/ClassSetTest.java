/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.subclass.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.holders.player.SubClassHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClassSetTest {
    @Test
    void getAll_shouldBeAReadOnlySnapshotByIndex() {
        final ClassSet classes = new ClassSet();

        final Map<Integer, SubClassHolder> actual = WorldLoopExtension.callInPass(() -> {
            for (int index : new int[] {3, 1, 2}) {
                final SubClassHolder subclass = mock(SubClassHolder.class);
                when(subclass.getClassIndex()).thenReturn(index);
                classes.put(subclass);
            }
            final Map<Integer, SubClassHolder> all = classes.getAll();
            classes.remove(2);
            return all;
        });

        assertThat(actual.keySet()).containsExactly(1, 2, 3);
        assertThatThrownBy(() -> actual.remove(1)).isInstanceOf(UnsupportedOperationException.class);
    }
}
