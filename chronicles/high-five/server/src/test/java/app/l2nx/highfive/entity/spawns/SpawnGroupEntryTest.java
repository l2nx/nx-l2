/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.spawns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SpawnGroupEntryTest {

    @Nested
    class Slots {
        @Test
        void slotLookups_shouldAnswerInSlotOrder() {
            final SpawnGroupEntry entry = new SpawnGroupEntry(2, 0, 0);
            final Spawn first = SpawnTest.spawn();
            final Spawn second = SpawnTest.spawn();

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                entry.addSlot(first);
                entry.addSlot(second);
                return List.of(entry.getSlotCount(), entry.getSlot(0), entry.getSlot(1));
            });

            assertThat(actual).containsExactly(2, first, second);
        }

        @Test
        void hasSlot_shouldCompareByIdentity_whenAnotherSpawnHasTheSameLocation() {
            final SpawnGroupEntry entry = new SpawnGroupEntry(1, 0, 0);
            final Spawn slot = SpawnTest.spawn();

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                entry.addSlot(slot);
                return List.of(entry.hasSlot(slot), entry.hasSlot(SpawnTest.spawn()));
            });

            assertThat(actual).containsExactly(true, false);
        }

        @Test
        void getSlots_shouldReturnAReadOnlySnapshot() {
            final SpawnGroupEntry entry = new SpawnGroupEntry(1, 0, 0);
            final Spawn slot = SpawnTest.spawn();

            final List<Spawn> actual = WorldLoopExtension.callInPass(() -> {
                entry.addSlot(slot);
                final List<Spawn> snapshot = entry.getSlots();
                entry.addSlot(SpawnTest.spawn());
                return snapshot;
            });

            assertThat(actual).singleElement().isSameAs(slot);
            assertThatThrownBy(() -> actual.add(slot)).isInstanceOf(UnsupportedOperationException.class);
        }
    }
}
