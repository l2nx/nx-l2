/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.engine.core.loop;

import java.time.Duration;
import lombok.Builder;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param passMin minimum distance from a pass to the next one run for queued input, which joins that pass; a due
 *     timer or periodic system runs on time and takes the queued input along
 * @param passBudget a pass longer than this is counted and logged with its phase breakdown
 * @param passLine what can wait for the next pass begins nothing more once a pass has run this long, so that all together stay
 *     well below the pass budget however many of them have work
 * @param keptAfterTimers of the pass line, for what comes after the timers of a pass
 * @param triggerDepth generations of same-pass work drained in the side-effect phase
 * @param packetsPerPass items one ready input source gives per pass
 * @param deadlineBudget timers fired in one pass may take this long together; the rest waits for the next pass, so a
 *     backlog of timers cannot hold back client input
 * @param inputBudget input run in one pass may take this long together, at least one item runs; the rest waits for the next pass
 * @param blockedPassWarning a pass running longer than this gets the loop thread's stack logged, once per multiple of this duration
 * @param blockedPassExit a pass running longer than this exits the process; {@code null} keeps a blocked loop running
 */
@Builder(toBuilder = true)
@ConfigurationProperties("l2nx.engine")
public record EngineProperties(
        @DefaultValue("5ms") Duration passMin,
        @DefaultValue("50ms") Duration passBudget,
        @DefaultValue("50ms") Duration passLine,
        @DefaultValue("0ms") Duration keptAfterTimers,
        @DefaultValue("8") int triggerDepth,
        @DefaultValue("16") int packetsPerPass,
        @DefaultValue("25ms") Duration deadlineBudget,
        @DefaultValue("10ms") Duration inputBudget,
        @DefaultValue("2s") Duration blockedPassWarning,
        Duration blockedPassExit) {
    public EngineProperties {
        Durations.requireWholeMillis("l2nx.engine.pass-min", passMin);
        Durations.requireWholeMillis("l2nx.engine.pass-budget", passBudget);
        Durations.requireWholeMillis("l2nx.engine.pass-line", passLine);
        requirePositive("trigger-depth", triggerDepth);
        requirePositive("packets-per-pass", packetsPerPass);
        Durations.requireWholeMillis("l2nx.engine.deadline-budget", deadlineBudget);
        Durations.requireWholeMillis("l2nx.engine.input-budget", inputBudget);
        Durations.requireWholeMillis("l2nx.engine.blocked-pass-warning", blockedPassWarning);
        if (blockedPassExit != null) {
            Durations.requireWholeMillis("l2nx.engine.blocked-pass-exit", blockedPassExit);
            if (blockedPassExit.compareTo(blockedPassWarning) <= 0) {
                throw new IllegalArgumentException("l2nx.engine.blocked-pass-exit must be longer than "
                        + "l2nx.engine.blocked-pass-warning (" + blockedPassWarning + "): " + blockedPassExit);
            }
        }
    }

    public static EngineProperties defaults() {
        return new Binder().bindOrCreate("l2nx.engine", EngineProperties.class);
    }

    private static void requirePositive(String key, int value) {
        if (value < 1) {
            throw new IllegalArgumentException("l2nx.engine." + key + " must be positive: " + value);
        }
    }
}
