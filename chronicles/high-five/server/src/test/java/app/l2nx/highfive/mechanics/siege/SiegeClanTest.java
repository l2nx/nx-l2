/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SiegeClanTest {
    @Nested
    class GetFlag {
        @Test
        void getFlag_shouldReturnACopy_whenAFlagIsPlantedAfterwards() {
            final Npc first = mock(Npc.class);

            final Set<Npc> actual = WorldLoopExtension.callInPass(() -> {
                final SiegeClan clan = new SiegeClan(268_435_456, SiegeClanType.ATTACKER);
                clan.addFlag(first);
                final Set<Npc> flags = clan.getFlag();
                clan.addFlag(mock(Npc.class));
                return flags;
            });

            assertThat(actual).containsExactly(first);
        }

        @Test
        void getFlag_shouldBeReadOnly() {
            assertThatThrownBy(
                            () -> WorldLoopExtension.runInPass(() -> new SiegeClan(268_435_456, SiegeClanType.ATTACKER)
                                    .getFlag()
                                    .add(mock(Npc.class))))
                    .isInstanceOf(UnsupportedOperationException.class);
        }
    }

    @Nested
    class GetFirstFlag {
        @ParameterizedTest(name = "flags {0}")
        @ValueSource(ints = {0, 1, 2})
        void getFirstFlag_shouldReturnTheFirstFlagPlanted_whenAnyStands(int flags) {
            final List<Npc> planted = new ArrayList<>();
            for (int i = 0; i < flags; i++) {
                planted.add(mock(Npc.class));
            }

            final Npc actual = WorldLoopExtension.callInPass(() -> {
                final SiegeClan clan = new SiegeClan(268_435_456, SiegeClanType.ATTACKER);
                planted.forEach(clan::addFlag);
                return clan.getFirstFlag();
            });

            assertThat(actual).isEqualTo(planted.isEmpty() ? null : planted.get(0));
        }
    }
}
