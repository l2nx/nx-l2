/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.holders.npc.MinionList;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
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
class MonsterTest {
    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @Nested
    class Minions {
        @Test
        void getMinionList_shouldCreateTheListOnce() {
            final List<MinionList> actual = new ArrayList<>();
            final List<Boolean> hasMinions = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                final Monster master = monster();
                hasMinions.add(master.hasMinions());
                actual.add(master.getMinionList());
                actual.add(master.getMinionList());
                hasMinions.add(master.hasMinions());
            });

            assertThat(actual.get(0)).isNotNull().isSameAs(actual.get(1));
            assertThat(hasMinions).containsExactly(false, true);
        }
    }

    private static Monster monster() {
        return new Monster(TestNpcs.template());
    }
}
