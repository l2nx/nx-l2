/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.playerclass.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.Subclass;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ClassSetTest {
    private static Subclass at(int index) {
        final Subclass subclass = mock(Subclass.class);
        when(subclass.getClassIndex()).thenReturn(index);
        return subclass;
    }

    @Test
    void get_shouldAskForTheIndexOfTheClass_notForItsPlace() {
        final ClassSet classes = new ClassSet();
        final Subclass first = at(1);
        final Subclass third = at(3);
        final Subclass instead = at(3);

        WorldLoopExtension.runInPass(() -> {
            classes.put(first);
            classes.put(at(2));
            classes.put(third);
            classes.remove(2);

            assertThat(classes.get(1)).isSameAs(first);
            assertThat(classes.get(2)).isNull();
            assertThat(classes.get(3)).isSameAs(third);

            classes.put(instead);
            assertThat(classes.getAll()).containsExactly(first, instead);
        });
    }

    @Test
    void getAll_shouldBeAReadOnlySnapshotByIndex() {
        final ClassSet classes = new ClassSet();

        final List<Subclass> actual = WorldLoopExtension.callInPass(() -> {
            for (int index : new int[] {3, 1, 2}) {
                classes.put(at(index));
            }
            final List<Subclass> all = classes.getAll();
            classes.remove(2);
            return all;
        });

        assertThat(actual).extracting(Subclass::getClassIndex).containsExactly(1, 2, 3);
        assertThatThrownBy(actual::clear).isInstanceOf(UnsupportedOperationException.class);
    }
}
