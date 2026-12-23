/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reload;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.partition.BackgroundTasksExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({WorldLoopExtension.class, BackgroundTasksExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock(BackgroundTasksExtension.LOCK)
class ReloadsTest {
    private final Reloads reloads = new Reloads();
    private final List<String> log = new ArrayList<>();
    private String file = "first";

    @Test
    void request_shouldReadOffTheLoopAndSwapOnIt_whenTheFileIsGood() {
        request("a", reading());
        assertThat(log).isEmpty();

        BackgroundTasksExtension.runPending();
        assertThat(log).containsExactly("read first");

        pass();
        assertThat(log).containsExactly("read first", "swap first", "a done");
    }

    @Test
    void request_shouldReadAfterTheSwapOfTheLast_whenTwoAreAskedForAtOnce() {
        request("a", reading());
        request("b", reading());

        BackgroundTasksExtension.runPending();
        file = "second";
        BackgroundTasksExtension.runPending();
        assertThat(log).containsExactly("read first");

        pass();
        BackgroundTasksExtension.runPending();
        pass();
        assertThat(log).containsExactly("read first", "swap first", "a done", "read second", "swap second", "b done");
    }

    @Test
    void request_shouldSwapNothingAndGoOnWithTheNext_whenAFileIsBad() {
        request("a", new Reload<String>() {
            @Override
            public String read() throws IOException {
                throw new IOException("0001.xml, line 3");
            }

            @Override
            public void swap(String data) {
                log.add("swap " + data);
            }
        });
        request("b", reading());

        BackgroundTasksExtension.runPending();
        pass();
        assertThat(log).containsExactly("a refused: 0001.xml, line 3");

        BackgroundTasksExtension.runPending();
        pass();
        assertThat(log).endsWith("read first", "swap first", "b done");
    }

    @Test
    void request_shouldNameTheReasonAndGoOnWithTheNext_whenTheSwapFails() {
        request("a", new Reload<String>() {
            @Override
            public String read() {
                return file;
            }

            @Override
            public void swap(String data) {
                throw new IllegalArgumentException("RateXp in Rates.ini");
            }
        });
        request("b", reading());

        BackgroundTasksExtension.runPending();
        pass();
        BackgroundTasksExtension.runPending();
        pass();
        assertThat(log).containsExactly("a refused: RateXp in Rates.ini", "read first", "swap first", "b done");
    }

    private Reload<String> reading() {
        return new Reload<>() {
            @Override
            public String read() {
                log.add("read " + file);
                return file;
            }

            @Override
            public void swap(String data) {
                log.add("swap " + data);
            }
        };
    }

    private void request(String what, Reload<String> reload) {
        WorldLoopExtension.runInPass(() -> reloads.request(
                what, reload, () -> log.add(what + " done"), reason -> log.add(what + " refused: " + reason)));
    }

    private static void pass() {
        WorldLoopExtension.passAfter(Duration.ZERO);
    }
}
