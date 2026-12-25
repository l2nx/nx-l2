/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.report.model;

import lombok.Builder;

/**
 * Whether clients had been shown those who stood nearest, asked once a second over the whole run while so many stood around.
 *
 * @param gaps times in which a client missed some of them, from the first question that found it so to the first that did not
 * @param openGaps clients that still missed some at the end
 */
@Builder
public record KnownNearestStats(
        long asked,
        double knownShare,
        long gaps,
        int openGaps,
        double p50Seconds,
        double p99Seconds,
        double maxSeconds) {}
