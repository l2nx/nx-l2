/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.unit.DataSize;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ViewFillingTest {
    private static final Duration A_SEARCH = Duration.ofMillis(4);

    private long nanos;
    private int searches;
    private final ViewFilling filling = new ViewFilling(
            ViewProperties.builder()
                    .fillRate(DataSize.ofMegabytes(100))
                    .unsentLimit(DataSize.ofMegabytes(1))
                    .build(),
            Duration.ofMillis(10),
            () -> nanos);

    private Player whoSeesEverybodyAlready() {
        final ClientView view = mock(ClientView.class);
        when(view.takeNearest(anyInt())).thenAnswer(_ -> {
            nanos += A_SEARCH.toNanos();
            searches++;
            return List.of();
        });
        final Player viewer = mock(Player.class);
        when(viewer.clientView()).thenReturn(view);
        when(viewer.getPort()).thenReturn(ClientPort.DETACHED);
        return viewer;
    }

    private void interval(int number) {
        WorldLoopExtension.runInPass(() -> ReflectionTestUtils.invokeMethod(
                filling,
                "run",
                WorldPartition.loop(),
                WorldPartition.loop().gameNow() + number * ClientView.INTERVAL.toMillis()));
    }

    /** Whom they waited for may all be gone again. */
    @Test
    void run_shouldLeaveSearchesToLaterIntervals_whenTheyFindNobody() {
        final List<Player> crowd =
                IntStream.range(0, 7).mapToObj(_ -> whoSeesEverybodyAlready()).toList();
        WorldLoopExtension.runInPass(() -> crowd.forEach(filling::add));

        interval(0);
        assertThat(searches).isEqualTo(3);

        interval(1);
        assertThat(searches).isEqualTo(6);

        interval(2);
        interval(3);
        assertThat(searches).as("each once").isEqualTo(7);
    }
}
