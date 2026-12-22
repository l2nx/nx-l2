/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.replication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.CrowdEvent.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** The rules of the capability client-view-crowd, one row for each kind. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CrowdRulesTest {
    private final ClientPort all = new RecordingPort();
    private final ClientPort whole = new RecordingPort();
    private final Crowd crowd = mock(Crowd.class);
    private final Player player = mock(Player.class);

    @BeforeEach
    void ports() {
        doAnswer(call -> {
                    call.<Consumer<ClientPort>>getArgument(0).accept(all);
                    return null;
                })
                .when(player)
                .forEachViewerPort(any());
        doAnswer(call -> {
                    call.<Consumer<ClientPort>>getArgument(0).accept(whole);
                    return null;
                })
                .when(crowd)
                .forEachWholePort(any());
    }

    @ParameterizedTest
    @CsvSource({
        "HIT, false",
        "CAST, false",
        "TURN, false",
        "TARGET, false",
        "APPEARANCE, false",
        "SHAPE, true",
        "MOVEMENT, true",
        "LIFE, true",
        "COMBAT_STANCE, true",
        "GESTURE, true",
        "OTHER, true"
    })
    void toViewers_shouldKeepAKindFromFarViewers_orNot(Kind kind, boolean everybody) {
        when(player.crowd()).thenReturn(crowd);

        assertThat(reached(kind)).containsExactly(everybody ? all : whole);
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void toViewers_shouldReachEverybody_whenThereIsNoCrowd(Kind kind) {
        assertThat(reached(kind)).containsExactly(all);
    }

    @Test
    void toViewers_shouldRememberWhoMissedAnAppearance_butNotAMissedHit() {
        when(player.crowd()).thenReturn(crowd);

        reached(Kind.HIT);
        reached(Kind.APPEARANCE);

        verify(crowd, times(1)).appearanceSentToWhole();
    }

    private List<ClientPort> reached(Kind kind) {
        final List<ClientPort> ports = new ArrayList<>();
        WorldLoopExtension.runInPass(() -> Replication.toViewers(player, kind, ports::add));
        return ports;
    }
}
