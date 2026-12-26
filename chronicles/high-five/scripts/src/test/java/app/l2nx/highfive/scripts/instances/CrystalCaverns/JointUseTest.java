/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.CrystalCaverns;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class JointUseTest {
    private static final Duration IN_TIME = Duration.ofMillis(2_999);
    private static final Duration A_MOMENT = Duration.ofMillis(1);

    @RegisterExtension
    static final WorldLoopExtension LOOP = WorldLoopExtension.perTest();

    private final JointUse scales = new JointUse();

    private boolean use(int partySize) {
        return WorldLoopExtension.callInPass(() -> scales.use(partySize));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 9})
    void use_shouldBeCompleted_onlyByTheLastOfTheParty_againAndAgain(int partySize) {
        for (int round = 1; round <= 2; round++) {
            for (int used = 1; used < partySize; used++) {
                assertThat(use(partySize)).isFalse();
            }

            assertThat(use(partySize)).isTrue();
        }
    }

    @Test
    void use_shouldBeCompleted_withinThreeSecondsOfTheFirst() {
        use(2);
        WorldLoopExtension.passAfter(IN_TIME);

        assertThat(use(2)).isTrue();
    }

    @Test
    void use_shouldBeginAnew_threeSecondsAfterTheFirst() {
        use(3);
        WorldLoopExtension.passAfter(IN_TIME);
        use(3);
        WorldLoopExtension.passAfter(A_MOMENT);

        assertThat(use(3)).isFalse();
        assertThat(use(3)).isFalse();
        assertThat(use(3)).isTrue();
    }
}
