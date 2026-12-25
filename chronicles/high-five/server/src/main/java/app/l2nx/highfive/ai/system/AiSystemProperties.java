/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.ai.system;

import app.l2nx.engine.core.loop.Durations;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * What monsters do by themselves.
 *
 * @param thinkCadence how often each of them thinks, a multiple of 50 ms
 */
@ConfigurationProperties("l2nx.ai")
public record AiSystemProperties(@DefaultValue("1s") Duration thinkCadence) {
    public AiSystemProperties {
        Durations.requireWholeMillis("l2nx.ai.think-cadence", thinkCadence);
        if (thinkCadence.toMillis() % AttackableThinkSystem.SLICE.toMillis() != 0) {
            throw new IllegalArgumentException("l2nx.ai.think-cadence must be a multiple of "
                    + AttackableThinkSystem.SLICE.toMillis() + " ms: " + thinkCadence);
        }
    }
}
