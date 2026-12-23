/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.replication.ReplicationLane;
import app.l2nx.highfive.replication.StateChange;
import app.l2nx.highfive.replication.StateSender;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.util.unit.DataSize;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ReplicationWorldSystemTest {
    private static final Duration INTERVAL = Duration.ofMillis(200);
    private static final ReplicationProperties PROPERTIES = ReplicationProperties.builder()
            .interval(INTERVAL)
            .movementInterval(INTERVAL)
            .appearanceInterval(INTERVAL)
            .passBudget(Duration.ofSeconds(1))
            .build();

    private static final CrowdProperties CROWD = CrowdProperties.builder()
            .nearViewers(1)
            .nearRefresh(Duration.ofSeconds(1))
            .build();
    private static final ViewProperties VIEW = ViewProperties.builder()
            .fillRate(DataSize.ofMegabytes(1))
            .unsentLimit(DataSize.ofKilobytes(1))
            .build();

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class Install {
        @Test
        void install_shouldBindTheBridgeToAPhaseWithTheConfiguredInterval(Loop world) {
            final Creature creature = mock(Creature.class);
            final StateSender sender = mock(StateSender.class);
            when(creature.changedState(ReplicationLane.FEW)).thenReturn(new ChangedState());
            WorldLoopExtension.runInPass(() -> new ReplicationWorldSystem(
                            PROPERTIES, CROWD, VIEW, new SimpleMeterRegistry(), sender, (_, _) -> {})
                    .install(world));

            WorldLoopExtension.runInPass(() -> Replication.markChanged(creature, StateChange.STATUS));
            WorldLoopExtension.runInPass(() -> Replication.markChanged(creature, StateChange.STATUS));
            WorldLoopExtension.passAfter(INTERVAL.minusMillis(1));
            verify(sender).send(creature, Set.of(StateChange.STATUS));

            WorldLoopExtension.passAfter(Duration.ofMillis(1));
            verify(sender, times(2)).send(creature, Set.of(StateChange.STATUS));
        }
    }

    @Nested
    class Properties {
        @Test
        void interval_shouldBeRefused_whenItIsNoWholeMillisecond() {
            assertThatThrownBy(() ->
                            PROPERTIES.toBuilder().interval(Duration.ofNanos(1)).build())
                    .hasMessageContaining("l2nx.replication.interval");
        }
    }
}
