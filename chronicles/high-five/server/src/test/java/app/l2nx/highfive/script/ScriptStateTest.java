/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ScriptStateTest {
    private final ScriptState<AtomicInteger> hits = ScriptState.of(AtomicInteger.class, AtomicInteger::new);
    private final Npc npc = mock(Npc.class);

    @Test
    void of_shouldKeepTheState_whileTheNpcLives() {
        WorldLoopExtension.runInPass(() -> hits.of(npc).incrementAndGet());

        assertThat(hitsOf(npc)).isEqualTo(1);
    }

    @Test
    void of_shouldBeginFresh_afterTheLifeEnded() {
        WorldLoopExtension.runInPass(() -> {
            hits.of(npc).incrementAndGet();
            Lives.end(npc);
        });

        assertThat(hitsOf(npc)).isZero();
    }

    @Test
    void of_shouldNotShareTheState_withAnotherNpcOrAnotherScript() {
        final ScriptState<AtomicInteger> ofAnotherScript = ScriptState.of(AtomicInteger.class, AtomicInteger::new);

        WorldLoopExtension.runInPass(() -> hits.of(npc).incrementAndGet());

        assertThat(hitsOf(mock(Npc.class))).isZero();
        assertThat(WorldLoopExtension.callInPass(() -> ofAnotherScript.of(npc).get()))
                .isZero();
    }

    private int hitsOf(Npc of) {
        return WorldLoopExtension.callInPass(() -> hits.of(of).get());
    }
}
