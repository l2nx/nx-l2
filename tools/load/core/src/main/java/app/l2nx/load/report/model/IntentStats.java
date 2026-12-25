/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.report.model;

import lombok.Builder;

/**
 * Latencies in milliseconds from the intended time; a timed-out intent of the measured phase enters them at the intent
 * timeout. An arrival intent that failed outside the measured phase counts in {@code sent} and in its failure only.
 *
 * @param timeouts no word from the server in time
 * @param errors refused by the server, or still waiting when the load bot stopped on an error
 * @param givenUp what the load bot dropped for something else before an answer or the timeout, in no other failure: many of them mean that
 *     the latencies and timeouts of the kind say little
 */
@Builder(toBuilder = true)
public record IntentStats(
        long sent,
        long acknowledged,
        long timeouts,
        long errors,
        long givenUp,
        double p50Millis,
        double p99Millis,
        double p999Millis,
        double maxMillis) {}
