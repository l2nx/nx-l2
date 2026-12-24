/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

/** A pet, a corpse, a monster: here they are only names. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DueInTurnsTest {
    private final List<String> done = new ArrayList<>();
    private final DueInTurns<String> entries = new DueInTurns<>(done::add);

    @BeforeEach
    void twoAreDue() {
        WorldLoopExtension.runInPass(() -> {
            entries.put("first", 0);
            entries.put("second", 0);
            entries.put("later", ClockBridge.gameMillis() + 60_000);
        });
    }

    /** They are looked for, then the given happens, and then their turn comes. */
    private void whileTheyWait(Runnable meanwhile) {
        try (BusyMassWork work = new BusyMassWork()) {
            WorldLoopExtension.runInPass(entries::run);
            assertThat(done).isEmpty();
            WorldLoopExtension.runInPass(meanwhile::run);
            work.end();
        }
    }

    @Test
    void run_shouldWaitForTheTurnOfEach_andLeaveWhatIsNotDue() {
        whileTheyWait(() -> {});

        assertThat(done).containsExactly("first", "second");
        assertThat(WorldLoopExtension.callInPass(() -> entries.timeOf("first"))).isEqualTo(DueInTurns.NEVER);
        assertThat(WorldLoopExtension.callInPass(() -> entries.timeOf("later"))).isNotEqualTo(DueInTurns.NEVER);
    }

    /** A pet that is raised in the last moment. */
    @Test
    void run_shouldLeaveOut_whatIsCancelledBeforeItsTurn() {
        whileTheyWait(() -> entries.cancel("first"));

        assertThat(done).containsExactly("second");
    }

    @Test
    void run_shouldLeaveOut_whatIsPutOffBeforeItsTurn() {
        whileTheyWait(() -> entries.put("first", ClockBridge.gameMillis() + 60_000));

        assertThat(done).containsExactly("second");
        assertThat(WorldLoopExtension.callInPass(() -> entries.timeOf("first"))).isNotEqualTo(DueInTurns.NEVER);
    }

    /** The queue may be longer than the second between two looks. */
    @Test
    void run_shouldDoEachOnce_whenItLooksAgainBeforeTheirTurn() {
        whileTheyWait(entries::run);

        assertThat(done).containsExactly("first", "second");
    }

    @Test
    void run_shouldKeepTheTime_thatTheWorkItselfSets() {
        final DueInTurns<String>[] again = newArray();
        again[0] = new DueInTurns<>(entry -> again[0].put(entry, ClockBridge.gameMillis() + 60_000));

        final long time = WorldLoopExtension.callInPass(() -> {
            again[0].put("first", 0);
            again[0].run();
            return again[0].timeOf("first");
        });

        assertThat(time).isNotEqualTo(DueInTurns.NEVER).isPositive();
    }

    @SuppressWarnings("unchecked")
    private static DueInTurns<String>[] newArray() {
        return new DueInTurns[1];
    }
}
