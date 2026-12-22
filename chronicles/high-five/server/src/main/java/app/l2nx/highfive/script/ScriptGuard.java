/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Ends a handler that fails, and nothing else: the other handlers of the same event run. */
@Slf4j
@Component
@RequiredArgsConstructor
class ScriptGuard {
    private final MeterRegistry meters;

    void run(String script, String hook, Runnable handler) {
        try {
            handler.run();
        } catch (RuntimeException | StackOverflowError | LinkageError e) {
            log.error("The {} of the script {} failed", hook, script, e);
            Counter.builder("l2nx.script.failures")
                    .description("Script handlers that ended with an exception")
                    .tag("script", script)
                    .register(meters)
                    .increment();
        }
    }
}
