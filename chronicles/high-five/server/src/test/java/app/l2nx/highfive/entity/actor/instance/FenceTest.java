/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.creature.FenceState;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.view.Despawned;
import app.l2nx.highfive.replication.view.FenceShown;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FenceTest {
    @BeforeEach
    void ids() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
    }

    @Nested
    class SendDespawn {
        @Test
        void sendDespawn_shouldTakeEveryPartBackFromEveryViewer() {
            final List<RecordingPort> viewers = List.of(new RecordingPort(), new RecordingPort());

            final int fence = WorldLoopExtension.callInPass(() -> {
                final Fence built = new Fence(0, 0, "fence", 100, 100, 3, null);
                built.sendDespawn(viewers::forEach);
                return built.getObjectId();
            });

            assertThat(viewers)
                    .allSatisfy(viewer -> assertThat(viewer.events())
                            .hasSize(3)
                            .doesNotHaveDuplicates()
                            .startsWith(new Despawned(fence)));
        }
    }

    @Nested
    class SendInfo {
        @Test
        void sendInfo_shouldShowTheLayersThatTheDespawnTakesBack() {
            final RecordingPort port = new RecordingPort();
            final Player viewer = mock(Player.class);
            when(viewer.getPort()).thenReturn(port);

            WorldLoopExtension.runInPass(() -> {
                final Fence built = new Fence(0, 0, "fence", 100, 100, 3, FenceState.CLOSED);
                built.sendInfo(viewer);
                built.sendDespawn(send -> send.accept(port));
            });

            final List<Integer> shown = ((FenceShown) port.events().getFirst()).handles();
            assertThat(shown).hasSize(3);
            assertThat(port.events())
                    .hasSize(4)
                    .containsAll(shown.stream().map(Despawned::new).toList());
        }
    }
}
