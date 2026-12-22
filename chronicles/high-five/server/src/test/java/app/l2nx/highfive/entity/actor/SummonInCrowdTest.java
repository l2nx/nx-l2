/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Crowd;
import app.l2nx.highfive.network.protocol.p267.serverpackets.AbstractNpcInfo.SummonInfo;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedConstruction;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class SummonInCrowdTest {
    /** 0 is a summon that appears: everybody has to know it. */
    @ParameterizedTest(name = "value {0}: a far viewer gets it {1}")
    @CsvSource({"0, true", "1, false"})
    void broadcastNpcInfo_shouldKeepAChangedLookFromFarViewers_andRememberThem(int value, boolean farToo) {
        final Summon summon = mock(Summon.class);
        final Crowd crowd = mock(Crowd.class);
        final Player near = mock(Player.class);
        final Player far = mock(Player.class);
        when(summon.crowd()).thenReturn(crowd);
        when(crowd.isFar(far)).thenReturn(true);
        doAnswer(call -> {
                    List.of(near, far).forEach(call.<Consumer<Player>>getArgument(0));
                    return null;
                })
                .when(summon)
                .forEachViewer(any());
        doCallRealMethod().when(summon).broadcastNpcInfo(anyInt());

        try (MockedConstruction<SummonInfo> _ = mockConstruction(SummonInfo.class)) {
            WorldLoopExtension.runInPass(() -> summon.broadcastNpcInfo(value));
        }

        verify(near).sendPacket(any(SummonInfo.class));
        verify(far, times(farToo ? 1 : 0)).sendPacket(any(SummonInfo.class));
        verify(crowd, farToo ? never() : times(1)).appearanceSentToWhole();
    }
}
