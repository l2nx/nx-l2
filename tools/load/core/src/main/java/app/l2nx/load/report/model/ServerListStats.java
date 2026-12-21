/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.load.report.model;

import lombok.Builder;

/**
 * Milliseconds from {@code RequestServerList} to {@code ServerList}; {@code uncounted} lists carried no character
 * count for the game server of a load bot that owns a character there, which its client then shows as none for good.
 */
@Builder(toBuilder = true)
public record ServerListStats(long lists, long uncounted, double p50Millis, double p99Millis, double maxMillis) {}
